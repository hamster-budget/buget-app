use crate::types::{LocalDate, LocalDateTime};
use chrono::{Datelike, Duration, NaiveDate, NaiveDateTime, Timelike};
use regex::Regex;
use std::sync::LazyLock;

/// `MM/DD HH:mm`, `MM-DD HH:mm`, `MM.DD HH:mm`, `MM월 DD일 HH:mm`. 공백은 있어도 없어도 된다.
/// 초(`:05`)가 붙어 있으면 버린다.
/// `pre`는 일시 바로 앞 글자다. "2026/12/10"의 "26/12"처럼 더 긴 숫자의 뒷부분을 읽지 않게 한다.
pub(super) static DATETIME: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(
        r"(?P<pre>^|[^\d])(\d{1,2})\s*(?:[/.\-]|월)\s*(\d{1,2})일?\s*(\d{1,2}):(\d{2})(?::\d{2})?",
    )
    .expect("고정된 정규식")
});

/// 본문에 적힌 결제 일시. 없거나 믿기 어려우면 알림이 온 시각.
pub(super) fn find_occurred_at(text: &str, posted_at: &LocalDateTime) -> LocalDateTime {
    let Some(posted) = to_naive(
        posted_at.date.year,
        posted_at.date.month,
        posted_at.date.day,
        posted_at.hour,
        posted_at.minute,
    ) else {
        return posted_at.clone();
    };
    for c in DATETIME.captures_iter(text) {
        let n = |i: usize| c[i].parse::<i32>().unwrap_or(-1);
        // 연도는 알림이 온 해로 두되, 그렇게 만든 날짜가 하루 넘게 미래면 전년도로 한다.
        let found = [posted.year(), posted.year() - 1]
            .into_iter()
            .filter_map(|year| to_naive(year, n(2), n(3), n(4), n(5)))
            .find(|at| *at <= posted + Duration::days(1));
        if let Some(at) = found.filter(|at| posted - *at <= Duration::days(3)) {
            return LocalDateTime {
                date: LocalDate {
                    year: at.year(),
                    month: at.month() as i32,
                    day: at.day() as i32,
                },
                hour: at.hour() as i32,
                minute: at.minute() as i32,
            };
        }
    }
    posted_at.clone()
}

/// 달력에 없는 날짜나 시각이면 `None`.
pub(crate) fn to_naive(
    year: i32,
    month: i32,
    day: i32,
    hour: i32,
    minute: i32,
) -> Option<NaiveDateTime> {
    NaiveDate::from_ymd_opt(year, u32::try_from(month).ok()?, u32::try_from(day).ok()?)?
        .and_hms_opt(u32::try_from(hour).ok()?, u32::try_from(minute).ok()?, 0)
}
