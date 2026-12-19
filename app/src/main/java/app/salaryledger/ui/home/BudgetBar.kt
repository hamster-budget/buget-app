package app.salaryledger.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.salaryledger.mock.BarLayout
import app.salaryledger.ui.theme.color

@Composable
fun BudgetBar(layout: BarLayout, description: String, modifier: Modifier = Modifier) {
    val remainingColor = MaterialTheme.colorScheme.surfaceVariant
    SegmentBar(
        segments = layout.segments.map { (it.category?.color() ?: remainingColor) to it.fraction.toFloat() },
        marker = layout.budgetMarker?.toFloat(),
        modifier = modifier.semantics { contentDescription = description },
    )
}

/** [segments]는 색과 비율이다. [marker]가 있으면 그 위치에 빨간 세로선을 긋는다. */
@Composable
fun SegmentBar(segments: List<Pair<Color, Float>>, modifier: Modifier = Modifier, marker: Float? = null) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val markerColor = MaterialTheme.colorScheme.error
    val haloColor = MaterialTheme.colorScheme.background
    val visible = segments.filter { it.second > 0f }
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        val track = Path().apply {
            addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(size.height / 2)))
        }
        clipPath(track) {
            if (visible.isEmpty()) drawRect(trackColor)
            val gap = 2.dp.toPx()
            val available = size.width - gap * (visible.size - 1)
            var x = 0f
            visible.forEach { (color, fraction) ->
                val width = available * fraction
                drawRect(color, Offset(x, 0f), Size(width, size.height))
                x += width + gap
            }
        }
        if (marker != null) {
            val width = 2.dp.toPx()
            val overhang = 5.dp.toPx()
            val left = (size.width * marker - width / 2).coerceIn(0f, size.width - width)
            // 선 양옆을 바탕색으로 띄워 색 조각에 묻히지 않게 한다.
            drawRect(haloColor, Offset(left - width, 0f), Size(width * 3, size.height))
            drawRect(markerColor, Offset(left, -overhang), Size(width, size.height + overhang * 2))
        }
    }
}
