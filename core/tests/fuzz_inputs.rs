use ledger_core::*;

#[test]
fn arbitrary_text_never_panics() {
    const PARTS: [&str; 44] = [
        "가",
        "힣",
        "홍",
        "동",
        "님",
        "원",
        "만",
        "0",
        "1",
        "2",
        "9",
        "a",
        "Z",
        ",",
        "*",
        "/",
        ":",
        ".",
        "-",
        "(",
        ")",
        "[",
        "]",
        "|",
        "\n",
        " ",
        "승인",
        "취소",
        "누적",
        "잔액",
        "USD",
        "$",
        "월",
        "일",
        "개월",
        "할부",
        "[Web발신]",
        "신한카드",
        "KB",
        "12/10 18:00",
        "41,000원",
        "🍗",
        "é",
        "\u{0}",
    ];
    let mut seed = 0x9E37_79B9_7F4A_7C15_u64;
    let mut next = move || {
        seed ^= seed << 13;
        seed ^= seed >> 7;
        seed ^= seed << 17;
        seed
    };
    let kinds = [SourceKind::Sms, SourceKind::Messenger, SourceKind::CardApp];
    for i in 0..5_000 {
        // 길이 0~3000자. 대부분은 해석 대상이 되는 2000자 이하로 만든다.
        let len = if i % 10 == 0 {
            next() % 3001
        } else {
            next() % 400
        };
        let mut text = String::new();
        while (text.chars().count() as u64) < len {
            text.push_str(PARTS[(next() % PARTS.len() as u64) as usize]);
        }
        let n = RawNotification {
            source_kind: kinds[i % 3].clone(),
            source_issuer: None,
            package: "x".into(),
            title: "신한카드".into(),
            text,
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
        };
        match parse_notification(&n) {
            ParseOutcome::Approved { payment } | ParseOutcome::Cancelled { payment } => {
                assert!((1..=999_999_999).contains(&payment.amount));
                assert!(
                    payment
                        .merchant
                        .is_none_or(|m| (2..=40).contains(&m.chars().count()))
                );
            }
            ParseOutcome::NeedsReview { .. } | ParseOutcome::NotPayment => {}
        }
    }
}
