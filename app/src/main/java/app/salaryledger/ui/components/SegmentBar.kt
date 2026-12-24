package app.salaryledger.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** 높이 8의 둥근 바(Figma 버전 B의 Bar). [segments]는 색과 비율이다. 합이 1보다 작으면 나머지는 빈 칸으로 남는다. */
@Composable
fun SegmentBar(segments: List<Pair<Color, Float>>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        val shown = segments.filter { it.second > 0f }
        shown.forEach { (color, fraction) -> Box(Modifier.weight(fraction).fillMaxHeight().background(color)) }
        val rest = 1f - shown.sumOf { it.second.toDouble() }.toFloat()
        if (rest > 0.0005f) Spacer(Modifier.weight(rest))
    }
}
