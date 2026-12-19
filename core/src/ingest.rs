use crate::classify::{MerchantRule, classify, merchant_key};
use crate::notification::{
    ParseOutcome, ParsedPayment, RawNotification, parse_notification, to_naive,
};
use crate::period::Period;
use crate::types::{Category, LocalDate, LocalDateTime, ReviewReason, TxSource, TxStatus};

/// 두 알림의 결제 일시가 이 안에 들면 같은 결제로 볼 수 있다. 앱 푸시에는 일시가 없어 도착 시각을 쓰기 때문에 여유를 둔다.
const SAME_EVENT_MINUTES: i64 = 2;

/// 후불 교통카드 대금 청구에 찍히는 이름.
const TRANSIT_BILLING: &str = "후불교통";

/// 이미 저장된 지출 하나.
#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct TxSummary {
    pub id: String,
    pub amount: i64,
    pub issuer: Option<String>,
    pub merchant_key: Option<String>,
    pub occurred_at: LocalDateTime,
    pub status: TxStatus,
    pub source: TxSource,
    pub source_package: Option<String>,
    pub raw_text: Option<String>,
    pub notif_when: Option<i64>,
    pub category: Category,
    pub fixed_id: Option<String>,
    /// 이 지출을 취소한 알림을 보낸 앱, 그 알림의 시각, 취소 일시. 취소된 지출에만 있다.
    /// 같은 취소 알림이 또 온 것인지, 다른 결제의 취소인지 가리는 데 쓴다.
    pub cancel_package: Option<String>,
    pub cancel_when: Option<i64>,
    pub cancelled_at: Option<LocalDateTime>,
}

/// 고정지출 항목. `merchant_key`는 사용자가 카드 결제를 이 항목에 연결했을 때 기억한 가맹점이다.
#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct FixedItemState {
    pub id: String,
    pub merchant_key: Option<String>,
    pub amount: i64,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct IngestContext {
    /// 최근 지출. 중복과 취소 대상을 여기서 찾는다.
    pub recent: Vec<TxSummary>,
    pub rules: Vec<MerchantRule>,
    pub fixed_items: Vec<FixedItemState>,
    /// 현재 기간.
    pub period: Period,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct NewTransaction {
    /// 금액을 읽지 못했으면 0이다.
    pub amount: i64,
    pub merchant_raw: Option<String>,
    pub merchant_name: Option<String>,
    pub merchant_key: Option<String>,
    pub occurred_at: LocalDateTime,
    pub category: Category,
    pub issuer: Option<String>,
    pub status: TxStatus,
    pub review_reason: Option<ReviewReason>,
    pub fixed_id: Option<String>,
    pub raw_text: String,
    pub source_package: String,
    pub notif_when: i64,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum IngestAction {
    /// 아무것도 저장하지 않는다.
    Discard,
    Save {
        tx: NewTransaction,
    },
    /// 이 지출을 "취소됨"으로 바꾸고, 취소 알림을 보낸 앱·알림 시각과 `cancelled_at`을 함께 기록한다.
    Cancel {
        tx_id: String,
        cancelled_at: LocalDateTime,
    },
}

enum Kind {
    Approved,
    Cancelled,
    Review(ReviewReason),
}

/// 알림 하나를 저장할지, 버릴지, 기존 지출을 취소할지 정한다.
#[uniffi::export]
pub fn ingest_notification(n: RawNotification, ctx: IngestContext) -> IngestAction {
    let (kind, amount, merchant, occurred_at, issuer) = match parse_notification(&n) {
        ParseOutcome::NotPayment => return IngestAction::Discard,
        ParseOutcome::Approved {
            payment:
                ParsedPayment {
                    amount,
                    merchant,
                    occurred_at,
                    issuer,
                },
        } => (Kind::Approved, Some(amount), merchant, occurred_at, issuer),
        ParseOutcome::Cancelled {
            payment:
                ParsedPayment {
                    amount,
                    merchant,
                    occurred_at,
                    issuer,
                },
        } => (Kind::Cancelled, Some(amount), merchant, occurred_at, issuer),
        ParseOutcome::NeedsReview {
            reason,
            amount,
            merchant,
            occurred_at,
            issuer,
        } => (Kind::Review(reason), amount, merchant, occurred_at, issuer),
    };
    let key = merchant
        .clone()
        .map(merchant_key)
        .filter(|key| !key.is_empty());
    let now = minutes(&occurred_at);

    // 다시 게시된 알림. 같은 앱의 같은 문구이고 알림 시각까지 같다.
    // 문구만 같다고 버리지 않는다. 같은 곳에서 같은 금액을 1분 안에 두 번 결제하면 문구가 같다.
    let is_repost = |t: &TxSummary| {
        t.source_package.as_deref() == Some(n.package.as_str())
            && t.raw_text.as_deref() == Some(n.text.as_str())
            && t.notif_when == Some(n.when_millis)
    };
    if ctx.recent.iter().any(is_repost) {
        return IngestAction::Discard;
    }

    // 카드사가 맞는다: 두 값이 같거나 한쪽을 모른다.
    let same_issuer = |t: &TxSummary| t.issuer.is_none() || issuer.is_none() || t.issuer == issuer;
    // 다른 경로(문자와 앱 푸시)로 온 같은 일. 같은 앱에서 온 두 알림은 서로 다른 결제로 본다.
    let from_other_channel = |t: &TxSummary| {
        t.source == TxSource::Card
            && t.source_package.as_deref() != Some(n.package.as_str())
            && same_issuer(t)
            && minutes(&t.occurred_at)
                .zip(now)
                .is_some_and(|(then, now)| (then - now).abs() <= SAME_EVENT_MINUTES)
    };
    let in_period = |t: &TxSummary| {
        let ymd = |d: &LocalDate| (d.year, d.month, d.day);
        (ymd(&ctx.period.start)..=ymd(&ctx.period.end)).contains(&ymd(&t.occurred_at.date))
    };

    let classification = classify(merchant.clone(), ctx.rules.clone());
    let save = |status: TxStatus, review_reason: Option<ReviewReason>, fixed_id: Option<String>| {
        IngestAction::Save {
            tx: NewTransaction {
                amount: amount.unwrap_or(0),
                merchant_name: classification
                    .display_name
                    .clone()
                    .or_else(|| merchant.clone()),
                merchant_raw: merchant.clone(),
                merchant_key: key.clone(),
                occurred_at: occurred_at.clone(),
                category: classification.category.clone(),
                issuer: issuer.clone(),
                status,
                review_reason,
                fixed_id,
                raw_text: n.text.clone(),
                source_package: n.package.clone(),
                notif_when: n.when_millis,
            },
        }
    };
    let review = |reason: ReviewReason| save(TxStatus::NeedsReview, Some(reason), None);

    match (kind, amount) {
        (Kind::Cancelled, Some(amount)) => {
            // 같은 카드·금액·가맹점의 지출. 가맹점을 모르는 쪽이 있으면 금액과 카드사로 찾는다.
            let same_payment = |t: &&TxSummary| {
                t.source == TxSource::Card
                    && t.amount == amount
                    && same_issuer(t)
                    && (t.merchant_key.is_none() || key.is_none() || t.merchant_key == key)
            };
            // 이 취소로 이미 취소한 지출이 있다. 같은 알림이 다시 게시됐거나(같은 앱, 같은 알림 시각),
            // 같은 취소가 다른 경로로 왔다(다른 앱, 취소 일시가 가깝다).
            // 이것을 먼저 보지 않으면 같은 금액의 더 오래된 지출을 찾아 취소하게 된다.
            let already_applied = |t: &TxSummary| {
                let near = t
                    .cancelled_at
                    .as_ref()
                    .and_then(minutes)
                    .zip(now)
                    .is_some_and(|(then, now)| (then - now).abs() <= SAME_EVENT_MINUTES);
                match t.cancel_package.as_deref() {
                    Some(package) if package == n.package => t.cancel_when == Some(n.when_millis),
                    Some(_) => near,
                    None => false,
                }
            };
            if ctx.recent.iter().filter(same_payment).any(already_applied) {
                return IngestAction::Discard;
            }
            let original = ctx
                .recent
                .iter()
                .filter(same_payment)
                .filter(|t| t.status == TxStatus::Normal)
                .filter_map(|t| Some((t, minutes(&t.occurred_at)?)))
                // 취소 시각 이전의 결제만 본다. 여유를 두지 않는다. 취소 직후 같은 결제를 다시 하는 일이 있다.
                .filter(|(_, then)| now.is_some_and(|now| *then <= now))
                // 가맹점 이름까지 같은 것을 먼저, 그다음 가장 최근 것을 고른다.
                .max_by_key(|(t, then)| (t.merchant_key.is_some() && t.merchant_key == key, *then))
                .map(|(t, _)| t);
            match original {
                Some(t) => IngestAction::Cancel {
                    tx_id: t.id.clone(),
                    cancelled_at: occurred_at.clone(),
                },
                None if ctx.recent.iter().any(|t| {
                    from_other_channel(t) && t.status == TxStatus::NeedsReview && t.amount == amount
                }) =>
                {
                    IngestAction::Discard
                }
                None => review(ReviewReason::CancelWithoutOriginal),
            }
        }
        (Kind::Approved, Some(amount)) => {
            if ctx
                .recent
                .iter()
                .any(|t| from_other_channel(t) && t.amount == amount)
            {
                return IngestAction::Discard;
            }
            let linked = |item: &FixedItemState| {
                ctx.recent.iter().any(|t| {
                    t.fixed_id.as_deref() == Some(item.id.as_str())
                        && t.status == TxStatus::Normal
                        && in_period(t)
                })
            };
            let items: Vec<&FixedItemState> = ctx
                .fixed_items
                .iter()
                .filter(|item| key.is_some() && item.merchant_key == key)
                .collect();
            let is_transit_billing = |key: &Option<String>| {
                key.as_ref()
                    .is_some_and(|key| key.contains(TRANSIT_BILLING))
            };
            if let Some(item) = items
                .iter()
                .find(|item| !linked(item) && item.amount == amount)
            {
                save(TxStatus::Normal, None, Some(item.id.clone()))
            } else if items.iter().any(|item| !linked(item)) {
                review(ReviewReason::FixedAmountMismatch)
            } else if !items.is_empty() {
                review(ReviewReason::FixedAlreadyLinked)
            } else if is_transit_billing(&key)
                && ctx.recent.iter().any(|t| {
                    t.source == TxSource::Card
                        && t.category == Category::Transport
                        && t.status == TxStatus::Normal
                        && same_issuer(t)
                        && in_period(t)
                        && !is_transit_billing(&t.merchant_key)
                })
            {
                // 탈 때마다 기록된 교통비가 있는데 후불 청구가 왔다. 같은 돈이 두 번 잡힐 수 있다.
                review(ReviewReason::TransitBillingOverlap)
            } else {
                save(TxStatus::Normal, None, None)
            }
        }
        (Kind::Review(reason), amount) => {
            // 금액을 읽지 못한 알림은 금액 0으로 저장된다.
            let duplicate = |t: &TxSummary| {
                from_other_channel(t)
                    && t.status == TxStatus::NeedsReview
                    && t.amount == amount.unwrap_or(0)
            };
            if ctx.recent.iter().any(duplicate) {
                IngestAction::Discard
            } else {
                review(reason)
            }
        }
        // 승인과 취소에는 항상 금액이 있다.
        (Kind::Approved | Kind::Cancelled, None) => review(ReviewReason::AmountMissing),
    }
}

/// 일시를 분 단위 숫자로 바꾼다. 달력에 없는 일시면 `None`.
fn minutes(at: &LocalDateTime) -> Option<i64> {
    to_naive(at.date.year, at.date.month, at.date.day, at.hour, at.minute)
        .map(|at| at.and_utc().timestamp() / 60)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::types::{LocalDate, SourceKind};

    const SHINHAN: &str = "[Web발신]\n신한카드(1234)승인 홍*동 41,000원(일시불)12/10 18:00 (주)우아한형제들 누적1,234,567원";
    const SMS_APP: &str = "com.samsung.android.messaging";
    const CARD_APP: &str = "com.shcard.smartpay";

    fn at(h: i32, m: i32) -> LocalDateTime {
        LocalDateTime {
            date: LocalDate {
                year: 2026,
                month: 12,
                day: 10,
            },
            hour: h,
            minute: m,
        }
    }
    fn note(pkg: &str, kind: SourceKind, title: &str, text: &str, when: i64) -> RawNotification {
        RawNotification {
            source_kind: kind,
            source_issuer: None,
            package: pkg.into(),
            title: title.into(),
            text: text.into(),
            posted_at: at(18, 1),
            when_millis: when,
        }
    }
    fn sms_note(text: &str, when: i64) -> RawNotification {
        note(SMS_APP, SourceKind::Sms, "신한카드", text, when)
    }
    fn push_note(text: &str, when: i64) -> RawNotification {
        note(CARD_APP, SourceKind::CardApp, "결제 알림", text, when)
    }
    fn ctx(recent: Vec<TxSummary>) -> IngestContext {
        IngestContext {
            recent,
            rules: vec![],
            fixed_items: vec![],
            period: Period {
                start: LocalDate {
                    year: 2026,
                    month: 11,
                    day: 25,
                },
                end: LocalDate {
                    year: 2026,
                    month: 12,
                    day: 24,
                },
            },
        }
    }
    /// Save 결과를 TxSummary로 바꿔 다음 호출의 recent에 넣는 도우미.
    fn saved(id: &str, n: &RawNotification, ctx_: IngestContext) -> TxSummary {
        let IngestAction::Save { tx } = ingest_notification(n.clone(), ctx_) else {
            panic!("expected Save")
        };
        TxSummary {
            id: id.into(),
            amount: tx.amount,
            issuer: tx.issuer,
            merchant_key: tx.merchant_key,
            occurred_at: tx.occurred_at,
            status: tx.status,
            source: TxSource::Card,
            source_package: Some(tx.source_package),
            raw_text: Some(tx.raw_text),
            notif_when: Some(tx.notif_when),
            category: tx.category,
            fixed_id: tx.fixed_id,
            cancel_package: None,
            cancel_when: None,
            cancelled_at: None,
        }
    }
    /// 취소 알림을 처리하고, 앱이 하는 대로 그 지출에 취소 기록을 남긴다. 취소된 지출의 id를 돌려준다.
    fn apply_cancel(n: &RawNotification, recent: &mut [TxSummary]) -> String {
        let action = ingest_notification(n.clone(), ctx(recent.to_vec()));
        let IngestAction::Cancel {
            tx_id,
            cancelled_at,
        } = action
        else {
            panic!("expected Cancel, got {action:?}")
        };
        let t = recent
            .iter_mut()
            .find(|t| t.id == tx_id)
            .expect("recent에 있는 지출");
        assert_eq!(t.status, TxStatus::Normal);
        t.status = TxStatus::Cancelled;
        t.cancel_package = Some(n.package.clone());
        t.cancel_when = Some(n.when_millis);
        t.cancelled_at = Some(cancelled_at);
        tx_id
    }
    /// 12월 `day`일 `hm`에 `merchant`에서 `amount`원을 결제했다는 문자.
    fn pay(day: i32, hm: &str, amount: &str, merchant: &str) -> RawNotification {
        let mut n = sms_note(
            &format!(
                "[Web발신]\n신한카드(1234)승인 홍*동 {amount}원(일시불)12/{day:02} {hm} {merchant}"
            ),
            i64::from(day),
        );
        n.posted_at.date.day = day;
        n
    }
    fn cancel_of(day: i32, hm: &str, amount: &str, merchant: &str) -> RawNotification {
        let mut n = pay(day, hm, amount, merchant);
        n.text = n.text.replace("승인", "승인취소");
        n.when_millis += 1000;
        n
    }

    #[test]
    fn approved_payment_is_saved_classified() {
        let IngestAction::Save { tx } = ingest_notification(sms_note(SHINHAN, 100), ctx(vec![]))
        else {
            panic!()
        };
        assert_eq!(
            (tx.amount, tx.status.clone(), tx.category.clone()),
            (41_000, TxStatus::Normal, Category::Food)
        );
        assert_eq!(
            (
                tx.merchant_raw.as_deref(),
                tx.merchant_name.as_deref(),
                tx.merchant_key.as_deref()
            ),
            (
                Some("(주)우아한형제들"),
                Some("배달의민족"),
                Some("우아한형제들")
            )
        );
        assert_eq!(tx.raw_text, SHINHAN);
    }
    #[test]
    fn repost_of_same_notification_is_discarded() {
        let first = saved("t1", &sms_note(SHINHAN, 100), ctx(vec![]));
        assert_eq!(
            ingest_notification(sms_note(SHINHAN, 100), ctx(vec![first])),
            IngestAction::Discard
        );
    }
    #[test]
    fn same_payment_from_another_channel_is_discarded() {
        let first = saved("t1", &sms_note(SHINHAN, 100), ctx(vec![]));
        let push = push_note("41,000원 결제 | 우아한형제들", 200);
        assert_eq!(
            ingest_notification(push, ctx(vec![first])),
            IngestAction::Discard
        );
    }
    #[test]
    fn two_payments_from_same_app_are_both_saved() {
        let first = saved("t1", &sms_note(SHINHAN, 100), ctx(vec![]));
        let again = SHINHAN.replace("누적1,234,567원", "누적1,275,567원");
        assert!(matches!(
            ingest_notification(sms_note(&again, 300), ctx(vec![first])),
            IngestAction::Save { .. }
        ));
    }
    #[test]
    fn cancel_marks_original_then_duplicate_cancel_is_discarded() {
        let mut recent = vec![saved("t1", &sms_note(SHINHAN, 100), ctx(vec![]))];
        let sms = sms_note(
            "[Web발신]\n신한카드(1234)승인취소 홍*동 41,000원 12/10 19:05 (주)우아한형제들",
            400,
        );
        assert_eq!(apply_cancel(&sms, &mut recent), "t1");
        // 같은 취소가 다른 경로로 한 번 더 온다.
        let mut other = sms;
        other.package = CARD_APP.into();
        other.source_kind = SourceKind::CardApp;
        other.when_millis = 500;
        assert_eq!(
            ingest_notification(other, ctx(recent)),
            IngestAction::Discard
        );
    }
    #[test]
    fn cancel_without_original_needs_review() {
        let cancel = sms_note(
            "[Web발신]\n신한카드(1234)승인취소 홍*동 41,000원 12/10 19:05 (주)우아한형제들",
            400,
        );
        let IngestAction::Save { tx } = ingest_notification(cancel, ctx(vec![])) else {
            panic!()
        };
        assert_eq!(
            (tx.status, tx.review_reason),
            (
                TxStatus::NeedsReview,
                Some(ReviewReason::CancelWithoutOriginal)
            )
        );
    }
    fn netflix(amount: &str, when: i64) -> RawNotification {
        sms_note(
            &format!("[Web발신]\n신한카드(1234)승인 홍*동 {amount}원(일시불)12/10 09:00 넷플릭스"),
            when,
        )
    }
    fn with_netflix_fixed(recent: Vec<TxSummary>) -> IngestContext {
        let mut c = ctx(recent);
        c.fixed_items = vec![FixedItemState {
            id: "netflix".into(),
            merchant_key: Some("넷플릭스".into()),
            amount: 17_000,
        }];
        c
    }
    #[test]
    fn fixed_expense_auto_links_only_when_unambiguous() {
        let IngestAction::Save { tx } =
            ingest_notification(netflix("17,000", 1), with_netflix_fixed(vec![]))
        else {
            panic!()
        };
        assert_eq!(
            (tx.fixed_id.as_deref(), tx.status.clone()),
            (Some("netflix"), TxStatus::Normal)
        );
        let linked = saved("t1", &netflix("17,000", 1), with_netflix_fixed(vec![]));

        let IngestAction::Save { tx } =
            ingest_notification(netflix("20,000", 2), with_netflix_fixed(vec![]))
        else {
            panic!()
        };
        assert_eq!(
            (tx.fixed_id, tx.review_reason),
            (None, Some(ReviewReason::FixedAmountMismatch))
        );

        let second = sms_note(
            "[Web발신]\n신한카드(1234)승인 홍*동 17,000원(일시불)12/10 10:00 넷플릭스",
            3,
        );
        let IngestAction::Save { tx } =
            ingest_notification(second, with_netflix_fixed(vec![linked]))
        else {
            panic!()
        };
        assert_eq!(
            (tx.fixed_id, tx.review_reason),
            (None, Some(ReviewReason::FixedAlreadyLinked))
        );
    }
    #[test]
    fn transit_billing_overlapping_per_ride_needs_review() {
        let ride = saved(
            "r1",
            &sms_note(
                "[Web발신]\n신한카드(1234)승인 홍*동 1,550원(일시불)12/09 08:10 티머니지하철",
                1,
            ),
            ctx(vec![]),
        );
        assert_eq!(ride.category, Category::Transport);
        let bill = sms_note(
            "[Web발신]\n신한카드(1234)승인 홍*동 43,400원(일시불)12/10 06:00 후불교통",
            2,
        );
        let IngestAction::Save { tx } = ingest_notification(bill.clone(), ctx(vec![ride])) else {
            panic!()
        };
        assert_eq!(tx.review_reason, Some(ReviewReason::TransitBillingOverlap));
        let IngestAction::Save { tx } = ingest_notification(bill, ctx(vec![])) else {
            panic!()
        };
        assert_eq!(
            (tx.status, tx.category),
            (TxStatus::Normal, Category::Transport)
        );
    }
    #[test]
    fn parser_needs_review_is_saved_with_zero_amount() {
        let n = sms_note(
            "[Web발신]\n신한카드(1234)해외승인 홍*동 USD 12.99 12/10 03:10 NETFLIX.COM",
            9,
        );
        let IngestAction::Save { tx } = ingest_notification(n, ctx(vec![])) else {
            panic!()
        };
        assert_eq!(
            (tx.amount, tx.status, tx.review_reason),
            (
                0,
                TxStatus::NeedsReview,
                Some(ReviewReason::ForeignCurrency)
            )
        );
    }
    #[test]
    fn not_payment_is_discarded() {
        assert_eq!(
            ingest_notification(
                sms_note("(광고)[신한카드] 이벤트 50,000원 캐시백", 1),
                ctx(vec![])
            ),
            IngestAction::Discard
        );
    }

    #[test]
    fn identical_payments_in_the_same_minute_are_both_saved() {
        // 인형뽑기처럼 같은 곳에서 같은 금액을 1분 안에 여러 번 결제하면 문구가 같다. 알림 시각이 다르면 다른 결제다.
        let text = "[Web발신]\n신한카드(1234)승인 홍*동 1,000원(일시불)12/10 18:00 인형뽑기";
        let first = saved("t1", &sms_note(text, 100), ctx(vec![]));
        let second = saved("t2", &sms_note(text, 101), ctx(vec![first.clone()]));
        // 두 결제의 앱 푸시가 뒤늦게 와도 새로 기록하지 않는다.
        let push = push_note("1,000원 결제 | 인형뽑기", 200);
        assert_eq!(
            ingest_notification(push, ctx(vec![first, second])),
            IngestAction::Discard
        );
    }
    #[test]
    fn same_push_text_on_another_day_is_a_new_payment() {
        // 앱 푸시에는 일시가 없어 문구가 매일 같을 수 있다.
        let text = "4,500원 결제 | 스타벅스 강남점";
        let mut yesterday = push_note(text, 100);
        yesterday.posted_at.date.day = 9;
        let first = saved("t1", &yesterday, ctx(vec![]));
        assert!(matches!(
            ingest_notification(push_note(text, 200), ctx(vec![first])),
            IngestAction::Save { .. }
        ));
    }
    #[test]
    fn second_cancel_notice_does_not_cancel_an_older_identical_payment() {
        let monday = saved(
            "mon",
            &pay(7, "09:00", "4,500", "스타벅스코리아"),
            ctx(vec![]),
        );
        let tuesday = saved(
            "tue",
            &pay(8, "09:00", "4,500", "스타벅스코리아"),
            ctx(vec![monday.clone()]),
        );
        let mut recent = vec![monday, tuesday];
        let sms = cancel_of(8, "09:05", "4,500", "스타벅스코리아");
        assert_eq!(apply_cancel(&sms, &mut recent), "tue");
        // 같은 취소가 앱 푸시로 한 번 더 온다. 월요일 결제를 취소하면 안 된다.
        let mut push = push_note("4,500원 결제 취소 | 스타벅스코리아", 2000);
        push.posted_at.date.day = 8;
        push.posted_at.hour = 9;
        push.posted_at.minute = 6;
        assert_eq!(
            ingest_notification(push, ctx(recent.clone())),
            IngestAction::Discard
        );
        // 문자 앱이 취소 알림을 며칠 뒤에 다시 게시해도 마찬가지다.
        let mut repost = sms;
        repost.posted_at.date.day = 20;
        assert_eq!(
            ingest_notification(repost, ctx(recent)),
            IngestAction::Discard
        );
    }
    #[test]
    fn two_identical_payments_can_both_be_cancelled() {
        // 실수로 같은 주문을 두 번 하고 둘 다 취소했다. 두 번째 취소를 "같은 취소가 또 왔다"고 버리면 안 된다.
        let first = saved(
            "a",
            &pay(10, "12:00", "23,500", "(주)우아한형제들"),
            ctx(vec![]),
        );
        let second = saved(
            "b",
            &pay(10, "12:01", "23,500", "(주)우아한형제들"),
            ctx(vec![first.clone()]),
        );
        let mut recent = vec![first, second];
        assert_eq!(
            apply_cancel(
                &cancel_of(10, "12:05", "23,500", "(주)우아한형제들"),
                &mut recent
            ),
            "b"
        );
        let mut again = cancel_of(10, "12:06", "23,500", "(주)우아한형제들");
        again.when_millis += 1;
        assert_eq!(apply_cancel(&again, &mut recent), "a");
        // 두 취소의 앱 푸시가 뒤늦게 와도 버린다.
        let mut push = push_note("23,500원 결제 취소 | 우아한형제들", 9000);
        push.posted_at = at(12, 6);
        assert_eq!(
            ingest_notification(push, ctx(recent)),
            IngestAction::Discard
        );
    }
    #[test]
    fn cancel_matches_only_the_same_merchant() {
        // 스펙: 같은 카드·금액·가맹점의 지출을 취소한다.
        let other = saved("t1", &pay(10, "09:00", "5,000", "김밥천국"), ctx(vec![]));
        let cancel = cancel_of(10, "09:30", "5,000", "스타벅스코리아");
        let IngestAction::Save { tx } = ingest_notification(cancel, ctx(vec![other.clone()]))
        else {
            panic!()
        };
        assert_eq!(tx.review_reason, Some(ReviewReason::CancelWithoutOriginal));
        // 가맹점을 읽지 못한 취소 알림은 금액과 카드사로 찾는다.
        let mut push = push_note("5,000원 결제 취소", 2000);
        push.posted_at = at(9, 31);
        assert_eq!(apply_cancel(&push, &mut [other]), "t1");
    }
    #[test]
    fn cancel_does_not_match_a_payment_made_after_it() {
        let later = saved(
            "t1",
            &pay(10, "13:00", "4,500", "스타벅스코리아"),
            ctx(vec![]),
        );
        let cancel = cancel_of(10, "12:05", "4,500", "스타벅스코리아");
        let IngestAction::Save { tx } = ingest_notification(cancel, ctx(vec![later])) else {
            panic!()
        };
        assert_eq!(tx.review_reason, Some(ReviewReason::CancelWithoutOriginal));

        // 취소가 끝난 뒤 1분 만에 같은 결제를 다시 했다. 취소 알림이 다른 경로로 또 와도 새 결제는 그대로 둔다.
        let mut recent = vec![saved(
            "a",
            &pay(10, "12:00", "4,500", "스타벅스코리아"),
            ctx(vec![]),
        )];
        assert_eq!(
            apply_cancel(
                &cancel_of(10, "12:05", "4,500", "스타벅스코리아"),
                &mut recent
            ),
            "a"
        );
        recent.push(saved(
            "b",
            &pay(10, "12:06", "4,500", "스타벅스코리아"),
            ctx(recent.clone()),
        ));
        let mut push = push_note("4,500원 결제 취소 | 스타벅스코리아", 9000);
        push.posted_at = at(12, 7);
        assert_eq!(
            ingest_notification(push, ctx(recent.clone())),
            IngestAction::Discard
        );
        // 취소 기록이 없는 "취소됨" 지출만 있으면, 취소 시각 이후의 결제는 건드리지 않고 확인을 요청한다.
        recent[0].cancel_package = None;
        recent[0].cancel_when = None;
        recent[0].cancelled_at = None;
        let IngestAction::Save { tx } = ingest_notification(
            cancel_of(10, "12:05", "4,500", "스타벅스코리아"),
            ctx(recent),
        ) else {
            panic!()
        };
        assert_eq!(tx.review_reason, Some(ReviewReason::CancelWithoutOriginal));
    }
    #[test]
    fn review_items_from_two_channels_are_saved_once() {
        // 금액을 읽지 못한 해외 결제
        let sms = sms_note(
            "[Web발신]\n신한카드(1234)해외승인 홍*동 USD 12.99 12/10 18:00 NETFLIX.COM",
            1,
        );
        let first = saved("t1", &sms, ctx(vec![]));
        assert_eq!(
            ingest_notification(
                push_note("USD 12.99 해외결제 | NETFLIX.COM", 2),
                ctx(vec![first])
            ),
            IngestAction::Discard
        );
        // 원래 지출을 찾지 못한 취소
        let first = saved(
            "t2",
            &cancel_of(10, "18:00", "41,000", "하이마트"),
            ctx(vec![]),
        );
        assert_eq!(
            ingest_notification(
                push_note("41,000원 결제 취소 | 하이마트", 3),
                ctx(vec![first])
            ),
            IngestAction::Discard
        );
    }
    #[test]
    fn other_issuer_with_same_amount_and_time_is_a_different_payment() {
        let first = saved("t1", &sms_note(SHINHAN, 100), ctx(vec![]));
        let mut push = push_note("41,000원 결제 | 우아한형제들", 200);
        push.source_issuer = Some("현대카드".into());
        assert!(matches!(
            ingest_notification(push, ctx(vec![first])),
            IngestAction::Save { .. }
        ));
    }
    #[test]
    fn fixed_link_rules_look_only_at_this_period() {
        let mut old = saved("t1", &netflix("17,000", 1), with_netflix_fixed(vec![]));
        assert_eq!(old.fixed_id.as_deref(), Some("netflix"));
        // 지난 기간에 연결된 결제는 이번 기간의 연결을 막지 않는다.
        old.occurred_at.date = LocalDate {
            year: 2026,
            month: 11,
            day: 10,
        };
        let IngestAction::Save { tx } =
            ingest_notification(netflix("17,000", 2), with_netflix_fixed(vec![old.clone()]))
        else {
            panic!()
        };
        assert_eq!(tx.fixed_id.as_deref(), Some("netflix"));
        // 이번 기간에 이미 연결돼 있으면, 금액이 달라도 "이미 연결됨"이다.
        old.occurred_at.date = LocalDate {
            year: 2026,
            month: 12,
            day: 1,
        };
        let IngestAction::Save { tx } =
            ingest_notification(netflix("20,000", 3), with_netflix_fixed(vec![old.clone()]))
        else {
            panic!()
        };
        assert_eq!(
            (tx.fixed_id, tx.review_reason),
            (None, Some(ReviewReason::FixedAlreadyLinked))
        );
        // 연결된 결제가 취소됐으면 다시 연결한다.
        old.status = TxStatus::Cancelled;
        let IngestAction::Save { tx } =
            ingest_notification(netflix("17,000", 4), with_netflix_fixed(vec![old]))
        else {
            panic!()
        };
        assert_eq!(tx.fixed_id.as_deref(), Some("netflix"));
    }
    #[test]
    fn broken_dates_in_saved_data_do_not_panic() {
        let mut odd = saved("t1", &sms_note(SHINHAN, 100), ctx(vec![]));
        odd.occurred_at = LocalDateTime {
            date: LocalDate {
                year: i32::MAX,
                month: 13,
                day: 40,
            },
            hour: 99,
            minute: -1,
        };
        odd.notif_when = None;
        odd.raw_text = None;
        odd.source_package = None;
        let mut c = ctx(vec![odd.clone(), odd]);
        c.period = Period {
            start: LocalDate {
                year: i32::MIN,
                month: 0,
                day: 0,
            },
            end: LocalDate {
                year: i32::MIN,
                month: 0,
                day: 0,
            },
        };
        let _ = ingest_notification(sms_note(SHINHAN, 100), c.clone());
        let _ = ingest_notification(cancel_of(10, "19:00", "41,000", "(주)우아한형제들"), c);
    }
}
