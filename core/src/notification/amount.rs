use crate::types::ReviewReason;
use regex::Regex;
use std::sync::LazyLock;

static WON: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"(\d{1,3}(?:,\d{3})+|\d+)\s*원").expect("고정된 정규식"));

/// 금액 바로 앞에 오면 결제 금액이 아님을 뜻하는 말.
/// "4만1,000원"의 1,000원처럼 한글 수 표기의 뒷부분만 읽는 것도 막는다.
static EXCLUDED_BEFORE: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(
        r"(?:누적\s*(?:사용|이용|승인|결제)?\s*(?:금액|액)?|(?:잔액|잔여|한도|포인트|적립|할인|캐시백)(?:예정)?(?:금액|금|액)?|\d\s*[만천억])[\s:]*$",
    )
    .expect("고정된 정규식")
});

/// "원" 뒤에 이 중 하나가 오면 금액이다. 그 밖의 한글이 붙으면 "18:30 원조김밥", "GS25원주점"처럼 가맹점 이름일 수 있다.
static WON_ENDS: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(
        r"^(?:$|[^가-힣]|일시불|할부|승인|결제|취소|사용|이용|체크|출금|누적|잔액|[이을은]\s)",
    )
    .expect("고정된 정규식")
});

const FOREIGN: [&str; 5] = ["USD", "$", "JPY", "EUR", "해외"];

pub(super) fn find_amount(text: &str) -> Result<i64, ReviewReason> {
    let mut found = None;
    for c in WON.captures_iter(text) {
        let number = c.get(1).expect("항상 있는 그룹");
        let after = &text[c.get(0).expect("항상 있는 그룹").end()..];
        let is_name = !number.as_str().contains(',') && !WON_ENDS.is_match(after);
        if is_name || EXCLUDED_BEFORE.is_match(&text[..number.start()]) {
            continue;
        }
        // 너무 길어 읽을 수 없는 수는 0으로 두어 아래 범위 검사에 걸리게 한다.
        let value: i64 = number.as_str().replace(',', "").parse().unwrap_or(0);
        if !(1..=999_999_999).contains(&value) || found.is_some_and(|v| v != value) {
            return Err(ReviewReason::AmbiguousAmount);
        }
        found = Some(value);
    }
    found.ok_or_else(|| {
        if FOREIGN.into_iter().any(|mark| text.contains(mark)) {
            ReviewReason::ForeignCurrency
        } else {
            ReviewReason::AmountMissing
        }
    })
}
