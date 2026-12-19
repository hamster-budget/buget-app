use crate::types::Category;
use serde::Deserialize;
use std::collections::BTreeMap;
use std::sync::LazyLock;

/// 사용자가 직접 고친 분류.
#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct MerchantRule {
    pub merchant_key: String,
    pub category: Category,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct Classification {
    pub category: Category,
    /// 법인명 대신 보여 줄 브랜드 이름. "(주)우아한형제들" → "배달의민족"
    pub display_name: Option<String>,
    pub payment_gateway: bool,
}

/// 실제 가게가 아닌 결제대행 이름. 같은 이름으로 전혀 다른 곳의 결제가 온다.
const GATEWAYS: [&str; 33] = [
    "네이버페이",
    "naverpay",
    "네이버파이낸셜",
    "카카오페이",
    "kakaopay",
    "토스페이",
    "토스페이먼츠",
    "tosspayments",
    "이니시스",
    "inicis",
    "나이스페이",
    "nice페이",
    "nicepay",
    "나이스정보통신",
    "kcp",
    "nhnkcp",
    "케이씨피",
    "페이코",
    "payco",
    "스마일페이",
    "danal",
    "paypal",
    "페이팔",
    "모빌리언스",
    "엑심베이",
    "eximbay",
    "페이레터",
    "ksnet",
    "케이에스넷",
    "헥토파이낸셜",
    "갤럭시아머니트리",
    "세틀뱅크",
    "다날페이",
];

struct TableEntry {
    words: Vec<String>,
    display: Option<String>,
    category: Category,
}

/// 법인명·브랜드 → 카테고리 표.
static TABLE: LazyLock<Vec<TableEntry>> = LazyLock::new(|| {
    #[derive(Deserialize)]
    struct Raw {
        r#match: Vec<String>,
        display: Option<String>,
        category: String,
    }
    let raw: Vec<Raw> = serde_json::from_str(include_str!("../data/merchants.json"))
        .expect("테스트로 확인한 내장 파일");
    raw.into_iter()
        .map(|e| TableEntry {
            words: e.r#match,
            display: e.display,
            category: category_from_code(&e.category),
        })
        .collect()
});

/// 이름에 들어 있는 단어 → 카테고리.
static KEYWORDS: LazyLock<Vec<(String, Category)>> = LazyLock::new(|| {
    let raw: BTreeMap<String, String> = serde_json::from_str(include_str!("../data/keywords.json"))
        .expect("테스트로 확인한 내장 파일");
    raw.into_iter()
        .map(|(word, code)| (word, category_from_code(&code)))
        .collect()
});

fn category_from_code(code: &str) -> Category {
    match code {
        "food" => Category::Food,
        "cafe_snack" => Category::CafeSnack,
        "convenience_mart" => Category::ConvenienceMart,
        "shopping" => Category::Shopping,
        "transport" => Category::Transport,
        "subscription" => Category::Subscription,
        "housing_telecom" => Category::HousingTelecom,
        "hobby_leisure" => Category::HobbyLeisure,
        "beauty" => Category::Beauty,
        "health" => Category::Health,
        "etc" => Category::Etc,
        "uncategorized" => Category::Uncategorized,
        other => panic!("알 수 없는 카테고리 코드 {other}"),
    }
}

/// 같은 가맹점을 같은 것으로 알아보기 위한 이름. 회사 표기와 공백을 지우고 영문은 소문자로 바꾼다.
#[uniffi::export]
pub fn merchant_key(name: String) -> String {
    let mut key = name.to_lowercase();
    for marker in ["(주)", "㈜", "주식회사", "(유)", "유한회사"] {
        key = key.replace(marker, "");
    }
    key.chars().filter(|c| !c.is_whitespace()).collect()
}

#[uniffi::export]
pub fn is_payment_gateway(merchant_key: String) -> bool {
    // "다날"은 "판다날드"처럼 다른 이름에 들어 있을 수 있어 이름 전체가 같을 때만 본다.
    merchant_key == "다날"
        || GATEWAYS
            .iter()
            .any(|name| contains_word(&merchant_key, name))
}

/// 순서: 결제대행이면 미분류 → 사용자가 고친 분류 → 표 → 단어 규칙 → 미분류.
#[uniffi::export]
pub fn classify(merchant: Option<String>, rules: Vec<MerchantRule>) -> Classification {
    let key = merchant.map(merchant_key).unwrap_or_default();
    if is_payment_gateway(key.clone()) {
        return Classification {
            category: Category::Uncategorized,
            display_name: None,
            payment_gateway: true,
        };
    }
    // 두 글자 브랜드 이름("컬리", "리디")은 다른 이름에 들어 있기 쉬워 맨 앞에 올 때만 맞는다.
    let at_start =
        |word: &&String| word.chars().count() > SHORT_BRAND_CHARS || key.starts_with(word.as_str());
    let entry = longest(
        &key,
        TABLE
            .iter()
            .flat_map(|e| e.words.iter().filter(at_start).map(move |word| (word, e))),
    );
    let category = rules
        .into_iter()
        .find(|rule| rule.merchant_key == key)
        .map(|rule| rule.category)
        .or_else(|| entry.map(|e| e.category.clone()))
        .or_else(|| {
            longest(
                &key,
                KEYWORDS.iter().map(|(word, category)| (word, category)),
            )
            .cloned()
        })
        .unwrap_or(Category::Uncategorized);
    Classification {
        category,
        display_name: entry.and_then(|e| e.display.clone()),
        payment_gateway: false,
    }
}

/// 키에 들어 있는 단어 중 가장 긴 것의 값. "쿠팡이츠"는 "쿠팡"이 아니라 "쿠팡이츠"로 찾는다.
fn longest<'a, T>(key: &str, words: impl Iterator<Item = (&'a String, T)>) -> Option<T> {
    let mut best: Option<(usize, T)> = None;
    for (word, value) in words {
        let len = word.chars().count();
        if best.as_ref().is_none_or(|(best_len, _)| len > *best_len) && contains_word(key, word) {
            best = Some((len, value));
        }
    }
    best.map(|(_, value)| value)
}

const SHORT_BRAND_CHARS: usize = 2;

/// 영문 단어가 이 길이 이하이면 다른 영단어의 일부일 때 치지 않는다. ("cucina"의 "cu", "market"의 "kt")
/// 긴 단어는 우연히 겹칠 일이 드물어 "youtubepremium"의 "youtube"처럼 붙어 있어도 찾는다.
const SHORT_WORD_CHARS: usize = 4;

/// `key`에 `word`가 들어 있는지.
fn contains_word(key: &str, word: &str) -> bool {
    if word.chars().count() > SHORT_WORD_CHARS {
        return key.contains(word);
    }
    let is_letter = |c: Option<char>| c.is_some_and(|c| c.is_ascii_alphabetic());
    key.match_indices(word).any(|(start, _)| {
        let before = key[..start].chars().next_back();
        let after = key[start + word.len()..].chars().next();
        !(is_letter(word.chars().next()) && is_letter(before))
            && !(is_letter(word.chars().next_back()) && is_letter(after))
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    fn c(m: &str) -> Classification {
        classify(Some(m.into()), vec![])
    }

    #[test]
    fn key_normalizes_company_markers() {
        assert_eq!(merchant_key("(주)우아한형제들".into()), "우아한형제들");
        assert_eq!(
            merchant_key("주식회사 우아한 형제들".into()),
            "우아한형제들"
        );
        assert_eq!(merchant_key("NETFLIX.COM".into()), "netflix.com");
    }
    #[test]
    fn table_maps_legal_name_to_brand() {
        let r = c("(주)우아한형제들");
        assert_eq!(
            (r.category, r.display_name.as_deref()),
            (Category::Food, Some("배달의민족"))
        );
    }
    #[test]
    fn table_covers_required_entries() {
        assert_eq!(c("쿠팡").category, Category::Shopping);
        assert_eq!(c("NETFLIX.COM").category, Category::Subscription);
        assert_eq!(c("스타벅스코리아").category, Category::CafeSnack);
        assert_eq!(c("GS25 역삼점").category, Category::ConvenienceMart);
        assert_eq!(c("카카오T").category, Category::Transport);
        assert_eq!(c("후불교통").category, Category::Transport);
        assert_eq!(c("올리브영 강남").category, Category::Beauty);
    }
    #[test]
    fn keywords_apply_when_table_misses() {
        assert_eq!(c("맛나치킨 역삼점").category, Category::Food);
        assert_eq!(c("튼튼약국").category, Category::Health);
    }
    #[test]
    fn user_rule_wins_over_table() {
        let rules = vec![MerchantRule {
            merchant_key: "쿠팡".into(),
            category: Category::Food,
        }];
        assert_eq!(
            classify(Some("쿠팡".into()), rules).category,
            Category::Food
        );
    }
    #[test]
    fn payment_gateway_is_uncategorized_even_with_rule() {
        let rules = vec![MerchantRule {
            merchant_key: "네이버페이".into(),
            category: Category::Shopping,
        }];
        let r = classify(Some("네이버페이".into()), rules);
        assert_eq!(
            (r.category, r.payment_gateway),
            (Category::Uncategorized, true)
        );
        assert!(is_payment_gateway("kg이니시스".into()));
    }
    #[test]
    fn unknown_and_missing_are_uncategorized() {
        assert_eq!(c("알수없는가게").category, Category::Uncategorized);
        assert_eq!(classify(None, vec![]).category, Category::Uncategorized);
    }
    #[test]
    fn data_files_are_valid() {
        assert!(TABLE.len() >= 60, "merchants.json {}건", TABLE.len());
        assert!(KEYWORDS.len() >= 30, "keywords.json {}건", KEYWORDS.len());
        let mut seen = std::collections::HashSet::new();
        let table_words = TABLE.iter().flat_map(|e| &e.words);
        for word in table_words.chain(KEYWORDS.iter().map(|(word, _)| word)) {
            // 표의 단어는 가맹점 키와 같은 모양이어야 키에서 찾을 수 있다.
            assert_eq!(*word, merchant_key(word.clone()), "키 모양이 아닌 단어");
            assert!(word.chars().count() >= 2, "너무 짧은 단어 {word}");
            assert!(!is_payment_gateway(word.clone()), "결제대행 이름 {word}");
            assert!(seen.insert(word), "두 번 나온 단어 {word}");
        }
        // 미분류는 "스마트"처럼 단어 규칙의 예외를 적을 때만 쓴다.
        assert!(TABLE.iter().all(|e| e.category != Category::Uncategorized));
    }

    #[test]
    fn longest_match_wins() {
        assert_eq!(c("쿠팡이츠").category, Category::Food);
        assert_eq!(c("이마트24 역삼점").category, Category::ConvenienceMart);
        // "마트"가 들어 있지만 마트가 아니다.
        assert_eq!(c("스마트스토어").category, Category::Uncategorized);
        assert_eq!(c("대성할인마트").category, Category::ConvenienceMart);
    }
    #[test]
    fn latin_words_do_not_match_inside_other_words() {
        assert_eq!(c("CU 판교점").category, Category::ConvenienceMart);
        assert_eq!(c("CU판교점").category, Category::ConvenienceMart);
        assert_eq!(c("CUCINA").category, Category::Uncategorized);
        assert_eq!(c("KT통신요금").category, Category::HousingTelecom);
        assert_eq!(c("K-MARKET").category, Category::Uncategorized);
        assert!(!is_payment_gateway("backpack".into()));
        assert!(is_payment_gateway("kcp-쿠팡".into()));
    }
    #[test]
    fn user_rule_keeps_brand_name() {
        let rules = vec![MerchantRule {
            merchant_key: "우아한형제들".into(),
            category: Category::Etc,
        }];
        let r = classify(Some("(주)우아한형제들".into()), rules);
        assert_eq!(
            (r.category, r.display_name.as_deref()),
            (Category::Etc, Some("배달의민족"))
        );
    }
    #[test]
    fn branch_names_are_kept() {
        // 지점 이름이 사라지지 않도록, 법인명일 때만 브랜드 이름으로 바꾼다.
        assert_eq!(c("스타벅스 강남R점").display_name, None);
        assert_eq!(
            c("스타벅스코리아").display_name.as_deref(),
            Some("스타벅스")
        );
    }

    #[test]
    fn words_that_only_look_alike_do_not_match() {
        // 지점 이름의 "주점", "유니버스"의 "버스"처럼 우연히 겹치는 글자.
        for name in [
            "알수없는가게 원주점",
            "한빛상사 전주점",
            "놀유니버스",
            "삼천리자전거",
            "스팀세차장",
            "마이크로웨이브상사",
            "에스알푸드",
            "KAKAOTALK",
        ] {
            assert_eq!(c(name).category, Category::Uncategorized, "{name}");
        }
        assert_eq!(c("그린카페").category, Category::CafeSnack);
        // 두 글자 브랜드 이름은 가맹점 이름의 맨 앞에 올 때만 맞는다.
        for name in ["한컬리지", "아이리디움", "아씨유통"] {
            assert_eq!(c(name).category, Category::Uncategorized, "{name}");
        }
        assert_eq!(c("(주)컬리").category, Category::ConvenienceMart);
        assert_eq!(c("씨유판교").category, Category::ConvenienceMart);
        assert_eq!(c("SKTELECOM").category, Category::HousingTelecom);
        assert_eq!(c("한전식당").category, Category::Food);
    }
    #[test]
    fn long_latin_words_match_inside_other_words() {
        assert_eq!(c("Google YouTubePremium").category, Category::Subscription);
        assert_eq!(c("CAFETERIA 21").category, Category::Uncategorized);
    }
    #[test]
    fn local_shops_are_classified_by_keyword() {
        assert_eq!(c("소문난우동").category, Category::Food);
        assert_eq!(c("할매순대국").category, Category::Food);
        assert_eq!(c("고속버스터미널").category, Category::Transport);
    }
    #[test]
    fn gateway_names_in_other_spellings() {
        for name in [
            "NICE페이먼츠",
            "엔에이치엔케이씨피",
            "네이버파이낸셜",
            "(주)다날",
            "KG이니시스",
        ] {
            assert!(c(name).payment_gateway, "{name}");
        }
        for name in ["스마트로봇카페", "판다날드", "쿠팡"] {
            assert!(!c(name).payment_gateway, "{name}");
        }
    }
}
