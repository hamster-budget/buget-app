package app.salaryledger.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.salaryledger.R

enum class NavTab(val label: String, @DrawableRes val icon: Int) {
    HOME("홈", R.drawable.ic_nav_home),
    LIST("내역", R.drawable.ic_nav_list),
    STATS("통계", R.drawable.ic_nav_chart),
    SETTINGS("설정", R.drawable.ic_nav_settings),
}

/** 화면 아래의 탭 줄(Figma의 B/Bottom Nav). 시스템 줄 자리까지 바탕을 칠한다. */
@Composable
fun BottomNav(selected: NavTab, onSelect: (NavTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(colors.background)) {
        HorizontalDivider(color = colors.outlineVariant)
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .wrapContentWidth()
                .widthIn(max = 600.dp)
                .selectableGroup(),
        ) {
            NavTab.entries.forEach { tab ->
                val color = if (tab == selected) colors.primary else colors.onSurfaceVariant
                Column(
                    Modifier.weight(1f).heightIn(min = 62.dp).selectable(tab == selected, role = Role.Tab) { onSelect(tab) },
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(painterResource(tab.icon), contentDescription = null, tint = color)
                    Text(tab.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = color)
                }
            }
        }
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}
