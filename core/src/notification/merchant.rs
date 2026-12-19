use super::amount::{CURRENCIES, amount_tokens};
use super::datetime::DATETIME;
use super::issuer::{CARD_SUFFIX, WORDS};
use regex::Regex;
use std::sync::LazyLock;

const MAX_CHARS: usize = 40;

/// 본문 맨 앞 낱말이 카드사 표기이면 그 낱말을 통째로 지운다. "신한카드(1234)승인", "[현대카드]-승인", "KEB하나".
/// "현대카드 ZERO 승인"처럼 카드사와 "승인" 사이에 낀 카드 상품 이름도 함께 지운다.
/// 맨 앞 한 곳만 지운다. 뒤쪽 가맹점 이름("신한은행ATM", "우리동물메디컬")의 카드사 낱말은 남긴다.
static HEADER: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(&format!(
        r"^[\s\[]*(?:KEB)?(?:{WORDS})(?:{CARD_SUFFIX})[^\s]*(?:(?:[ \t]+[^\s\d][^\s]{{0,14}})?[ \t]+(?:해외승인|승인취소|승인|취소)(?:\s|$))?"
    ))
    .expect("고정된 정규식")
});

/// 가린 이름. "홍*동님", "홍길*님", "***님". "쿠팡*로켓배송" 같은 가맹점 이름은 건드리지 않도록 앞뒤 글자를 본다.
static MASKED_NAME: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(
        r"(?P<pre>^|[^가-힣A-Za-z*])(?:[가-힣]\*+[가-힣]?|[가-힣]{2}\*+|\*+[가-힣]{1,2}|\*{2,})님?(?P<post>$|[^가-힣])",
    )
    .expect("고정된 정규식")
});

/// 가맹점이 아닌 표기. 지운 자리에서 조각을 나눈다.
static NOISE: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(&format!(
        concat!(
            r"\[[^\]\n]*(?:승인|취소)[^\]\n]*\]", // "[신한체크승인]", "[일시불.승인(1234)]"
            r"|(?:{words})[가-힣A-Za-z]{{0,6}}\(?\d[\d*]{{3}}\)?(?:승인|취소|해외|결제|사용)*", // "삼성법인1234", "씨티BC(1*2*)"
            r"|\(?(?:{cur})\)?\s*[\d,]+(?:\.\d+)?|[\d,]+(?:\.\d+)?\s*\(?(?:{cur}|엔|달러|유로|위안)\)?", // 외화 금액
            r"|\([A-Z]{{2}}\)",               // 국가 "(JP)"
            r"|\(?\d\*\d\*\)?|\(\d{{2,4}}\)", // 카드 번호 "(1*2*)", "(1234)"
            r"|(?:할부\s*)?\d+\s*개월",       // "할부03개월"
            r"|\(￦\)",
        ),
        words = WORDS,
        cur = CURRENCIES
    ))
    .expect("고정된 정규식")
});

/// 낱말 전체가 이런 말이면 가맹점이 아니다. "체크인호텔"처럼 이름 안에 든 것은 지우지 않는다.
static CUE_WORD: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(concat!(
        r"^(?:(?:승인|취소|결제|사용|이용|출금|일시불|할부|무이자|체크|신용|해외|카드|안내|완료)+",
        r"|(?:승인|결제|이용)(?:금액|일시)|금액|일시|가맹점명?|사용처",
        r"|[가-힣]{2,4}님",                                // "홍길동님"
        r"|\d{1,2}[/.\-]\d{1,2}|\d{1,2}:\d{2}(?::\d{2})?", // 날짜만, 시각만
        r"|\S*(?:니다|어요|세요))$",                       // "취소처리되었습니다"
    ))
    .expect("고정된 정규식")
});

/// "가맹점: 스타벅스코리아"처럼 이름표가 붙어 있으면 그 값을 쓴다.
static LABELLED: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(r"(?:가맹점명?|사용처|이용처|상호)[ \t]*[:：][ \t]*([^\n|]+)")
        .expect("고정된 정규식")
});

/// 조각 앞뒤에서 떼어 내는 글자.
const EDGE: [char; 11] = [' ', ':', '-', '/', ',', '[', ']', '.', '*', '·', '\t'];

pub(super) fn find_merchant(text: &str) -> Option<String> {
    LABELLED
        .captures(text)
        .and_then(|c| longest_name(&c[1]))
        .or_else(|| longest_name(text))
}

/// 가맹점이 아닌 표기를 지우고 남은 조각 중 가장 긴 것.
fn longest_name(text: &str) -> Option<String> {
    // 금액 표기를 먼저 지운다. "누적 1,234,567원"은 앞의 말까지 지운다.
    let mut rest = text.to_string();
    for token in amount_tokens(text).into_iter().rev() {
        rest.replace_range(token.range, "\n");
    }
    let rest = rest.replacen("[Web발신]", "\n", 1);
    let rest = HEADER.replace(&rest, "\n");
    let rest = DATETIME.replace_all(&rest, "$pre\n");
    let rest = NOISE.replace_all(&rest, "\n");
    let rest = MASKED_NAME.replace_all(&rest, "$pre\n$post");

    let mut best: Option<String> = None;
    for piece in rest.split(['\n', '|']) {
        // 단서 낱말이 있는 자리에서 조각을 다시 나눈다.
        let words: Vec<&str> = piece.split_whitespace().collect();
        for run in words.split(|word| {
            CUE_WORD.is_match(word.trim_matches(|c| EDGE.contains(&c) || c == '(' || c == ')'))
        }) {
            let name = run.join(" ").replace("()", "");
            // "롯데쇼핑( 04/18"처럼 일시를 지우고 남은 여는 괄호도 뗀다.
            let name = name.trim_matches(EDGE).trim_end_matches('(').trim_end();
            let name = name.strip_suffix("에서").unwrap_or(name); // "스타벅스 강남점에서 결제되었습니다"
            let chars = name.chars().count();
            // 길이가 같으면 뒤쪽 조각을 고른다. 가맹점은 보통 뒤에 온다.
            if chars >= 2
                && name.chars().any(char::is_alphabetic)
                && best.as_ref().is_none_or(|b| chars >= b.chars().count())
            {
                best = Some(
                    name.chars()
                        .take(MAX_CHARS)
                        .collect::<String>()
                        .trim_end()
                        .to_string(),
                );
            }
        }
    }
    best
}
