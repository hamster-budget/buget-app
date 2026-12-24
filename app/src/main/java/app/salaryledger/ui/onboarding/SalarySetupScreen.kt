package app.salaryledger.ui.onboarding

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
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.salaryledger.App
import app.salaryledger.data.FixedExpense
import app.salaryledger.data.UserSettings
import app.salaryledger.data.reportingFailure
import app.salaryledger.ui.components.LedgerField
import app.salaryledger.ui.components.LedgerSelect
import app.salaryledger.ui.components.PrimaryButton
import app.salaryledger.ui.components.TopBar
import app.salaryledger.ui.form.AMOUNT_DIGITS
import app.salaryledger.ui.form.ThousandsTransformation
import app.salaryledger.ui.form.digitsOnly
import app.salaryledger.ui.format.formatWon
import app.salaryledger.ui.settings.FixedExpenseSection
import app.salaryledger.ui.theme.SalaryLedgerTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Figma "B · 03 월급 설정". 처음 설정할 때와 설정 화면에서 월급을 고칠 때 함께 쓴다.
 * 저장이 끝나면 [onDone]을 부른다. 돌아갈 화면이 있으면 [onBack]을 준다.
 */
@Composable
fun SalarySetupScreen(onDone: () -> Unit, onBack: (() -> Unit)? = null) {
    val container = (LocalContext.current.applicationContext as App).container
    val uid = container.auth.uid.collectAsState().value ?: return
    val repos = remember(uid) { container.repositories(uid) }
    val scope = rememberCoroutineScope()

    var salary by rememberSaveable { mutableStateOf("") }
    var payday by rememberSaveable { mutableStateOf("") }
    var savings by rememberSaveable { mutableStateOf("") }
    // 저장된 설정이 있으면 한 번만 채운다. 없으면 처음 설정하는 것이다.
    var loaded by rememberSaveable { mutableStateOf(false) }
    var isNew by rememberSaveable { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    val fixed by remember(repos) { repos.settings.fixedExpenses() }.collectAsState(emptyList())

    LaunchedEffect(repos) {
        if (!loaded) {
            repos.settings.settings().first()?.let {
                salary = it.salary.toString()
                payday = it.payday.toString()
                savings = it.savings.toString()
                isNew = false
            }
            loaded = true
        }
    }

    val state = SalarySetupState(salary, payday, savings, fixed)
    SalarySetupContent(
        state = state,
        error = state.error(),
        errorField = state.errorField(),
        settings = state.settings(),
        isNew = isNew,
        onBack = onBack,
        onSalary = { salary = digitsOnly(it, AMOUNT_DIGITS) },
        onPayday = { payday = it.toString() },
        onSavings = { savings = digitsOnly(it, AMOUNT_DIGITS) },
        onSaveFixed = { scope.launch { reportingFailure { repos.applyFixedExpense(it, LocalDate.now()) } } },
        onSave = { settings ->
            if (!saving) {
                saving = true
                scope.launch {
                    if (reportingFailure { repos.applySettings(settings, LocalDate.now()) }) onDone() else saving = false
                }
            }
        },
    )
}

@Composable
private fun SalarySetupContent(
    state: SalarySetupState,
    error: String?,
    errorField: SetupField?,
    settings: UserSettings?,
    isNew: Boolean,
    onBack: (() -> Unit)?,
    onSalary: (String) -> Unit,
    onPayday: (Int) -> Unit,
    onSavings: (String) -> Unit,
    onSaveFixed: (FixedExpense) -> Unit,
    onSave: (UserSettings) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).wrapContentWidth().widthIn(max = 600.dp)) {
            TopBar("월급 설정", onBack)
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // 한 덩어리로 읽는다.
                Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val spendable = state.spendable()
                    Text("매달 쓸 수 있는 돈", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = colors.onSurfaceVariant)
                    Text(
                        formatWon(spendable ?: 0),
                        style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "pnum"),
                        // 월급을 넣기 전에는 옅게 둔다.
                        color = if (spendable == null) colors.onSurfaceVariant.copy(alpha = 0.6f) else if (spendable < 0) colors.error else colors.onSurface,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 40.sp, stepSize = 2.sp),
                    )
                    // 월급을 넣기 전에도 한 줄 자리를 지켜 아래 칸들이 움직이지 않게 한다.
                    Text(
                        state.formula() ?: "월급 − 저축 − 고정지출",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "pnum"),
                        color = colors.onSurfaceVariant,
                    )
                }
                LedgerField(
                    "월급 (실수령)", state.salaryText, onSalary,
                    placeholder = "0",
                    suffix = "원",
                    helper = error.takeIf { errorField == SetupField.SALARY },
                    isError = errorField == SetupField.SALARY,
                    keyboardType = KeyboardType.Number,
                    visualTransformation = ThousandsTransformation,
                )
                // 글자를 많이 키우면 반쪽 폭에 값이 들어가지 않아 두 칸을 위아래로 쌓는다.
                val payday: @Composable (Modifier) -> Unit = { modifier ->
                    Column(modifier) {
                        var picking by remember { mutableStateOf(false) }
                        val day = state.paydayText.toIntOrNull()
                        LedgerSelect("월급일", day?.let(::fixedDayLabel).orEmpty(), { picking = true }, placeholder = "선택")
                        // 목록은 여섯 줄 높이로 열리고, 고른 날이 둘째 줄에 오게 미리 내려 둔다. 31일은 "매월 말일"로 보인다.
                        val itemHeight = with(LocalDensity.current) { 48.dp.roundToPx() }
                        val menuScroll = rememberScrollState()
                        LaunchedEffect(picking) { if (picking) menuScroll.scrollTo(itemHeight * ((day ?: 1) - 2).coerceAtLeast(0)) }
                        DropdownMenu(
                            picking, { picking = false },
                            Modifier.heightIn(max = 288.dp),
                            scrollState = menuScroll,
                            shape = RoundedCornerShape(16.dp),
                            containerColor = colors.background,
                        ) {
                            (1..31).forEach {
                                val style = MaterialTheme.typography.bodyLarge
                                DropdownMenuItem(
                                    text = { Text(fixedDayLabel(it), style = if (it == day) style.copy(fontWeight = FontWeight.Bold) else style) },
                                    onClick = { onPayday(it); picking = false },
                                )
                            }
                        }
                        if (errorField == SetupField.PAYDAY && error != null) {
                            Text(error, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = colors.error)
                        }
                    }
                }
                val savings: @Composable (Modifier) -> Unit = { modifier ->
                    LedgerField(
                        "저축 목표", state.savingsText, onSavings, modifier,
                        placeholder = "0",
                        suffix = "원",
                        helper = error.takeIf { errorField == SetupField.SAVINGS },
                        isError = errorField == SetupField.SAVINGS,
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                        visualTransformation = ThousandsTransformation,
                    )
                }
                if (LocalDensity.current.fontScale > 1.3f) {
                    payday(Modifier)
                    savings(Modifier)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        payday(Modifier.weight(1f))
                        savings(Modifier.weight(1f))
                    }
                }
                FixedExpenseSection(state.fixed, onSave = onSaveFixed)
                PrimaryButton(if (isNew) "저장하고 시작하기" else "저장", onClick = { settings?.let(onSave) }, enabled = settings != null)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 949)
@Composable
private fun SalarySetupPreview() {
    val fixed = listOf(FixedExpense("a", "월세", 450_000, 25, null, true), FixedExpense("b", "넷플릭스", 17_000, 15, "넷플릭스", true))
    SalaryLedgerTheme { SalarySetupContent(SalarySetupState("2400000", "25", "600000", fixed), null, null, UserSettings(2_400_000, 25, 600_000), true, {}, {}, {}, {}, {}, {}) }
}
