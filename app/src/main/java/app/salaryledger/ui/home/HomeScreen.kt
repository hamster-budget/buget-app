package app.salaryledger.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.salaryledger.R
import app.salaryledger.mock.Category
import app.salaryledger.mock.HOME_MOCK_START
import app.salaryledger.mock.homeMocks
import app.salaryledger.ui.theme.SalaryLedgerTheme
import app.salaryledger.ui.theme.color
import app.salaryledger.ui.theme.icon
import app.salaryledger.ui.theme.label

// 글자의 왼쪽 끝은 두 줄뿐이다. 화면 가장자리에서 20dp, 그리고 색 칩이나 상자 안쪽인 40dp.
private val Gutter = 20.dp
private val ChipSize = 10.dp
private val ChipGap = 10.dp

// 두 줄이 되는 문장은 마지막 줄에 낱말 하나만 남지 않게 줄 길이를 고르게 나눈다.
private val Balanced = LineBreak.Heading.copy(wordBreak = LineBreak.WordBreak.Phrase)

private val GlyphOnTile = Color(0xFF16181D)

// "남은 돈" 패널은 밝은 화면에서도 어두우므로 초과 표시는 늘 밝은 빨강을 쓴다.
private val OverOnPanel = Color(0xFFFF8177)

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
    val colors = MaterialTheme.colorScheme
    // 위와 옆은 시스템 줄을 피하고, 아래는 내용이 시스템 줄 밑으로 이어지다가 끝에서만 여백을 둔다.
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding) // 스크롤한 내용이 상태 표시줄과 겹치지 않게 스크롤 바깥에 둔다.
                .verticalScroll(rememberScrollState())
                .wrapContentWidth()
                .widthIn(max = 600.dp) // 가로 화면과 폴더블에서 줄이 너무 길어지지 않게 한다.
                .navigationBarsPadding()
                .padding(bottom = 32.dp),
        ) {
            TopBar(state, onPrev, onNext, onAdd, onOpenSettings)
            if (state.notificationAccessMissing) AccessBanner(onEnableAccess)
            if (state.needsReviewCount > 0) ReviewNotice(state.needsReviewCount, onOpenReview)
            Income(state, onOpenIncome)
            Remaining(state)

            SectionHeader("카테고리별 지출", Modifier.padding(top = 16.dp)) {
                Row(
                    Modifier
                        .offset(x = 6.dp) // 화살표 그림 오른쪽의 빈 여백만큼 밀어 금액 열과 끝을 맞춘다.
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onOpenAll)
                        .heightIn(min = 48.dp)
                        .padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("전체 보기", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                    Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, Modifier.size(20.dp), tint = colors.outline)
                }
            }
            if (state.categories.isEmpty()) {
                Text(
                    "아직 기록된 지출이 없어요",
                    Modifier.padding(horizontal = Gutter, vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            state.categories.forEach { row -> CategoryItem(row) { onOpenCategory(row.category) } }

            if (state.fixedRows.isNotEmpty()) {
                Box(Modifier.padding(vertical = 16.dp).fillMaxWidth().height(8.dp).background(colors.surfaceContainer))
                SectionHeader("고정지출") {
                    val pending = state.fixedRows.count { !it.done }
                    Text(
                        if (pending > 0) "예정 ${pending}건" else "모두 완료",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                state.fixedRows.forEach { row -> FixedItem(row) { onEditFixed(row.fixedId) } }
            }
        }
    }
}

@Composable
private fun TopBar(state: HomeUiState, onPrev: () -> Unit, onNext: () -> Unit, onAdd: () -> Unit, onOpenSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(end = 4.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrev, enabled = state.canGoPrev) {
                Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = "이전 기간")
            }
            Text(
                state.periodLabel,
                // 기간을 넘겨도 화살표가 움직이지 않게 폭을 정해 둔다.
                Modifier.weight(1f, fill = false).widthIn(min = 116.dp),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "pnum"),
                textAlign = TextAlign.Center,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 17.sp, stepSize = 1.sp),
            )
            IconButton(onClick = onNext, enabled = state.canGoNext) {
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = "다음 기간")
            }
        }
        // 직접 입력은 보조 수단이다. 떠 있는 버튼은 금액을 가리므로 위쪽 줄에 둔다.
        IconButton(onClick = onAdd) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = "지출 직접 입력")
        }
        IconButton(onClick = onOpenSettings) {
            Icon(painterResource(R.drawable.ic_settings), contentDescription = "설정")
        }
    }
}

@Composable
private fun AccessBanner(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter).padding(bottom = 12.dp),
        shape = RoundedCornerShape(16.dp),
        color = colors.errorContainer,
        contentColor = colors.onSurface,
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_notifications_off), contentDescription = null, Modifier.size(20.dp), tint = colors.error)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("자동 기록이 멈췄어요", style = MaterialTheme.typography.titleSmall)
                Text("알림 접근 권한이 꺼져 있어 카드 결제 알림을 읽지 못해요", style = MaterialTheme.typography.bodySmall.copy(lineBreak = Balanced), color = colors.onSurfaceVariant)
            }
            Text(
                "권한 켜기",
                Modifier.background(colors.error, CircleShape).padding(horizontal = 14.dp, vertical = 10.dp),
                color = colors.onError,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun ReviewNotice(count: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter).padding(bottom = 12.dp),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainer,
    ) {
        Row(Modifier.padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("확인이 필요한 지출 ${count}건", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = colors.outline)
        }
    }
}

/** 월급에서 저축과 고정지출을 빼면 쓸 수 있는 돈이 남는다. 가장 진한 조각이 아래 패널이 다루는 돈이다. */
@Composable
private fun Income(state: HomeUiState, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "추가 수입 입력", onClick = onClick)
            .padding(horizontal = Gutter)
            .padding(top = 8.dp, bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(state.incomeLabel, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, Modifier.size(20.dp), tint = colors.outline)
            }
            Text(state.incomeText, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleMedium)
        }
        state.incomeNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
        SegmentBar(
            listOf(colors.tertiary, colors.secondary, colors.primary).zip(state.allocation),
            height = 8.dp,
            modifier = Modifier.padding(vertical = 12.dp),
        )
        AllocationRow(colors.tertiary, "저축", "−${state.savingsText}")
        AllocationRow(colors.secondary, "고정지출", "−${state.fixedText}")
        // 쓸 수 있는 돈이 없으면 바에 검은 조각도 없다. 칩도 비운다.
        AllocationRow(colors.primary.takeIf { (state.allocation.getOrNull(2) ?: 0f) > 0f }, "쓸 수 있는 돈", state.spendableText, strong = true)
    }
}

/** [color]가 null이면 칩을 테두리만 그린다. */
@Composable
private fun AllocationRow(color: Color?, name: String, amount: String, strong: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val textColor = when {
        strong && amount.startsWith("−") -> colors.error
        strong -> colors.onSurface
        else -> colors.onSurfaceVariant
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Chip(color)
        Text(
            name,
            Modifier.weight(1f).padding(start = ChipGap),
            style = if (strong) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = if (strong) colors.onSurface else colors.onSurfaceVariant,
        )
        Text(
            amount,
            Modifier.padding(start = 12.dp),
            style = if (strong) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = textColor,
        )
    }
}

@Composable
private fun Remaining(state: HomeUiState) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter),
        shape = RoundedCornerShape(24.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        // 어두운 화면에서는 패널이 바탕과 비슷해서 테두리로 구분한다.
        border = if (isSystemInDarkTheme()) BorderStroke(1.dp, colors.onPrimaryContainer.copy(alpha = 0.1f)) else null,
    ) {
        val quiet = LocalContentColor.current.copy(alpha = 0.64f)
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp)) {
            Text(state.headline, style = MaterialTheme.typography.bodyMedium, color = quiet)
            Text(
                amountWithSmallUnit(state.headlineAmount),
                Modifier.offset(x = (-2).dp), // 큰 숫자의 왼쪽 여백을 빼서 위아래 글자와 끝을 맞춘다.
                style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "pnum"),
                color = if (state.bar.budgetMarker != null) OverOnPanel else LocalContentColor.current,
                maxLines = 1,
                // 금액이 길거나 글자를 키워도 한 줄에 들어가게 줄인다.
                autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 40.sp, stepSize = 2.sp),
            )
            Text(
                // 줄이 바뀔 때 "1,193,100원 중"이 한 덩어리로 남게 그 사이를 줄바꿈 없는 공백으로 바꾼다.
                state.usedLine.replace("원 중", "원\u00A0중"),
                style = MaterialTheme.typography.bodyMedium.copy(lineBreak = Balanced, fontFeatureSettings = "pnum"),
                color = quiet,
            )
            BudgetBar(state.bar, state.barDescription, Modifier.padding(top = BudgetBarLabelRoom), markerColor = OverOnPanel)
        }
    }
}

/** "704,936원", "68,000원 초과"에서 숫자만 크게 두고 나머지는 작게 쓴다. */
private fun amountWithSmallUnit(text: String) = buildAnnotatedString {
    val number = text.takeWhile { it.isDigit() || it == ',' }
    append(number)
    withStyle(SpanStyle(fontSize = 0.5.em, fontWeight = FontWeight.SemiBold, letterSpacing = 0.em)) {
        append(text.drop(number.length))
    }
}

@Composable
private fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = Gutter), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        trailing()
    }
}

/** 아이콘 바탕색이 위쪽 바의 조각 색과 같다. */
@Composable
private fun CategoryItem(row: CategoryRow, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 60.dp).padding(horizontal = Gutter, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).background(row.category.color(), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            // 흰 그림은 노랑, 하늘, 주황 바탕에서 잘 안 보인다. 먹색은 열두 바탕색 모두에서 대비가 3:1 이상이다.
            Icon(painterResource(row.category.icon()), contentDescription = null, Modifier.size(20.dp), tint = GlyphOnTile)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(row.category.label(), style = MaterialTheme.typography.bodyLarge)
            Text("지출의 ${row.shareText}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Text(row.amountText, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleMedium)
    }
}

/** 이미 나간 항목은 옅게 쓰고, 나갈 항목에는 "예정" 딱지를 붙인다. */
@Composable
private fun FixedItem(row: FixedRow, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    // dueText는 "25일 · 완료"처럼 날짜와 상태가 함께 온다.
    val day = row.dueText.substringBefore(" · ")
    val status = row.dueText.substringAfter(" · ", "")
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 60.dp).padding(horizontal = Gutter, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.name, style = MaterialTheme.typography.bodyLarge)
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (row.done) {
                    Text("$day $status", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                } else {
                    Text(day, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    Text(
                        status,
                        Modifier.padding(start = 6.dp).background(colors.surfaceContainer, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
        Text(
            row.amountText,
            Modifier.padding(start = 12.dp),
            style = if (row.done) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium,
            color = if (row.done) colors.onSurfaceVariant else colors.onSurface,
        )
    }
}

/** [color]가 null이면 테두리만 그린다. */
@Composable
private fun Chip(color: Color?) {
    val shape = RoundedCornerShape(3.dp)
    Box(
        if (color != null) Modifier.size(ChipSize).background(color, shape)
        else Modifier.size(ChipSize).border(1.5.dp, MaterialTheme.colorScheme.outline, shape),
    )
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun HomeScreenPreview() {
    SalaryLedgerTheme { HomeScreen(homeMocks[HOME_MOCK_START], {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) }
}
