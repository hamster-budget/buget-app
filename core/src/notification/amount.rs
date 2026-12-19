use crate::types::ReviewReason;
use regex::Regex;
use std::ops::Range;
use std::sync::LazyLock;

/// "41,000원". 또는 KB 체크카드 문자처럼 줄 끝에 "원" 없이 적힌 "13,000".
static WON: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(r"(\d{1,3}(?:,\d{3})+|\d+)\s*원|(\d{1,3}(?:,\d{3})+)[ \t.]*(?:\n|$)")
        .expect("고정된 정규식")
});

/// 금액 바로 앞에 오면 결제 금액이 아님을 뜻하는 말.
/// "4만1,000원"의 1,000원처럼 한글 수 표기의 뒷부분만 읽는 것도 막는다.
static EXCLUDED_BEFORE: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(
        r"(?:누적\s*(?:사용|이용|승인|결제)?\s*(?:금액|액)?|(?:잔액|잔여|한도|포인트|적립|할인|캐시백)(?:예정)?(?:금액|금|액)?|\d\s*[만천억])[\s:\-]*$",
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

/// 정규식에 넣어 쓰는 통화 표기 묶음.
pub(super) const CURRENCIES: &str = r"USD|US\$|\$|JPY|EUR|CNY|GBP|VND|THB|SGD|HKD|AUD|CAD|TWD|PHP";

/// 외화 결제임을 알려 주는 표기.
static FOREIGN: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(&format!(r"{CURRENCIES}|해외|달러|유로|위안|\d\s*엔")).expect("고정된 정규식")
});

/// 본문에서 찾은 "숫자 + 원" 하나.
pub(super) struct AmountToken {
    /// 앞에 붙은 "누적", "잔액" 같은 말까지 포함한 자리.
    pub range: Range<usize>,
    /// 읽을 수 없을 만큼 긴 수는 0이다.
    value: i64,
    /// 결제 금액 후보인지. "누적 1,234,567원"처럼 앞말 때문에 제외한 것은 거짓이다.
    counted: bool,
}

/// 가맹점 이름의 일부로 보이는 것("18:30 원조김밥", "GS25원주점")은 넣지 않는다.
pub(super) fn amount_tokens(text: &str) -> Vec<AmountToken> {
    let foreign = FOREIGN.is_match(text);
    let mut tokens = vec![];
    for c in WON.captures_iter(text) {
        let whole = c.get(0).expect("항상 있는 그룹");
        let (number, end) = match (c.get(1), c.get(2)) {
            (Some(number), _) => (number, whole.end()),
            (_, Some(number)) => (number, number.end()),
            _ => continue,
        };
        let before = &text[..number.start()];
        let label = EXCLUDED_BEFORE.find(before);
        let skip = if c.get(1).is_some() {
            !number.as_str().contains(',') && !WON_ENDS.is_match(&text[end..])
        } else {
            // "원"이 없으면 한 줄에 금액만 있거나 "잔액" 같은 말이 앞에 붙은 것만 본다.
            // 외화 결제에서는 보지 않는다. "JPY" 다음 줄의 "3,500"을 3,500원으로 읽게 된다.
            let line_start = before.trim_end_matches([' ', '\t']);
            foreign || (label.is_none() && !line_start.is_empty() && !line_start.ends_with('\n'))
        };
        if skip {
            continue;
        }
        tokens.push(AmountToken {
            range: label.map_or(number.start(), |m| m.start())..end,
            value: number.as_str().replace(',', "").parse().unwrap_or(0),
            counted: label.is_none(),
        });
    }
    tokens
}

pub(super) fn find_amount(text: &str) -> Result<i64, ReviewReason> {
    let mut found = None;
    for token in amount_tokens(text).into_iter().filter(|t| t.counted) {
        if !(1..=999_999_999).contains(&token.value) || found.is_some_and(|v| v != token.value) {
            return Err(ReviewReason::AmbiguousAmount);
        }
        found = Some(token.value);
    }
    found.ok_or_else(|| {
        if FOREIGN.is_match(text) {
            ReviewReason::ForeignCurrency
        } else {
            ReviewReason::AmountMissing
        }
    })
}
