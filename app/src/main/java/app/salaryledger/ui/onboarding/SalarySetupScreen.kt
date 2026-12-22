package app.salaryledger.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.salaryledger.App
import app.salaryledger.data.FixedExpense
import app.salaryledger.data.UserSettings
import app.salaryledger.data.reportingFailure
import app.salaryledger.ui.form.AMOUNT_DIGITS
import app.salaryledger.ui.form.LedgerField
import app.salaryledger.ui.form.PrimaryButton
import app.salaryledger.ui.form.ThousandsTransformation
import app.salaryledger.ui.form.digitsOnly
import app.salaryledger.ui.format.formatWon
import app.salaryledger.ui.settings.FixedExpenseSection
import app.salaryledger.ui.theme.SalaryLedgerTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 처음 설정할 때와 설정 화면에서 월급을 고칠 때 함께 쓴다. 저장이 끝나면 [onDone]을 부른다. */
@Composable
fun SalarySetupScreen(onDone: () -> Unit) {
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
        onSalary = { salary = digitsOnly(it, AMOUNT_DIGITS) },
        onPayday = { payday = digitsOnly(it, 2) },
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
    onSalary: (String) -> Unit,
    onPayday: (String) -> Unit,
    onSavings: (String) -> Unit,
    onSaveFixed: (FixedExpense) -> Unit,
    onSave: (UserSettings) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        bottomBar = {
            // 쓸 수 있는 돈과 버튼은 키보드가 올라와도 보인다. 계산식은 목록 아래에 있다.
            Column(
                Modifier
                    .background(colors.background)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .wrapContentWidth()
                    .widthIn(max = 600.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outlineVariant))
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp)) {
                    val spendable = state.spendable()
                    Row(Modifier.padding(bottom = 14.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "한 달에 쓸 수 있는 돈",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                        Text(
                            formatWon(spendable ?: 0),
                            Modifier.padding(start = 12.dp),
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "pnum"),
                            // 월급을 넣기 전에는 옅게 둔다.
                            color = if (spendable == null) colors.outline else if (spendable < 0) colors.error else colors.onSurface,
                            maxLines = 1,
                        )
                    }
                    PrimaryButton(if (isNew) "다음" else "저장", onClick = { settings?.let(onSave) }, enabled = settings != null)
                }
            }
        },
    ) { innerPadding ->
        Column(
            Modifier.fillMaxSize().padding(innerPadding).verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 600.dp).padding(bottom = 24.dp),
        ) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(
                    if (isNew) "월급을 알려 주세요" else "월급 설정",
                    Modifier.padding(top = 24.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    "월급일부터 다음 월급일 전날까지를 한 달로 계산해요",
                    Modifier.padding(top = 8.dp, bottom = 28.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                LedgerField(
                    label = "월급 (실수령액)",
                    value = state.salaryText,
                    onValueChange = onSalary,
                    placeholder = "0",
                    suffix = "원",
                    helper = error.takeIf { errorField == SetupField.SALARY },
                    isError = errorField == SetupField.SALARY,
                    visualTransformation = ThousandsTransformation,
                )
                LedgerField(
                    label = "월급일",
                    value = state.paydayText,
                    onValueChange = onPayday,
                    modifier = Modifier.padding(top = 20.dp),
                    placeholder = "예: 25",
                    suffix = "일",
                    helper = error.takeIf { errorField == SetupField.PAYDAY } ?: "31일로 하면 매월 말일이 월급일이에요",
                    isError = errorField == SetupField.PAYDAY,
                )
                LedgerField(
                    label = "매달 저축할 금액",
                    value = state.savingsText,
                    onValueChange = onSavings,
                    modifier = Modifier.padding(top = 20.dp),
                    placeholder = "0",
                    suffix = "원",
                    helper = error.takeIf { errorField == SetupField.SAVINGS } ?: "적금처럼 따로 모을 돈이에요. 없으면 비워 두세요",
                    isError = errorField == SetupField.SAVINGS,
                    imeAction = ImeAction.Done,
                    visualTransformation = ThousandsTransformation,
                )
            }
            Box(Modifier.padding(top = 28.dp, bottom = 16.dp).fillMaxWidth().height(8.dp).background(colors.surfaceContainer))
            FixedExpenseSection(state.fixed, onSave = onSaveFixed)

            state.formula()?.let {
                Text(
                    it,
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "pnum"),
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun SalarySetupPreview() {
    val fixed = listOf(FixedExpense("a", "월세", 450_000, 25, null, true), FixedExpense("b", "관리비", 70_000, 31, null, true))
    SalaryLedgerTheme { SalarySetupContent(SalarySetupState("2400000", "25", "600000", fixed), null, null, UserSettings(2_400_000, 25, 600_000), true, {}, {}, {}, {}, {}) }
}
