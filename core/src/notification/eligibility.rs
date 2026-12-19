use super::datetime::DATETIME;
use super::issuer::{CARD_SUFFIX, WORDS};
use super::{MAX_INPUT_CHARS, RawNotification};
use crate::types::SourceKind;
use regex::Regex;
use std::sync::LazyLock;

/// "우리", "하나", "현대"처럼 일상 대화에 나오는 낱말은 넣지 않는다.
/// 영문 약자는 "ABC마트"의 BC처럼 다른 영단어의 일부이면 카드사로 보지 않는다.
static ISSUER: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(
        "신한카드|삼성카드|현대카드|국민카드|롯데카드|우리카드|하나카드|농협카드|비씨카드|씨티카드|수협카드\
         |카카오뱅크|토스뱅크|케이뱅크|새마을금고|신협|우체국|(?-u:\\b)(?:KB|NH|BC|IBK)(?-u:\\b)",
    )
    .expect("고정된 정규식")
});

/// 카드사가 보낸 문자인지 본문으로 판단한다. 다음 중 하나다.
/// - `[Web발신]` 바로 뒤가 카드사 이름이나 "[일시불.승인(1234)]" 같은 승인 표기로 시작한다.
/// - `[Web발신]` 뒤 30자 안에 "삼성법인1234"처럼 카드사와 카드 번호가 붙어 나온다. 이름으로 시작하는 문자가 있다.
///
/// "[롯데온]"처럼 카드사와 이름이 겹치는 가게의 결제 안내는 카드 알림과 중복되므로 받지 않는다.
static CARD_SMS: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(&format!(
        r"\[Web발신\]\s*\[?(?:[^\s\]]*(?:카드|체크|일시불|승인)|(?:KEB)?(?:{WORDS})(?:{CARD_SUFFIX}))|\[Web발신\](?s:.{{0,30}}?)(?:{WORDS})[가-힣A-Za-z]{{0,6}}\(?\d[\d*]{{3}}"
    ))
    .expect("고정된 정규식")
});

/// "청구", "취소"만으로 거르지 않는다. "청구약국" 같은 가맹점의 결제를 버리게 된다.
static NOT_PAYMENT: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(
        "\\(광고\\)|\\[광고\\]|거절|명세서|입금|이체|송금|인증\\s*번호|(?:결제|출금)\\s*예정|(?:결제|이용)\\s*대금|결제일\\s*안내|결제하실\
         |청구\\s*(?:금액|대금|서|예정|내역|안내)|한도\\s*초과|잔액\\s*부족\
         |(?:승인|결제|사용|이용)(?:이|에)?\\s*(?:불가|실패|정지)\
         |(?:승인|결제)가?\\s*되지\\s*않(?:았|습)",
    )
    .expect("고정된 정규식")
});

/// "결제 취소는 가맹점에 문의하세요" 같은 안내 문구의 "취소".
static CANCEL_GUIDANCE: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"취소(?:는|를|\s*문의|\s*방법)").expect("고정된 정규식"));

const APPROVED: [&str; 6] = ["승인", "결제", "사용", "일시불", "할부", "체크"];

pub(super) enum PaymentKind {
    Approved,
    Cancelled,
    /// "승인" 같은 낱말은 없지만 카드사 표기와 결제 일시가 있다. 금액까지 있어야 결제로 본다.
    Assumed,
}

/// 결제 알림이 아니면 `None`.
pub(super) fn payment_kind(n: &RawNotification) -> Option<PaymentKind> {
    if n.title.chars().count() + n.text.chars().count() > MAX_INPUT_CHARS || !is_eligible(n) {
        return None;
    }
    let has = |word: &str| n.title.contains(word) || n.text.contains(word);
    let count_in = |re: &Regex| re.find_iter(&n.title).count() + re.find_iter(&n.text).count();
    let cancels = n.title.matches("취소").count() + n.text.matches("취소").count();
    if count_in(&NOT_PAYMENT) > 0 {
        None
    } else if cancels > count_in(&CANCEL_GUIDANCE) {
        Some(PaymentKind::Cancelled)
    } else if APPROVED.into_iter().any(has) {
        Some(PaymentKind::Approved)
    } else if CARD_SMS.is_match(&n.text) && DATETIME.is_match(&n.text) {
        // KB국민카드 문자에는 "승인" 같은 낱말이 없다.
        Some(PaymentKind::Assumed)
    } else {
        None
    }
}

fn is_eligible(n: &RawNotification) -> bool {
    match n.source_kind {
        SourceKind::CardApp => true,
        SourceKind::Messenger => ISSUER.is_match(&n.title),
        SourceKind::Sms => CARD_SMS.is_match(&n.text) || ISSUER.is_match(&n.title),
    }
}
