mod amount;
mod eligibility;

use crate::types::{LocalDateTime, ReviewReason, SourceKind};
use eligibility::PaymentKind;

/// 이보다 긴 알림은 결제 알림으로 보지 않는다. 제목과 본문을 합친 글자 수다.
pub const MAX_INPUT_CHARS: usize = 2000;

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct RawNotification {
    pub source_kind: SourceKind,
    pub source_issuer: Option<String>,
    pub package: String,
    pub title: String,
    pub text: String,
    pub posted_at: LocalDateTime,
    pub when_millis: i64,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct ParsedPayment {
    pub amount: i64,
    pub merchant: Option<String>,
    pub occurred_at: LocalDateTime,
    pub issuer: Option<String>,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub enum ParseOutcome {
    Approved {
        payment: ParsedPayment,
    },
    Cancelled {
        payment: ParsedPayment,
    },
    NeedsReview {
        reason: ReviewReason,
        amount: Option<i64>,
        merchant: Option<String>,
        occurred_at: LocalDateTime,
        issuer: Option<String>,
    },
    NotPayment,
}

pub fn parse_notification(n: &RawNotification) -> ParseOutcome {
    let Some(kind) = eligibility::payment_kind(n) else {
        return ParseOutcome::NotPayment;
    };
    let merchant = None;
    let occurred_at = n.posted_at.clone();
    let issuer = n.source_issuer.clone();
    match amount::find_amount(&format!("{}\n{}", n.title, n.text)) {
        Ok(amount) => {
            let payment = ParsedPayment {
                amount,
                merchant,
                occurred_at,
                issuer,
            };
            match kind {
                PaymentKind::Approved => ParseOutcome::Approved { payment },
                PaymentKind::Cancelled => ParseOutcome::Cancelled { payment },
            }
        }
        Err(reason) => ParseOutcome::NeedsReview {
            reason,
            amount: None,
            merchant,
            occurred_at,
            issuer,
        },
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::types::LocalDate;

    fn sms(title: &str, text: &str) -> RawNotification {
        RawNotification {
            source_kind: SourceKind::Sms,
            source_issuer: None,
            package: "com.samsung.android.messaging".into(),
            title: title.into(),
            text: text.into(),
            posted_at: LocalDateTime {
                date: LocalDate {
                    year: 2026,
                    month: 12,
                    day: 10,
                },
                hour: 18,
                minute: 1,
            },
            when_millis: 1,
        }
    }
    fn amount_of(o: &ParseOutcome) -> Option<i64> {
        match o {
            ParseOutcome::Approved { payment } | ParseOutcome::Cancelled { payment } => {
                Some(payment.amount)
            }
            ParseOutcome::NeedsReview { amount, .. } => *amount,
            ParseOutcome::NotPayment => None,
        }
    }

    #[test]
    fn approved_ignores_cumulative_amount() {
        let o = parse_notification(&sms(
            "신한카드",
            "[Web발신]\n신한카드(1234)승인 홍*동 41,000원(일시불)12/10 18:00 (주)우아한형제들 누적1,234,567원",
        ));
        assert!(matches!(o, ParseOutcome::Approved { .. }));
        assert_eq!(amount_of(&o), Some(41_000));
    }
    #[test]
    fn check_card_ignores_balance() {
        let o = parse_notification(&sms(
            "KB국민카드",
            "[Web발신]\nKB국민체크(1*2*)\n홍*동님\n12/10 12:30\n8,000원\n김밥천국 사용\n잔액 352,000원",
        ));
        assert!(matches!(o, ParseOutcome::Approved { .. }));
        assert_eq!(amount_of(&o), Some(8_000));
    }
    #[test]
    fn cancel_is_detected() {
        let o = parse_notification(&sms(
            "현대카드",
            "[Web발신]\n현대카드 M 승인취소\n홍*동\n41,000원 일시불\n12/10 19:05\n우아한형제들",
        ));
        assert!(matches!(o, ParseOutcome::Cancelled { .. }));
        assert_eq!(amount_of(&o), Some(41_000));
    }
    #[test]
    fn amount_without_commas() {
        let o = parse_notification(&sms(
            "롯데카드",
            "[Web발신]\n롯데카드 승인 홍*동 41000원 일시불 12/10 18:00 하이마트",
        ));
        assert_eq!(amount_of(&o), Some(41_000));
    }
    #[test]
    fn korean_numeral_amount_needs_review() {
        let o = parse_notification(&sms(
            "롯데카드",
            "[Web발신]\n롯데카드 승인 홍*동 4만1천원 일시불 하이마트",
        ));
        assert!(matches!(
            o,
            ParseOutcome::NeedsReview {
                reason: ReviewReason::AmountMissing,
                amount: None,
                ..
            }
        ));
    }
    #[test]
    fn two_different_amounts_need_review() {
        let o = parse_notification(&sms(
            "우리카드",
            "[Web발신]\n우리(1234)승인\n홍*동님\n41,000원 3,000원\n12/10 18:00\n테스트가맹점",
        ));
        assert!(matches!(
            o,
            ParseOutcome::NeedsReview {
                reason: ReviewReason::AmbiguousAmount,
                amount: None,
                ..
            }
        ));
    }
    #[test]
    fn foreign_currency_needs_review() {
        let o = parse_notification(&sms(
            "신한카드",
            "[Web발신]\n신한카드(1234)해외승인 홍*동 USD 12.99 12/10 03:10 NETFLIX.COM",
        ));
        assert!(matches!(
            o,
            ParseOutcome::NeedsReview {
                reason: ReviewReason::ForeignCurrency,
                ..
            }
        ));
    }
    #[test]
    fn ads_and_declines_are_not_payments() {
        assert_eq!(
            parse_notification(&sms(
                "신한카드",
                "(광고)[신한카드] 12월 무이자 할부 이벤트 최대 50,000원 캐시백"
            )),
            ParseOutcome::NotPayment
        );
        assert_eq!(
            parse_notification(&sms(
                "삼성카드",
                "[Web발신]\n삼성1234 승인거절 홍*동 41,000원 한도초과"
            )),
            ParseOutcome::NotPayment
        );
    }
    #[test]
    fn personal_messages_are_not_payments() {
        assert_eq!(
            parse_notification(&sms("010-1234-5678", "어제 50,000원 결제 승인났어")),
            ParseOutcome::NotPayment
        );
        let mut chat = sms("김철수", "어제 치킨 20,000원 결제했어");
        chat.source_kind = SourceKind::Messenger;
        chat.package = "com.kakao.talk".into();
        assert_eq!(parse_notification(&chat), ParseOutcome::NotPayment);
    }
    #[test]
    fn everyday_words_that_look_like_issuers_do_not_qualify() {
        assert_eq!(
            parse_notification(&sms("엄마", "우리 어제 20,000원 결제 승인났어")),
            ParseOutcome::NotPayment
        );
        let mut chat = sms("우리 가족", "하나 더 샀어 30,000원 결제");
        chat.source_kind = SourceKind::Messenger;
        chat.package = "com.kakao.talk".into();
        assert_eq!(parse_notification(&chat), ParseOutcome::NotPayment);
    }
    #[test]
    fn card_app_push_is_eligible_without_issuer_text() {
        let mut n = sms(
            "결제 알림",
            "5,000원 결제 | 스타벅스 강남점\n잔액 120,000원",
        );
        n.source_kind = SourceKind::CardApp;
        n.source_issuer = Some("토스뱅크".into());
        n.package = "viva.republica.toss".into();
        let o = parse_notification(&n);
        assert!(matches!(o, ParseOutcome::Approved { .. }));
        assert_eq!(amount_of(&o), Some(5_000));
    }
    #[test]
    fn oversized_input_is_not_payment() {
        assert_eq!(
            parse_notification(&sms("신한카드", &"승인 1,000원 ".repeat(400))),
            ParseOutcome::NotPayment
        );
    }

    #[test]
    fn partly_korean_numeral_amount_is_not_read_as_its_tail() {
        let o = parse_notification(&sms(
            "롯데카드",
            "[Web발신]\n롯데카드 승인 홍*동 4만1,000원 일시불 하이마트",
        ));
        assert!(matches!(
            o,
            ParseOutcome::NeedsReview {
                reason: ReviewReason::AmountMissing,
                amount: None,
                ..
            }
        ));
    }
    #[test]
    fn latin_issuer_inside_another_word_does_not_qualify() {
        let mut chat = sms("ABC마트 모임", "신발 30,000원 결제했어");
        chat.source_kind = SourceKind::Messenger;
        assert_eq!(parse_notification(&chat), ParseOutcome::NotPayment);
        chat.title = "BC카드".into();
        assert!(matches!(
            parse_notification(&chat),
            ParseOutcome::Approved { .. }
        ));
    }

    fn web(text: &str) -> ParseOutcome {
        parse_notification(&sms("신한카드", &format!("[Web발신]\n{text}")))
    }
    fn approved_amount(o: &ParseOutcome) -> Option<i64> {
        match o {
            ParseOutcome::Approved { payment } => Some(payment.amount),
            _ => None,
        }
    }

    #[test]
    fn labelled_side_amounts_are_ignored() {
        for side in [
            "누적금액 1,234,567원",
            "누적 이용금액: 1,234,567원",
            "누적액 1,234,567원",
            "적립예정 410원",
            "적립금 410원",
            "할인금액 1,000원",
            "캐시백 100원",
        ] {
            let o = web(&format!(
                "신한카드(1234)승인 41,000원 12/10 18:00 우아한형제들 {side}"
            ));
            assert_eq!(approved_amount(&o), Some(41_000), "{side}");
        }
        let o = web("신한카드 승인 할인 결제금액 36,900원 우아한형제들");
        assert_eq!(approved_amount(&o), Some(36_900));
    }
    #[test]
    fn merchant_starting_with_won_is_not_an_amount() {
        for merchant in [
            "18:30 원조김밥",
            "18:00\n원할머니보쌈",
            "18:00 GS25원주점",
            "18:00 이마트24 원주점",
        ] {
            let o = web(&format!(
                "신한카드(1234)승인 홍*동 9,000원(일시불)12/10 {merchant}"
            ));
            assert_eq!(approved_amount(&o), Some(9_000), "{merchant}");
        }
        for text in [
            "승인 41000원일시불 우아한형제들",
            "41000원이 결제되었습니다",
        ] {
            assert_eq!(approved_amount(&web(text)), Some(41_000), "{text}");
        }
    }
    #[test]
    fn billing_word_in_merchant_name_does_not_drop_the_payment() {
        for merchant in ["청구약국", "GS25청구역점", "하이마트 (청구할인 대상)"] {
            let o = web(&format!(
                "신한카드(1234)승인 홍*동 4,500원(일시불)12/10 18:00 {merchant}"
            ));
            assert_eq!(approved_amount(&o), Some(4_500), "{merchant}");
        }
    }
    #[test]
    fn failed_payments_and_billing_notices_are_not_payments() {
        for text in [
            "삼성1234 한도초과로 결제되지 않았습니다 41,000원",
            "삼성1234 승인불가 41,000원",
            "41,000원 결제에 실패했어요",
            "비밀번호 오류로 승인되지 않았습니다 41,000원",
            "41,000원 결제가 되지 않았어요",
            "사용정지 카드입니다 41,000원 결제 시도",
            "12/25 출금 예정 금액 523,000원 결제계좌 잔액을 확인하세요",
            "12/25 결제 예정 금액 523,000원",
            "홍*동님 12/25 결제대금 523,000원 안내",
            "12월 결제일 안내 결제하실 금액 523,000원",
            "12월 청구금액 523,000원 결제",
            "인증 번호 123456 결제금액 41,000원",
        ] {
            assert_eq!(web(text), ParseOutcome::NotPayment, "{text}");
        }
    }
    #[test]
    fn cancel_guidance_does_not_make_an_approval_a_cancel() {
        let o = web(
            "신한카드 승인 안내\n41,000원 일시불\n우아한형제들\n결제 취소는 가맹점에 문의하세요",
        );
        assert_eq!(approved_amount(&o), Some(41_000));
        let o = web("신한카드 승인취소 41,000원\n취소는 3일 뒤 반영됩니다");
        assert!(matches!(o, ParseOutcome::Cancelled { .. }));
    }
    #[test]
    fn web_sms_must_start_with_a_card_issuer() {
        for text in [
            "[오늘의쇼핑] 30,000원 결제가 완료되었습니다",
            "[롯데온] 30,000원 결제완료",
            "고객님 택배 착불 3,000원 결제 부탁드립니다",
        ] {
            let o = parse_notification(&sms("15990000", &format!("[Web발신]\n{text}")));
            assert_eq!(o, ParseOutcome::NotPayment, "{text}");
        }
        for text in [
            "삼성1234승인",
            "우리(1234)승인",
            "KB국민체크(1*2*)",
            "[신한체크승인]",
            "하나 승인",
            "NH농협카드승인",
            "광주카드 승인",
            "[일시불.승인(1234)]",
        ] {
            let o =
                parse_notification(&sms("15990000", &format!("[Web발신]\n{text} 5,000원 사용")));
            assert_eq!(approved_amount(&o), Some(5_000), "{text}");
        }
    }
}
