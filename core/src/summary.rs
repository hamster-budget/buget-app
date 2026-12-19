use crate::types::{Category, TxStatus};
use std::cmp::Reverse;
use std::ops::RangeInclusive;

/// 금액으로 받는 값의 범위(원).
const AMOUNT_RANGE: RangeInclusive<i64> = 1..=999_999_999;

/// 월급 외에 들어온 돈. `to_savings`는 그중 저축할 금액이다.
#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct ExtraIncome {
    pub amount: i64,
    pub to_savings: i64,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct FixedItem {
    pub id: String,
    pub amount: i64,
}

/// 한 기간의 월급, 저축, 추가 수입, 고정지출.
#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct PeriodBudget {
    pub salary: i64,
    pub savings: i64,
    pub extra_incomes: Vec<ExtraIncome>,
    pub fixed_items: Vec<FixedItem>,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct TxForSummary {
    pub amount: i64,
    pub category: Category,
    pub status: TxStatus,
    /// 이 지출이 연결된 고정지출 항목.
    pub fixed_id: Option<String>,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct CategoryTotal {
    pub category: Category,
    pub amount: i64,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct Summary {
    pub income_total: i64,
    pub savings_total: i64,
    pub fixed_total: i64,
    /// 쓸 수 있는 돈. 저축과 고정지출이 수입보다 많으면 음수다.
    pub spendable: i64,
    pub spent: i64,
    pub remaining: i64,
    /// 쓸 수 있는 돈을 넘긴 금액. 넘기지 않았으면 0.
    pub over_by: i64,
    /// 금액이 큰 순서.
    pub by_category: Vec<CategoryTotal>,
    pub needs_review_count: i32,
}

/// 바의 한 조각. `category`가 없으면 남은 돈이다.
#[derive(Clone, Debug, PartialEq, uniffi::Record)]
pub struct BarSegment {
    pub category: Option<Category>,
    pub fraction: f64,
}

/// `budget_marker`가 있으면 쓸 수 있는 돈을 넘긴 것이고, 그 값은 바에서 쓸 수 있는 돈이 끝나는 위치다.
#[derive(Clone, Debug, PartialEq, uniffi::Record)]
pub struct BarLayout {
    pub segments: Vec<BarSegment>,
    pub budget_marker: Option<f64>,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum SettingsError {
    SalaryOutOfRange,
    PaydayOutOfRange,
    SavingsExceedsSalary,
}

fn sum(amounts: impl Iterator<Item = i64>) -> i64 {
    amounts.fold(0, i64::saturating_add)
}

#[uniffi::export]
pub fn summarize(budget: PeriodBudget, txs: Vec<TxForSummary>) -> Summary {
    let income_total = budget
        .salary
        .saturating_add(sum(budget.extra_incomes.iter().map(|e| e.amount)));
    let savings_total = budget
        .savings
        .saturating_add(sum(budget.extra_incomes.iter().map(|e| e.to_savings)));

    // 취소됐거나 확인이 필요한 지출, 금액이 0 이하인 지출은 세지 않는다.
    let counted: Vec<&TxForSummary> = txs
        .iter()
        .filter(|t| t.status == TxStatus::Normal && t.amount > 0)
        .collect();
    // 고정지출 항목에 연결된 결제가 있으면 그 합계, 없으면 등록한 금액.
    let fixed_total = sum(budget.fixed_items.iter().map(|item| {
        let mut linked = counted
            .iter()
            .filter(|t| t.fixed_id.as_deref() == Some(item.id.as_str()))
            .map(|t| t.amount)
            .peekable();
        if linked.peek().is_some() {
            sum(linked)
        } else {
            item.amount
        }
    }));

    // 이 기간의 고정지출 항목에 연결된 지출은 일반 지출에서 뺀다.
    // 지워진 항목에 연결돼 있던 지출은 일반 지출로 센다. 빼면 그 돈이 어느 합계에도 잡히지 않는다.
    let is_fixed = |t: &TxForSummary| {
        budget
            .fixed_items
            .iter()
            .any(|item| t.fixed_id.as_deref() == Some(item.id.as_str()))
    };
    let mut by_category: Vec<CategoryTotal> = vec![];
    for t in counted.iter().filter(|t| !is_fixed(t)) {
        match by_category.iter_mut().find(|c| c.category == t.category) {
            Some(total) => total.amount = total.amount.saturating_add(t.amount),
            None => by_category.push(CategoryTotal {
                category: t.category.clone(),
                amount: t.amount,
            }),
        }
    }
    // 금액이 같으면 카테고리 순서대로 둔다. 지출이 들어온 순서에 따라 바가 바뀌지 않게 한다.
    by_category.sort_by_key(|c| (Reverse(c.amount), c.category.clone() as u8));

    let spendable = income_total
        .saturating_sub(savings_total)
        .saturating_sub(fixed_total);
    let spent = sum(by_category.iter().map(|c| c.amount));
    let remaining = spendable.saturating_sub(spent);
    Summary {
        income_total,
        savings_total,
        fixed_total,
        spendable,
        spent,
        remaining,
        over_by: 0_i64.saturating_sub(remaining).max(0),
        by_category,
        needs_review_count: txs
            .iter()
            .filter(|t| t.status == TxStatus::NeedsReview)
            .count()
            .try_into()
            .unwrap_or(i32::MAX),
    }
}

/// 바 전체는 쓸 수 있는 돈이다. 넘겼으면 바 전체가 지출 합계가 되고, 쓸 수 있는 돈의 위치를 `budget_marker`로 알려 준다.
/// 비율은 `spendable`과 `by_category`만으로 계산한다. 나머지 값이 서로 맞지 않아도 비율이 깨지지 않는다.
#[uniffi::export]
pub fn bar_layout(summary: Summary) -> BarLayout {
    let spendable = summary.spendable.max(0);
    let parts: Vec<&CategoryTotal> = summary
        .by_category
        .iter()
        .filter(|c| c.amount > 0)
        .collect();
    let spent = sum(parts.iter().map(|c| c.amount));
    let over = spent > spendable;
    let whole = if over { spent } else { spendable } as f64;
    if whole == 0.0 {
        // 쓸 수 있는 돈도 지출도 없다.
        return BarLayout {
            segments: vec![],
            budget_marker: Some(0.0),
        };
    }
    let mut segments: Vec<BarSegment> = parts
        .iter()
        .map(|c| BarSegment {
            category: Some(c.category.clone()),
            fraction: c.amount as f64 / whole,
        })
        .collect();
    if !over {
        segments.push(BarSegment {
            category: None,
            fraction: (spendable - spent) as f64 / whole,
        });
    }
    BarLayout {
        segments,
        budget_marker: over.then(|| spendable as f64 / whole),
    }
}

/// 월급 1 ~ 999,999,999, 월급일 1 ~ 31, 저축 0 ~ 월급.
#[uniffi::export]
pub fn validate_settings(salary: i64, payday: i32, savings: i64) -> Option<SettingsError> {
    if !AMOUNT_RANGE.contains(&salary) {
        Some(SettingsError::SalaryOutOfRange)
    } else if !(1..=31).contains(&payday) {
        Some(SettingsError::PaydayOutOfRange)
    } else if !(0..=salary).contains(&savings) {
        // 화면에서는 숫자만 입력받으므로 음수 저축은 들어오지 않는다. 들어오면 같은 오류로 막는다.
        Some(SettingsError::SavingsExceedsSalary)
    } else {
        None
    }
}

#[uniffi::export]
pub fn is_valid_amount(amount: i64) -> bool {
    AMOUNT_RANGE.contains(&amount)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn fixed() -> Vec<FixedItem> {
        [
            ("rent", 450_000),
            ("maint", 70_000),
            ("phone", 55_000),
            ("netflix", 17_000),
            ("youtube", 14_900),
        ]
        .iter()
        .map(|(i, a)| FixedItem {
            id: i.to_string(),
            amount: *a,
        })
        .collect()
    }
    fn tx(a: i64, c: Category) -> TxForSummary {
        TxForSummary {
            amount: a,
            category: c,
            status: TxStatus::Normal,
            fixed_id: None,
        }
    }
    fn spec_txs() -> Vec<TxForSummary> {
        vec![
            tx(212_000, Category::Food),
            tx(155_700, Category::Shopping),
            tx(50_550, Category::CafeSnack),
            tx(48_580, Category::Transport),
            tx(21_334, Category::Etc),
        ]
    }
    fn budget() -> PeriodBudget {
        PeriodBudget {
            salary: 2_400_000,
            savings: 600_000,
            extra_incomes: vec![],
            fixed_items: fixed(),
        }
    }
    fn plain(salary: i64) -> PeriodBudget {
        PeriodBudget {
            salary,
            savings: 0,
            extra_incomes: vec![],
            fixed_items: vec![],
        }
    }

    #[test]
    fn spec_example() {
        let s = summarize(budget(), spec_txs());
        assert_eq!(
            (s.fixed_total, s.spendable, s.spent, s.remaining, s.over_by),
            (606_900, 1_193_100, 488_164, 704_936, 0)
        );
        assert_eq!(
            s.by_category[0],
            CategoryTotal {
                category: Category::Food,
                amount: 212_000
            }
        );
        assert_eq!(s.by_category.len(), 5);
    }
    #[test]
    fn extra_income_example() {
        let mut b = budget();
        b.extra_incomes = vec![ExtraIncome {
            amount: 1_000_000,
            to_savings: 700_000,
        }];
        let s = summarize(b, vec![]);
        assert_eq!(
            (s.income_total, s.savings_total, s.spendable),
            (3_400_000, 1_300_000, 1_493_100)
        );
    }
    #[test]
    fn linked_fixed_payment_replaces_registered_amount_and_is_not_spent() {
        let mut t = tx(17_000, Category::Subscription);
        t.fixed_id = Some("netflix".into());
        let s = summarize(budget(), vec![t]);
        assert_eq!((s.fixed_total, s.spent), (606_900, 0));
        let mut t2 = tx(20_000, Category::Subscription);
        t2.fixed_id = Some("netflix".into());
        assert_eq!(summarize(budget(), vec![t2]).fixed_total, 609_900);
    }
    #[test]
    fn cancelled_and_needs_review_are_excluded() {
        let mut a = tx(10_000, Category::Food);
        a.status = TxStatus::Cancelled;
        let mut b = tx(20_000, Category::Food);
        b.status = TxStatus::NeedsReview;
        let s = summarize(budget(), vec![a, b]);
        assert_eq!((s.spent, s.needs_review_count), (0, 1));
    }
    #[test]
    fn bar_within_budget() {
        let l = bar_layout(summarize(budget(), spec_txs()));
        assert_eq!(l.segments.len(), 6);
        assert_eq!(l.budget_marker, None);
        assert!((l.segments[0].fraction - 212_000.0 / 1_193_100.0).abs() < 1e-9);
        assert_eq!(l.segments[5].category, None);
        assert!((l.segments.iter().map(|s| s.fraction).sum::<f64>() - 1.0).abs() < 1e-9);
    }
    #[test]
    fn bar_over_budget() {
        let s = summarize(plain(800_000), vec![tx(868_000, Category::Food)]);
        assert_eq!(s.over_by, 68_000);
        let l = bar_layout(s);
        assert!((l.budget_marker.unwrap() - 800_000.0 / 868_000.0).abs() < 1e-9);
        assert!(l.segments.iter().all(|s| s.category.is_some()));
    }
    #[test]
    fn spendable_zero_or_negative() {
        let b = PeriodBudget {
            salary: 500_000,
            savings: 500_000,
            extra_incomes: vec![],
            fixed_items: fixed(),
        };
        let s = summarize(b.clone(), vec![]);
        assert!(s.spendable < 0);
        let l = bar_layout(s);
        assert!(l.segments.is_empty());
        assert_eq!(l.budget_marker, Some(0.0));
        let l = bar_layout(summarize(b, vec![tx(1_000, Category::Food)]));
        assert!(l.segments.iter().all(|s| s.fraction.is_finite()));
    }
    #[test]
    fn settings_validation() {
        assert_eq!(validate_settings(2_400_000, 25, 600_000), None);
        assert_eq!(
            validate_settings(0, 25, 0),
            Some(SettingsError::SalaryOutOfRange)
        );
        assert_eq!(
            validate_settings(2_400_000, 32, 0),
            Some(SettingsError::PaydayOutOfRange)
        );
        assert_eq!(
            validate_settings(2_400_000, 25, 2_400_001),
            Some(SettingsError::SavingsExceedsSalary)
        );
        assert!(
            is_valid_amount(1)
                && is_valid_amount(999_999_999)
                && !is_valid_amount(0)
                && !is_valid_amount(1_000_000_000)
        );
    }

    #[test]
    fn payment_linked_to_a_removed_fixed_item_counts_as_spending() {
        // 고정지출 항목이 지워져도 그 돈이 합계에서 사라지면 안 된다.
        let mut t = tx(17_000, Category::Subscription);
        t.fixed_id = Some("deleted".into());
        let s = summarize(budget(), vec![t]);
        assert_eq!((s.fixed_total, s.spent), (606_900, 17_000));
        assert_eq!(
            s.by_category,
            vec![CategoryTotal {
                category: Category::Subscription,
                amount: 17_000
            }]
        );
    }
    #[test]
    fn equal_amounts_keep_a_fixed_order() {
        // 금액이 같으면 카테고리 순서대로 둔다. 지출이 들어온 순서에 따라 바가 바뀌면 안 된다.
        let a = summarize(
            plain(100_000),
            vec![tx(1_000, Category::Etc), tx(1_000, Category::Food)],
        );
        let b = summarize(
            plain(100_000),
            vec![tx(1_000, Category::Food), tx(1_000, Category::Etc)],
        );
        assert_eq!(a.by_category, b.by_category);
        assert_eq!(a.by_category[0].category, Category::Food);
    }
    #[test]
    fn spending_exactly_the_budget_is_not_over() {
        let s = summarize(plain(800_000), vec![tx(800_000, Category::Food)]);
        assert_eq!((s.remaining, s.over_by), (0, 0));
        let l = bar_layout(s);
        assert_eq!(l.budget_marker, None);
        assert_eq!(
            l.segments.last(),
            Some(&BarSegment {
                category: None,
                fraction: 0.0
            })
        );
    }
    #[test]
    fn bar_never_has_broken_fractions() {
        // 값이 서로 맞지 않는 합계가 들어와도 비율은 0~1이고 합이 1이다.
        let food = |amount| {
            vec![CategoryTotal {
                category: Category::Food,
                amount,
            }]
        };
        for (spendable, spent, by_category) in [
            (100, 0, food(50)),
            (100, 999, food(50)),
            (0, 0, food(50)),
            (-5, 0, food(0)),
            (100, 50, food(-50)),
            (i64::MAX, i64::MAX, food(i64::MAX)),
            (i64::MIN, 0, vec![]),
        ] {
            let s = Summary {
                income_total: 0,
                savings_total: 0,
                fixed_total: 0,
                spendable,
                spent,
                remaining: 0,
                over_by: 0,
                by_category,
                needs_review_count: 0,
            };
            let l = bar_layout(s);
            assert!(
                l.segments.iter().all(|s| (0.0..=1.0).contains(&s.fraction)),
                "{spendable} {l:?}"
            );
            let total: f64 = l.segments.iter().map(|s| s.fraction).sum();
            assert!(
                l.segments.is_empty() || (total - 1.0).abs() < 1e-9,
                "{spendable} {l:?}"
            );
            assert!(
                l.budget_marker.is_none_or(|m| (0.0..=1.0).contains(&m)),
                "{spendable} {l:?}"
            );
        }
    }
    #[test]
    fn huge_and_negative_values_do_not_panic() {
        let b = PeriodBudget {
            salary: i64::MAX,
            savings: i64::MIN,
            extra_incomes: vec![
                ExtraIncome {
                    amount: i64::MAX,
                    to_savings: i64::MAX
                };
                3
            ],
            fixed_items: vec![
                FixedItem {
                    id: "a".into(),
                    amount: i64::MAX
                };
                3
            ],
        };
        let s = summarize(
            b,
            vec![
                tx(i64::MAX, Category::Food),
                tx(i64::MAX, Category::Food),
                tx(-5, Category::Etc),
            ],
        );
        // 음수 금액은 지출로 세지 않는다.
        assert_eq!(
            s.by_category,
            vec![CategoryTotal {
                category: Category::Food,
                amount: i64::MAX
            }]
        );
        let _ = bar_layout(s);
        assert_eq!(
            validate_settings(2_400_000, 25, -1),
            Some(SettingsError::SavingsExceedsSalary)
        );
        assert_eq!(
            validate_settings(1_000_000_000, 25, 0),
            Some(SettingsError::SalaryOutOfRange)
        );
        assert_eq!(
            validate_settings(2_400_000, 0, 0),
            Some(SettingsError::PaydayOutOfRange)
        );
    }
}
