package app.salaryledger.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.salaryledger.R
import app.salaryledger.mock.Category
import app.salaryledger.mock.HOME_MOCK_START
import app.salaryledger.mock.homeMocks
import app.salaryledger.ui.theme.SalaryLedgerTheme
import app.salaryledger.ui.theme.color
import app.salaryledger.ui.theme.label

private val SavingsColor = Color(0xFF6B5BD6)
private val FixedColor = Color(0xFFE6B422)
private val SpendableColor = Color(0x732FA56B)

@Composable
fun HomeScreen(
    state: HomeUiState,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenSettings: () -> Unit,
    onEnableAccess: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenIncome: () -> Unit,
    onOpenCategory: (Category) -> Unit,
    onOpenAll: () -> Unit,
    onEditFixed: (String) -> Unit,
    onAdd: () -> Unit,
) {
    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = "지출 직접 입력")
            }
        },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding) // 스크롤한 내용이 상태 표시줄과 겹치지 않게 스크롤 바깥에 둔다.
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 88.dp), // 마지막 줄이 + 버튼에 가리지 않게 한다.
        ) {
            PeriodBar(state, onPrev, onNext, onOpenSettings)
            if (state.notificationAccessMissing) {
                Banner("알림 접근 권한이 꺼져 있어 자동 기록이 멈췄습니다", "권한 켜기", isError = true, onClick = onEnableAccess)
            }
            if (state.needsReviewCount > 0) {
                Banner("확인이 필요한 지출 ${state.needsReviewCount}건", "보기", isError = false, onClick = onOpenReview)
            }
            IncomeCard(state, onOpenIncome)
            Spending(state)
            Spacer(Modifier.height(8.dp))
            state.categories.forEach { row ->
                ItemRow(row.category.label(), row.amountText, chip = row.category.color()) { onOpenCategory(row.category) }
            }
            TextButton(onClick = onOpenAll, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("지출 전체 보기") }
            if (state.fixedRows.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(top = 8.dp, bottom = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    "고정지출",
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                )
                state.fixedRows.forEach { row ->
                    ItemRow(row.name, row.amountText, note = row.dueText, noteStrong = !row.done) { onEditFixed(row.fixedId) }
                }
            }
        }
    }
}

@Composable
private fun PeriodBar(state: HomeUiState, onPrev: () -> Unit, onNext: () -> Unit, onOpenSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.size(48.dp)) // 오른쪽 설정 버튼과 폭을 맞춰 기간을 가운데에 둔다.
        Row(Modifier.weight(1f), Arrangement.Center, Alignment.CenterVertically) {
            IconButton(onClick = onPrev, enabled = state.canGoPrev) {
                Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = "이전 기간")
            }
            Text(
                state.periodLabel,
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            IconButton(onClick = onNext, enabled = state.canGoNext) {
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = "다음 기간")
            }
        }
        IconButton(onClick = onOpenSettings) {
            Icon(painterResource(R.drawable.ic_settings), contentDescription = "설정")
        }
    }
}

@Composable
private fun Banner(text: String, action: String, isError: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (isError) colors.errorContainer else colors.surfaceContainer,
        contentColor = if (isError) colors.onErrorContainer else colors.onSurface,
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(action, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun IncomeCard(state: HomeUiState, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(state.incomeLine, style = MaterialTheme.typography.bodyMedium)
            SegmentBar(
                listOf(SavingsColor, FixedColor, SpendableColor).zip(state.allocation),
                Modifier.padding(top = 12.dp, bottom = 8.dp),
            )
            AllocationRow(SavingsColor, "저축", state.savingsText)
            AllocationRow(FixedColor, "고정지출", state.fixedText)
            AllocationRow(SpendableColor, "쓸 수 있는 돈", state.spendableText)
        }
    }
}

@Composable
private fun AllocationRow(color: Color, name: String, amount: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Chip(color)
        Text(name, Modifier.weight(1f).padding(start = 10.dp), style = MaterialTheme.typography.bodyMedium)
        Amount(amount)
    }
}

@Composable
private fun Spending(state: HomeUiState) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 24.dp)) {
        Text(state.headline, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        Text(
            state.headlineAmount,
            style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = if (state.bar.budgetMarker != null) colors.error else colors.onSurface,
        )
        Text(
            state.usedLine,
            Modifier.padding(top = 2.dp, bottom = 16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        BudgetBar(state.bar, state.barDescription)
    }
}

@Composable
private fun ItemRow(
    name: String,
    amount: String,
    chip: Color? = null,
    note: String? = null,
    noteStrong: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 48.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (chip != null) {
            Chip(chip)
            Spacer(Modifier.size(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            if (note != null) {
                Text(
                    note,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (noteStrong) colors.onSurface else colors.onSurfaceVariant,
                    fontWeight = if (noteStrong) FontWeight.SemiBold else null,
                )
            }
        }
        Amount(amount)
    }
}

@Composable
private fun Chip(color: Color) {
    Box(Modifier.size(12.dp).background(color, RoundedCornerShape(4.dp)))
}

@Composable
private fun Amount(text: String) {
    Text(
        text,
        Modifier.padding(start = 12.dp),
        style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum", letterSpacing = 0.sp),
        fontWeight = FontWeight.SemiBold,
    )
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun HomeScreenPreview() {
    SalaryLedgerTheme { HomeScreen(homeMocks[HOME_MOCK_START], {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) }
}
