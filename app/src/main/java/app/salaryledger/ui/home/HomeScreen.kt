package app.salaryledger.ui.home

import android.app.Activity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.salaryledger.R
import app.salaryledger.mock.HOME_MOCK_START
import app.salaryledger.mock.homeMocks
import app.salaryledger.ui.components.BottomNav
import app.salaryledger.ui.components.NavTab
import app.salaryledger.ui.components.SegmentBar
import app.salaryledger.ui.theme.SalaryLedgerTheme
import app.salaryledger.ui.theme.color
import app.salaryledger.ui.theme.label
import uniffi.ledger_core.Category
import kotlin.math.roundToInt

// 그림 위에 놓이는 글자의 색이다. 그림이 늘 밝아서 어두운 화면에서도 같은 색을 쓴다.
private val HeroInk = Color(0xFF23171E) // B/ink
private val HeroPlum = Color(0xFF441C30) // B/plum
private val HeroCream = Color(0xFFFFF8F0) // B/cream
private val HeroDanger = Color(0xFFBD3722) // B/danger

// 상태 표시줄 아래의 그림 높이(Figma 318 − 상태 표시줄 36). 아래쪽 [SheetOverlap]만큼은 흰 시트에 덮인다.
private val HeroHeight = 282.dp
private val SheetOverlap = 28.dp

/**
 * Figma "B · 04 홈"과 "B · 08 홈 · 예산 초과". 위에는 그림과 남은 돈, 아래 흰 시트에는 월급·사용 현황·고정지출·최근 내역이 있다.
 * [periods]는 고를 수 있는 기간의 이름이고 [onSelectPeriod]는 그 순번을 받는다.
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    periods: List<String>,
    onSelectPeriod: (Int) -> Unit,
    onOpenNotifications: () -> Unit,
    onEnableAccess: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenIncome: () -> Unit,
    onOpenCategory: (Category) -> Unit,
    onOpenFixed: () -> Unit,
    onEditFixed: (String) -> Unit,
    onOpenTransaction: (String) -> Unit,
    onAdd: () -> Unit,
    onSelectTab: (NavTab) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    // 그림이 상태 표시줄 밑으로 다 올라가면 그 자리를 바탕색으로 덮어, 시트의 글자가 시계와 겹치지 않게 한다.
    val heroScroll = with(LocalDensity.current) { (HeroHeight - SheetOverlap).toPx() }
    val covered by remember(heroScroll) { derivedStateOf { (scroll.value / heroScroll).coerceIn(0f, 1f) } }
    val overHero by remember { derivedStateOf { covered < 0.5f } }
    DarkStatusBarIcons(overHero || !isSystemInDarkTheme())

    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column {
            Box(Modifier.weight(1f)) {
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    Hero(state, periods, onSelectPeriod, onOpenNotifications)
                    Sheet(state, onEnableAccess, onOpenReview, onOpenIncome, onOpenCategory, onOpenFixed, onEditFixed, onOpenTransaction) { onSelectTab(NavTab.LIST) }
                }
                Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).graphicsLayer { alpha = covered }.background(colors.background))
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End))
                        .padding(end = 20.dp, bottom = 16.dp)
                        // Figma의 그림자는 주황빛이다(0 8 18, #E8451C 30%).
                        .shadow(10.dp, CircleShape, ambientColor = colors.primary, spotColor = colors.primary)
                        .clip(CircleShape)
                        .background(colors.primary)
                        .clickable(role = Role.Button, onClick = onAdd)
                        .size(56.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_plus), contentDescription = "직접 입력", tint = colors.onPrimary)
                }
            }
            BottomNav(NavTab.HOME, onSelectTab)
        }
    }
}

/** 이 화면이 보이는 동안 상태 표시줄의 아이콘을 어둡게([dark]) 또는 밝게 한다. 떠날 때 화면 밝기에 맞는 값으로 되돌린다. */
@Composable
private fun DarkStatusBarIcons(dark: Boolean) {
    val view = LocalView.current
    val darkTheme = isSystemInDarkTheme()
    DisposableEffect(dark, darkTheme) {
        val controller = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = dark
        onDispose { controller?.isAppearanceLightStatusBars = !darkTheme }
    }
}

@Composable
private fun Hero(state: HomeUiState, periods: List<String>, onSelectPeriod: (Int) -> Unit, onOpenNotifications: () -> Unit) {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxWidth().heightIn(min = statusBar + HeroHeight)) {
        HeroIllustration(Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).wrapContentWidth().widthIn(max = 600.dp)) {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp, end = 22.dp), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onOpenNotifications)) {
                    Icon(painterResource(R.drawable.ic_bell), contentDescription = "알림", Modifier.size(24.dp), tint = HeroPlum)
                }
            }
            // 오른쪽의 햄스터를 가리지 않게 글자는 화면 폭의 60%까지만 쓴다. 아래 여백에는 시트가 덮는 만큼이 들어 있다.
            Column(
                Modifier.fillMaxWidth(0.6f).padding(start = 22.dp, top = 22.dp, bottom = SheetOverlap + 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box {
                    var picking by remember { mutableStateOf(false) }
                    Row(
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "기간 고르기", role = Role.DropdownList) { picking = true },
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${state.periodLabel} ${state.headline}", style = MaterialTheme.typography.labelLarge, color = HeroPlum)
                        Icon(painterResource(R.drawable.ic_chevron_down), contentDescription = null, Modifier.size(18.dp), tint = HeroPlum)
                    }
                    DropdownMenu(picking, { picking = false }, shape = RoundedCornerShape(16.dp), containerColor = MaterialTheme.colorScheme.background) {
                        periods.forEachIndexed { i, period ->
                            val style = MaterialTheme.typography.bodyLarge
                            DropdownMenuItem(
                                text = { Text(period, style = if (period == state.periodLabel) style.copy(fontWeight = FontWeight.Bold) else style) },
                                onClick = { onSelectPeriod(i); picking = false },
                            )
                        }
                    }
                }
                Text(
                    state.headlineAmount,
                    style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "pnum"),
                    color = HeroInk,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 36.sp, stepSize = 2.sp),
                )
                Text(state.usedLine, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 18.sp, fontFeatureSettings = "pnum"), color = HeroInk)
                if (state.paydayText != null) {
                    Text(
                        state.paydayText,
                        Modifier.background(HeroCream, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = HeroDanger,
                    )
                }
            }
        }
    }
}

/**
 * 배경 그림 위에 금화와 두 앞발을 겹쳐 그린다(Figma의 "처음 햄스터 + 자세한 금화").
 * Figma에서 그림은 397.5×318 상자에 놓여 있다. 그 상자가 이 영역을 덮도록 키워 가운데에 두고, 금화와 앞발은 상자 안의 제자리에 그린다.
 */
@Composable
private fun HeroIllustration(modifier: Modifier = Modifier) {
    val hero = ImageBitmap.imageResource(R.drawable.home_hero)
    val coin = ImageBitmap.imageResource(R.drawable.home_hero_coin)
    val pawLeft = ImageBitmap.imageResource(R.drawable.home_hero_paw_left)
    val pawRight = ImageBitmap.imageResource(R.drawable.home_hero_paw_right)
    Canvas(modifier.clipToBounds()) {
        val unit = maxOf(size.width / 397.5f, size.height / 318f)
        val left = (size.width - 397.5f * unit) / 2
        // 가로로 넓은 화면에서는 그림의 위아래가 잘린다. 그때 햄스터(상자 높이의 52% 지점)가 가운데에 오게 한다.
        val top = (size.height / 2 - 0.52f * 318f * unit).coerceIn(size.height - 318f * unit, 0f)
        fun place(image: ImageBitmap, x: Float, y: Float, width: Float, height: Float) = drawImage(
            image,
            dstOffset = IntOffset((left + x * unit).roundToInt(), (top + y * unit).roundToInt()),
            dstSize = IntSize((width * unit).roundToInt(), (height * unit).roundToInt()),
            filterQuality = FilterQuality.High,
        )
        place(hero, 0f, 0f, 397.5f, 318f)
        place(coin, 266.33f, 151.61f, 38.756f, 38.756f)
        place(pawLeft, 260.88f, 161.07f, 10.35f, 14.49f)
        place(pawRight, 293.99f, 167.27f, 14.08f, 15.73f)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Sheet(
    state: HomeUiState,
    onEnableAccess: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenIncome: () -> Unit,
    onOpenCategory: (Category) -> Unit,
    onOpenFixed: () -> Unit,
    onEditFixed: (String) -> Unit,
    onOpenTransaction: (String) -> Unit,
    onOpenAll: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Column(
        Modifier
            .fillMaxWidth()
            .offset(y = -SheetOverlap)
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .wrapContentWidth()
            .widthIn(max = 600.dp)
            .padding(start = 22.dp, end = 22.dp, top = 26.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        // 알림 두 가지는 Figma에 없어 버전 B의 옅은 주황 상자로 만들었다.
        if (state.notificationAccessMissing || state.needsReviewCount > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.notificationAccessMissing) {
                    Notice(R.drawable.ic_bell, "자동 기록이 멈췄어요", "알림 접근 권한이 꺼져 있어 카드 결제 알림을 읽지 못해요", "권한 켜기", onEnableAccess)
                }
                if (state.needsReviewCount > 0) {
                    Notice(R.drawable.ic_alert_circle, "확인이 필요한 지출 ${state.needsReviewCount}건", null, "확인하기", onOpenReview)
                }
            }
        }

        val barSegments = state.bar.segments.mapNotNull { segment -> segment.category?.let { it.color() to segment.fraction.toFloat() } }
        if (state.over != null) {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_alert_circle), contentDescription = null, tint = colors.error)
                    Text("쓸 수 있는 돈을 넘겼어요", style = type.titleMedium, color = colors.error)
                }
                Row(Modifier.padding(top = 12.dp)) {
                    val strong = type.bodyMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "pnum")
                    Text("쓸 수 있는 돈 ${state.spendableText}", Modifier.weight(1f), style = strong)
                    Text(state.over.usedPercentText, style = strong, color = colors.error)
                }
                // 한도 선은 바 위아래로 5씩 나온다.
                BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 12.dp).semantics { contentDescription = state.barDescription }) {
                    SegmentBar(barSegments, Modifier.padding(vertical = 5.dp))
                    state.bar.budgetMarker?.let {
                        Box(Modifier.offset(x = (maxWidth * it.toFloat() - 1.dp).coerceIn(0.dp, maxWidth - 2.dp)).size(2.dp, 18.dp).background(colors.error))
                    }
                }
                Text(
                    state.over.overText,
                    Modifier.fillMaxWidth().padding(top = 1.dp),
                    style = type.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.error,
                    textAlign = TextAlign.End,
                )
            }
        }

        Column(
            Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "수입 자세히 보기", onClick = onOpenIncome),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row {
                Text(state.incomeLabel, Modifier.weight(1f), style = type.titleSmall)
                Text(state.incomeText, style = type.titleSmall.copy(fontFeatureSettings = "pnum"))
            }
            if (state.incomeNote != null) Text(state.incomeNote, style = type.labelSmall, color = colors.onSurfaceVariant)
            val parts = listOf(colors.onSurfaceVariant, colors.secondary, colors.primary)
            SegmentBar(parts.zip(state.allocation))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Legend(parts[0], "저축 ${state.savingsShort}")
                Legend(parts[1], "고정지출 ${state.fixedShort}")
                Legend(parts[2], "쓸 수 있는 돈 ${state.spendableShort}")
            }
        }

        Column {
            SectionHeader("사용 현황") {
                if (state.over == null) Text("쓸 수 있는 돈 ${state.spendableText}", style = type.bodySmall.copy(fontFeatureSettings = "pnum"), color = colors.onSurfaceVariant)
            }
            if (state.over == null) {
                SegmentBar(barSegments, Modifier.padding(top = 6.dp, bottom = 10.dp).semantics { contentDescription = state.barDescription })
            }
            if (state.categories.isEmpty()) {
                Text("아직 기록된 지출이 없어요", Modifier.padding(vertical = 10.dp), style = type.bodyMedium, color = colors.onSurfaceVariant)
            }
            state.categories.forEach { row ->
                Row(
                    Modifier.fillMaxWidth().clickable(onClickLabel = "지출 보기") { onOpenCategory(row.category) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).background(row.category.color(), CircleShape))
                    Text(row.category.label(), Modifier.padding(start = 10.dp).weight(1f), style = type.titleSmall)
                    Text(row.amountText, style = type.titleSmall.copy(fontFeatureSettings = "pnum"))
                }
            }
        }

        if (state.fixedCount > 0) {
            Column {
                SectionHeader("고정지출", Modifier.clickable(onClickLabel = "고정지출 관리", role = Role.Button, onClick = onOpenFixed)) {
                    Text("전체 ${state.fixedCount}건", style = type.labelMedium, color = colors.primary)
                }
                state.fixedRows.forEach { row ->
                    Row(
                        Modifier.fillMaxWidth().clickable(onClickLabel = "금액 수정") { onEditFixed(row.fixedId) }.padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(row.name, Modifier.weight(1f, fill = false), style = type.titleSmall)
                            Text(row.dayText, style = type.bodySmall, color = colors.onSurfaceVariant)
                            Text(
                                if (row.done) "완료" else "예정",
                                style = type.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (row.done) colors.tertiary else colors.onSurfaceVariant,
                            )
                        }
                        Text(row.amountText, Modifier.padding(start = 12.dp), style = type.titleSmall.copy(fontFeatureSettings = "pnum"))
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }
        }

        if (state.recent.isNotEmpty()) {
            Column {
                SectionHeader("최근 내역", Modifier.clickable(onClickLabel = "지출 내역 보기", role = Role.Button, onClick = onOpenAll)) {
                    Text("전체 보기", style = type.labelMedium, color = colors.primary)
                }
                state.recent.forEach { row ->
                    Row(
                        Modifier.fillMaxWidth().clickable(onClickLabel = "자세히 보기") { onOpenTransaction(row.id) }.padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(44.dp).background(colors.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(14.dp).background(row.category.color(), CircleShape))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(row.merchant, style = type.labelLarge)
                            Text(row.caption, style = type.bodySmall, color = colors.onSurfaceVariant)
                        }
                        Text(row.amountText, style = type.labelLarge.copy(fontFeatureSettings = "pnum"))
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }
        }

        // 떠 있는 + 버튼이 마지막 줄을 가리지 않게 비워 둔다. 시트를 위로 당긴 만큼은 이미 비어 있다.
        Spacer(Modifier.height(100.dp - SheetOverlap))
    }
}

/** 구역의 제목 줄. 오른쪽에 [trailing]을 둔다. 글자를 키워 한 줄에 들어가지 않으면 [trailing]이 다음 줄로 내려간다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit) {
    FlowRow(
        modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.secondary)
        trailing()
    }
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        Text(text, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "pnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 눌러서 해결하는 알림. [body]는 없을 수 있다. */
@Composable
private fun Notice(@DrawableRes icon: Int, title: String, body: String?, action: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.primaryContainer).clickable(role = Role.Button, onClick = onClick).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), tint = colors.primary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (body != null) Text(body, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Text(action, style = MaterialTheme.typography.labelMedium, color = colors.primary)
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 1221)
@Composable
private fun HomeScreenPreview() {
    SalaryLedgerTheme {
        HomeScreen(homeMocks[HOME_MOCK_START], homeMocks.map { it.periodLabel }, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}
