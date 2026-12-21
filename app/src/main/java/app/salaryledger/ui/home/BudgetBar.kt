package app.salaryledger.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.salaryledger.mock.BarLayout
import app.salaryledger.ui.theme.color

/** 바 위에 두는 여백. 넘겼을 때 "한도" 글자가 이 안에 들어가서, 상태가 달라도 바의 위치가 같다. */
val BudgetBarLabelRoom = 30.dp

/** 쓴 돈은 카테고리 색으로 채우고, 남은 돈은 옅은 빈 칸으로 둔다. 넘겼으면 "한도" 선을 긋고 그 오른쪽에 빗금을 친다. */
@Composable
fun BudgetBar(
    layout: BarLayout,
    description: String,
    modifier: Modifier = Modifier,
    markerColor: Color = MaterialTheme.colorScheme.error,
) {
    val labelStyle = MaterialTheme.typography.labelMedium
    Column(modifier.semantics { contentDescription = description }) {
        // "한도" 글자는 바 위 여백([BudgetBarLabelRoom])에 들어간다. 글자를 키워 그 여백을 넘으면 넘는 만큼만 더 띄운다.
        val extra = with(LocalDensity.current) { labelStyle.lineHeight.toDp() } + 12.dp - BudgetBarLabelRoom
        if (layout.budgetMarker != null && extra > 0.dp) Spacer(Modifier.height(extra))
        SegmentBar(
            segments = layout.segments.map { it.category?.color() to it.fraction.toFloat() },
            height = 32.dp,
            emptyColor = LocalContentColor.current.copy(alpha = 0.42f),
            marker = layout.budgetMarker?.toFloat(),
            markerColor = markerColor,
            markerLabel = "한도",
        )
    }
}

/**
 * [segments]는 색과 비율이다. 색이 null인 조각은 [emptyColor]로 옅게 칠하고 테두리를 두른다.
 * [marker]가 있으면 그 위치에 세로선을 긋고, 선 오른쪽(넘긴 부분)은 조각 대신 같은 색 빗금으로 채운다. [markerLabel]은 선 위에 쓴다.
 */
@Composable
fun SegmentBar(
    segments: List<Pair<Color?, Float>>,
    height: Dp,
    modifier: Modifier = Modifier,
    emptyColor: Color = MaterialTheme.colorScheme.outline,
    marker: Float? = null,
    markerColor: Color = MaterialTheme.colorScheme.error,
    markerLabel: String? = null,
) {
    val label = if (marker != null && markerLabel != null) {
        rememberTextMeasurer().measure(markerLabel, MaterialTheme.typography.labelMedium.copy(color = markerColor))
    } else {
        null
    }
    val visible = segments.filter { it.second > 0f }.ifEmpty { listOf(null to 1f) }
    Canvas(modifier.fillMaxWidth().height(height)) {
        val outer = CornerRadius(minOf(size.height / 2, 6.dp.toPx()))
        val inner = CornerRadius(minOf(size.height / 2, 2.dp.toPx()))
        val gap = 2.dp.toPx()
        val available = size.width - gap * (visible.size - 1)
        // 아주 작은 조각도 보이게 최소 폭을 주고, 그만큼을 큰 조각에서 폭에 비례해 뺀다.
        val minWidth = minOf(6.dp.toPx(), available / visible.size)
        val raw = visible.map { maxOf(it.second * available, minWidth) }
        val spare = raw.sumOf { (it - minWidth).toDouble() }.toFloat()
        val excess = raw.sum() - available
        val widths = raw.map { if (spare > 0f) it - excess * (it - minWidth) / spare else it }

        // 넘긴 부분은 너무 좁아도 보이도록 최소 12dp를 남긴다.
        val markerWidth = 3.dp.toPx()
        val markerLeft = marker?.let {
            (size.width * it - markerWidth / 2).coerceIn(0f, size.width - markerWidth - gap - 12.dp.toPx())
        }
        // 선이 있으면 조각은 선 왼쪽까지만 그린다. 선에 걸려 아주 좁게 남는 조각은 앞 조각에 합친다.
        val end = markerLeft?.minus(gap) ?: size.width
        val spans = mutableListOf<Triple<Color?, Float, Float>>()
        var x = 0f
        visible.forEachIndexed { i, (color, _) ->
            val right = minOf(x + widths[i], end)
            if (right - x >= minWidth) spans += Triple(color, x, right)
            else if (right > x && spans.isNotEmpty()) spans[spans.lastIndex] = spans.last().copy(third = right)
            x += widths[i] + gap
        }
        fun block(left: Float, right: Float, leftCorner: CornerRadius, rightCorner: CornerRadius, inset: Float = 0f) = Path().apply {
            addRoundRect(
                RoundRect(
                    Rect(left + inset, inset, right - inset, size.height - inset),
                    topLeft = leftCorner, topRight = rightCorner, bottomRight = rightCorner, bottomLeft = leftCorner,
                ),
            )
        }
        spans.forEachIndexed { i, (color, left, right) ->
            val leftCorner = if (i == 0) outer else inner
            val rightCorner = if (i == spans.lastIndex && markerLeft == null) outer else inner
            if (color == null) {
                val stroke = 1.dp.toPx()
                val path = block(left, right, leftCorner, rightCorner, stroke / 2)
                drawPath(path, emptyColor.copy(alpha = emptyColor.alpha * 0.2f))
                drawPath(path, emptyColor, style = Stroke(stroke))
            } else {
                drawPath(block(left, right, leftCorner, rightCorner), color)
            }
        }
        if (markerLeft != null) {
            // 넘긴 부분은 카테고리 색 없이 선과 같은 색의 빗금 한 덩어리로 그린다.
            val over = block(markerLeft + markerWidth + gap, size.width, inner, outer)
            clipPath(over) {
                drawRect(markerColor.copy(alpha = 0.16f))
                var line = markerLeft - size.height
                while (line < size.width) {
                    drawLine(markerColor, Offset(line, size.height), Offset(line + size.height, 0f), strokeWidth = 2.dp.toPx())
                    line += 8.dp.toPx()
                }
            }
            val overhang = 6.dp.toPx()
            drawRoundRect(
                markerColor,
                Offset(markerLeft, -overhang),
                Size(markerWidth, size.height + overhang * 2),
                CornerRadius(markerWidth / 2),
            )
            if (label != null) {
                val labelLeft = (markerLeft + markerWidth / 2 - label.size.width / 2).coerceIn(0f, size.width - label.size.width)
                drawText(label, topLeft = Offset(labelLeft, -overhang - 2.dp.toPx() - label.size.height))
            }
        }
    }
}
