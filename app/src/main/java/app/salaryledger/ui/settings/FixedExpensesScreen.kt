package app.salaryledger.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.salaryledger.App
import app.salaryledger.data.FixedExpense
import app.salaryledger.data.reportingFailure
import app.salaryledger.ui.components.LedgerField
import app.salaryledger.ui.components.PrimaryButton
import app.salaryledger.ui.components.SoftButton
import app.salaryledger.ui.components.TextLink
import app.salaryledger.ui.components.TopBar
import app.salaryledger.ui.form.AMOUNT_DIGITS
import app.salaryledger.ui.form.ThousandsTransformation
import app.salaryledger.ui.form.digitsOnly
import app.salaryledger.ui.format.formatWon
import app.salaryledger.ui.onboarding.FIXED_NAME_MAX
import app.salaryledger.ui.onboarding.fixedCaption
import app.salaryledger.ui.onboarding.fixedExpenseFrom
import app.salaryledger.ui.theme.SalaryLedgerTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 보안 규칙이 한 기간에 받는 고정지출 개수. 넘으면 저장이 거부되므로 더 넣지 못하게 한다. */
private const val FIXED_MAX = 50

/** 들어오는 길은 설정 화면(Task 16)에서 붙인다. 모양은 Figma "B · 12 고정지출 관리" 차례에 맞춘다. */
@Composable
fun FixedExpensesScreen(onBack: () -> Unit) {
    val container = (LocalContext.current.applicationContext as App).container
    val uid = container.auth.uid.collectAsState().value ?: return
    val repos = remember(uid) { container.repositories(uid) }
    val items by remember(repos) { repos.settings.fixedExpenses() }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).wrapContentWidth().widthIn(max = 600.dp)) {
            TopBar("고정지출 관리", onBack)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 24.dp)) {
                FixedExpenseSection(items) { scope.launch { reportingFailure { repos.applyFixedExpense(it, LocalDate.now()) } } }
            }
        }
    }
}

/**
 * 고정지출 목록과 추가·수정 대화상자(Figma "B · 03 월급 설정"의 고정지출 부분). 월급 설정 화면과 고정지출 관리 화면이 함께 쓴다.
 * [onSave]는 저장할 항목을 받는다. 지울 때는 [FixedExpense.active]가 false인 항목이 온다.
 */
@Composable
fun FixedExpenseSection(items: List<FixedExpense>, onSave: (FixedExpense) -> Unit) {
    val colors = MaterialTheme.colorScheme
    // 대화상자가 열려 있는지와, 고치는 중이면 그 항목의 ID. 화면을 돌려도 남는다.
    var open by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Column {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("고정지출", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = colors.secondary)
                Text("합계 ${formatWon(items.sumOf { it.amount })}", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            if (items.isEmpty()) {
                Text(
                    "월세, 통신비, 구독료처럼 매월 정해진 날에 나가는 돈을 넣어 주세요",
                    Modifier.padding(vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            items.sortedWith(compareBy({ it.dayOfMonth }, { it.name })).forEach { item ->
                // 글자의 줄 높이가 Figma보다 커서 위아래 여백을 14에서 12로 줄여 줄 간격(67)을 맞춘다.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = "수정") {
                            editingId = item.id
                            open = true
                        }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(item.name, style = MaterialTheme.typography.labelLarge)
                        Text(fixedCaption(item), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Text(formatWon(item.amount), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "pnum"))
                }
                HorizontalDivider(color = colors.outlineVariant)
            }
        }
        if (items.size < FIXED_MAX) {
            SoftButton("고정지출 추가", onClick = {
                editingId = null
                open = true
            })
        }
    }

    // 고치던 항목을 아직 못 읽었으면(화면을 돌린 직후) 기다린다. 그대로 열면 새 항목으로 저장된다.
    val editing = items.firstOrNull { it.id == editingId }
    if (open && (editingId == null || editing != null)) {
        FixedExpenseDialog(
            initial = editing,
            onDismiss = { open = false },
            onSave = {
                open = false
                onSave(it)
            },
        )
    }
}

/** 추가·수정 대화상자. Figma "B · 14 고정지출 추가" 차례에 화면으로 바꾼다. 지금은 부품만 버전 B의 것을 쓴다. */
@Composable
private fun FixedExpenseDialog(initial: FixedExpense?, onDismiss: () -> Unit, onSave: (FixedExpense) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(initial?.amount?.toString().orEmpty()) }
    var day by rememberSaveable { mutableStateOf(initial?.dayOfMonth?.toString().orEmpty()) }
    // 삭제는 한 번 더 묻는다.
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    val result = fixedExpenseFrom(initial, name, amount, day)
    val badDay = day.isNotEmpty() && (day.toIntOrNull() ?: 0) !in 1..31
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = colors.background) {
            if (confirmingDelete && initial != null) {
                Column(Modifier.padding(20.dp)) {
                    Text("${initial.name} 항목을 삭제할까요?", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "지난달 기록은 그대로 남아요",
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftButton("취소", onClick = { confirmingDelete = false }, Modifier.weight(1f).heightIn(min = 56.dp))
                        PrimaryButton("삭제", onClick = { onSave(initial.copy(active = false)) }, Modifier.weight(1f))
                    }
                }
            } else {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
                    Row(Modifier.padding(bottom = 12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (initial == null) "고정지출 추가" else "고정지출 수정",
                            Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                        )
                        if (initial != null) {
                            TextLink(AnnotatedString("삭제"), { confirmingDelete = true }, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    LedgerField(
                        label = "이름",
                        value = name,
                        // 글자 수는 보안 규칙과 같은 방식(UTF-16 단위)으로 센다. 이모지가 반으로 잘리면 그 글자는 버린다.
                        onValueChange = { text -> name = text.take(FIXED_NAME_MAX).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it } },
                        placeholder = "예: 월세",
                    )
                    LedgerField(
                        label = "금액",
                        value = amount,
                        onValueChange = { amount = digitsOnly(it, AMOUNT_DIGITS) },
                        modifier = Modifier.padding(top = 16.dp),
                        placeholder = "0",
                        suffix = "원",
                        keyboardType = KeyboardType.Number,
                        visualTransformation = ThousandsTransformation,
                    )
                    LedgerField(
                        label = "나가는 날",
                        value = day,
                        onValueChange = { day = digitsOnly(it, 2) },
                        modifier = Modifier.padding(top = 16.dp),
                        placeholder = "예: 25",
                        suffix = "일",
                        helper = if (badDay) "1~31 사이로 입력해 주세요" else "31일로 하면 매월 말일에 나가요",
                        isError = badDay,
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    )
                    Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftButton("취소", onClick = onDismiss, Modifier.weight(1f).heightIn(min = 56.dp))
                        PrimaryButton(if (initial == null) "추가" else "수정", onClick = { result?.let(onSave) }, Modifier.weight(1f), enabled = result != null)
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FixedExpenseSectionPreview() {
    SalaryLedgerTheme {
        Column {
            FixedExpenseSection(
                listOf(FixedExpense("a", "월세", 450_000, 25, null, true), FixedExpense("b", "넷플릭스", 17_000, 15, "넷플릭스", true)),
            ) {}
        }
    }
}
