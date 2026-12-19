use regex::Regex;
use std::sync::LazyLock;

/// 찾는 단어와 표시 이름.
const TABLE: [(&str, &str); 22] = [
    ("신한", "신한카드"),
    ("삼성", "삼성카드"),
    ("현대", "현대카드"),
    ("KB", "KB국민카드"),
    ("국민", "KB국민카드"),
    ("롯데", "롯데카드"),
    ("우리", "우리카드"),
    ("하나", "하나카드"),
    ("NH", "NH농협카드"),
    ("농협", "NH농협카드"),
    ("BC", "BC카드"),
    ("비씨", "BC카드"),
    ("카카오뱅크", "카카오뱅크"),
    ("토스", "토스뱅크"),
    ("케이뱅크", "케이뱅크"),
    ("씨티", "씨티"),
    ("IBK", "IBK"),
    ("기업", "기업"),
    ("수협", "수협"),
    ("새마을", "새마을"),
    ("신협", "신협"),
    ("우체국", "우체국"),
];

/// 정규식에 넣어 쓰는 카드사 단어 묶음.
pub(super) const WORDS: &str = "신한|삼성|현대|KB|국민|롯데|우리|하나|NH|농협|BC|비씨|카카오뱅크|토스|케이뱅크|씨티|IBK|기업|수협|새마을|신협|우체국";

/// 카드사 단어 뒤에 이런 것이 오면 카드 표기다. "롯데온", "현대홈쇼핑", "하나로마트"는 해당하지 않는다.
pub(super) const CARD_SUFFIX: &str =
    "[^가-힣]|국민|농협|비씨|기업|은행|뱅크|금고|신용|법인|가족|해외|승인|취소|카드|체크";

/// 카드사 단어 뒤에 카드 표기가 이어져야 한다. "하나로마트"의 하나는 카드사가 아니다.
/// 영문 약자는 "ABC마트"의 BC처럼 다른 영단어의 일부이면 카드사로 보지 않는다.
static WORD: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(&format!(
        "(신한|삼성|현대|국민|롯데|우리|하나|농협|비씨|카카오뱅크|토스|케이뱅크|씨티|기업|수협|새마을|신협|우체국\
         |(?-u:\\b)(?:KB|NH|BC|IBK)(?-u:\\b))(?:{CARD_SUFFIX}|$)"
    ))
    .expect("고정된 정규식")
});

/// 본문에서 카드사를 찾는 범위. 카드 문자는 카드사 이름으로 시작하고,
/// 뒤쪽 가맹점 이름("하나로마트", "신한은행ATM")에는 다른 카드사 낱말이 들어갈 수 있다.
const HEAD_CHARS: usize = 20;

/// 표시 이름("신한카드" 등)을 돌려준다. 자격 판정을 통과한 알림에만 쓴다.
pub(super) fn detect_issuer(title: &str, text: &str) -> Option<String> {
    let head: String = text
        .replacen("[Web발신]", "", 1)
        .trim_start()
        .chars()
        .take(HEAD_CHARS)
        .collect();
    let found = WORD.captures(title).or_else(|| WORD.captures(&head))?;
    TABLE
        .iter()
        .find(|(word, _)| *word == &found[1])
        .map(|(_, display)| display.to_string())
}
