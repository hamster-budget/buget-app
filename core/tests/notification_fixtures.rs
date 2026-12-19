use ledger_core::*;
use serde::Deserialize;

#[derive(Deserialize)]
struct Fixture {
    name: String,
    source_kind: String,
    source_issuer: Option<String>,
    package: String,
    title: String,
    text: String,
    posted_at: String,
    expect: Expect,
}

#[derive(Debug, Deserialize, PartialEq)]
struct Expect {
    outcome: String,
    amount: Option<i64>,
    merchant: Option<String>,
    occurred_at: Option<String>,
    issuer: Option<String>,
    reason: Option<String>,
}

/// "2026-12-10T18:01"
fn parse_time(s: &str) -> LocalDateTime {
    let n: Vec<i32> = s
        .split(['-', 'T', ':'])
        .map(|p| p.parse().unwrap())
        .collect();
    LocalDateTime {
        date: LocalDate {
            year: n[0],
            month: n[1],
            day: n[2],
        },
        hour: n[3],
        minute: n[4],
    }
}

fn format_time(t: &LocalDateTime) -> String {
    format!(
        "{:04}-{:02}-{:02}T{:02}:{:02}",
        t.date.year, t.date.month, t.date.day, t.hour, t.minute
    )
}

fn actual(outcome: ParseOutcome) -> Expect {
    let (name, amount, merchant, occurred_at, issuer, reason) = match outcome {
        ParseOutcome::Approved { payment: p } => (
            "approved",
            Some(p.amount),
            p.merchant,
            Some(p.occurred_at),
            p.issuer,
            None,
        ),
        ParseOutcome::Cancelled { payment: p } => (
            "cancelled",
            Some(p.amount),
            p.merchant,
            Some(p.occurred_at),
            p.issuer,
            None,
        ),
        ParseOutcome::NeedsReview {
            reason,
            amount,
            merchant,
            occurred_at,
            issuer,
        } => (
            "needs_review",
            amount,
            merchant,
            Some(occurred_at),
            issuer,
            Some(format!("{reason:?}")),
        ),
        ParseOutcome::NotPayment => ("not_payment", None, None, None, None, None),
    };
    Expect {
        outcome: name.into(),
        amount,
        merchant,
        occurred_at: occurred_at.as_ref().map(format_time),
        issuer,
        reason,
    }
}

#[test]
fn all_fixtures_parse_as_expected() {
    let fixtures: Vec<Fixture> =
        serde_json::from_str(include_str!("fixtures/notifications.json")).unwrap();
    assert!(fixtures.len() >= 13);
    let mut failures = vec![];
    for f in fixtures {
        let n = RawNotification {
            source_kind: match f.source_kind.as_str() {
                "sms" => SourceKind::Sms,
                "messenger" => SourceKind::Messenger,
                "card_app" => SourceKind::CardApp,
                other => panic!("{}: 알 수 없는 source_kind {other}", f.name),
            },
            source_issuer: f.source_issuer,
            package: f.package,
            title: f.title,
            text: f.text,
            posted_at: parse_time(&f.posted_at),
            when_millis: 1,
        };
        let got = actual(parse_notification(&n));
        if got != f.expect {
            failures.push(format!(
                "{}\n  기대 {:?}\n  실제 {:?}",
                f.name, f.expect, got
            ));
        }
    }
    assert!(failures.is_empty(), "\n{}", failures.join("\n"));
}
