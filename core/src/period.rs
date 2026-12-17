use crate::types::LocalDate;
use chrono::{Datelike, Days, Months, NaiveDate};

/// 양 끝을 포함한다.
#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct Period {
    pub start: LocalDate,
    pub end: LocalDate,
}

#[uniffi::export]
pub fn payday_on_or_before(date: LocalDate, payday: i32) -> LocalDate {
    let date = to_naive(&date);
    let this_month = day_in_month(date, payday);
    from_naive(if this_month <= date {
        this_month
    } else {
        day_in_month(date - Months::new(1), payday)
    })
}

/// `date`보다 뒤의 첫 월급일.
#[uniffi::export]
pub fn next_payday_after(date: LocalDate, payday: i32) -> LocalDate {
    from_naive(day_on_or_after(to_naive(&date) + Days::new(1), payday))
}

#[uniffi::export]
pub fn period_containing(date: LocalDate, payday: i32) -> Period {
    let next = day_on_or_after(to_naive(&date) + Days::new(1), payday);
    Period {
        start: payday_on_or_before(date, payday),
        end: from_naive(next - Days::new(1)),
    }
}

/// 기간 안에 `day_of_month`가 없으면 기간의 종료일.
#[uniffi::export]
pub fn due_date_in_period(period: Period, day_of_month: i32) -> LocalDate {
    let due = day_on_or_after(to_naive(&period.start), day_of_month);
    from_naive(due.min(to_naive(&period.end)))
}

fn day_on_or_after(date: NaiveDate, day: i32) -> NaiveDate {
    let this_month = day_in_month(date, day);
    if this_month >= date {
        this_month
    } else {
        day_in_month(date + Months::new(1), day)
    }
}

/// `date`가 속한 달의 `day`일. 그 달에 없는 날이면 말일.
fn day_in_month(date: NaiveDate, day: i32) -> NaiveDate {
    let first = date - Days::new(date.day0().into());
    let last = first + Months::new(1) - Days::new(1);
    first + Days::new((day.clamp(1, last.day() as i32) - 1) as u64)
}

fn to_naive(date: &LocalDate) -> NaiveDate {
    // 연도를 1~9999로 맞춰 이후의 날짜 덧셈·뺄셈이 chrono 범위를 넘지 않게 한다.
    let first =
        NaiveDate::from_ymd_opt(date.year.clamp(1, 9999), date.month.clamp(1, 12) as u32, 1)
            .expect("범위를 맞춘 연·월의 1일은 항상 있다");
    day_in_month(first, date.day)
}

fn from_naive(date: NaiveDate) -> LocalDate {
    LocalDate {
        year: date.year(),
        month: date.month() as i32,
        day: date.day() as i32,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn d(y: i32, m: i32, day: i32) -> LocalDate {
        LocalDate {
            year: y,
            month: m,
            day,
        }
    }

    #[test]
    fn period_mid_month() {
        let p = period_containing(d(2026, 12, 16), 25);
        assert_eq!((p.start, p.end), (d(2026, 11, 25), d(2026, 12, 24)));
    }
    #[test]
    fn period_on_payday_starts_new_period() {
        let p = period_containing(d(2026, 12, 25), 25);
        assert_eq!((p.start, p.end), (d(2026, 12, 25), d(2027, 1, 24)));
    }
    #[test]
    fn payday_31_clamps_to_last_day() {
        let p = period_containing(d(2027, 2, 10), 31);
        assert_eq!((p.start, p.end), (d(2027, 1, 31), d(2027, 2, 27)));
        let p = period_containing(d(2027, 2, 28), 31);
        assert_eq!((p.start, p.end), (d(2027, 2, 28), d(2027, 3, 30)));
    }
    #[test]
    fn leap_year_february() {
        let p = period_containing(d(2028, 2, 29), 30);
        assert_eq!((p.start, p.end), (d(2028, 2, 29), d(2028, 3, 29)));
    }
    #[test]
    fn payday_1_is_calendar_month() {
        let p = period_containing(d(2026, 12, 16), 1);
        assert_eq!((p.start, p.end), (d(2026, 12, 1), d(2026, 12, 31)));
    }
    #[test]
    fn next_payday() {
        assert_eq!(next_payday_after(d(2026, 12, 16), 25), d(2026, 12, 25));
        assert_eq!(next_payday_after(d(2026, 12, 25), 25), d(2027, 1, 25));
    }
    #[test]
    fn due_dates() {
        let p = Period {
            start: d(2026, 12, 25),
            end: d(2027, 1, 24),
        };
        assert_eq!(due_date_in_period(p.clone(), 25), d(2026, 12, 25));
        assert_eq!(due_date_in_period(p.clone(), 10), d(2027, 1, 10));
        assert_eq!(due_date_in_period(p, 31), d(2026, 12, 31));
        let feb = Period {
            start: d(2027, 1, 31),
            end: d(2027, 2, 27),
        };
        assert_eq!(due_date_in_period(feb, 30), d(2027, 2, 27)); // 기간 안에 30일이 없으면 종료일
    }
    #[test]
    fn out_of_range_inputs_do_not_panic() {
        let _ = period_containing(d(2026, 13, 40), 0);
        let _ = period_containing(d(2026, 2, 31), 99);
        for extreme in [i32::MIN, i32::MAX] {
            let date = d(extreme, extreme, extreme);
            let p = period_containing(date.clone(), extreme);
            let _ = next_payday_after(date, extreme);
            let _ = due_date_in_period(p, extreme);
        }
    }
}
