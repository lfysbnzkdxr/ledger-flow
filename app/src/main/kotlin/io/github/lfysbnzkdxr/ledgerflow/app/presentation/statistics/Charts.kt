package io.github.lfysbnzkdxr.ledgerflow.app.presentation.statistics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TrendPoint
import io.github.lfysbnzkdxr.ledgerflow.app.theme.SkinColorTokens
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlin.math.max

/** 自绘收支趋势折线图：两个系列（支出/收入），含网格线、数据点与 X 轴标签。 */
@Composable
internal fun TrendLineChart(
    points: List<TrendPoint>,
    colors: SkinColorTokens,
    expenseTint: Color,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = colors.secondaryText, fontSize = 11.sp)
    val gridColor = colors.outline
    val incomeColor = colors.primary

    Canvas(modifier.fillMaxWidth().height(200.dp)) {
        val left = size.width * 0.08f
        val right = size.width * 0.96f
        val top = size.height * 0.08f
        val bottom = size.height * 0.78f
        val plotWidth = (right - left).coerceAtLeast(1f)
        val plotHeight = (bottom - top).coerceAtLeast(1f)

        for (i in 0..3) {
            val y = top + plotHeight * i / 3f
            drawLine(
                color = gridColor.copy(alpha = 0.45f),
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = 1f,
                pathEffect = if (i == 3) null else PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
            )
        }

        if (points.isEmpty()) return@Canvas

        val maxValue = max(1L, points.maxOf { maxOf(it.expense.minor, it.income.minor) })
        val xFor = { index: Int ->
            if (points.size == 1) (left + right) / 2f else left + plotWidth * index / (points.size - 1)
        }
        val yFor = { amount: Money -> bottom - plotHeight * (amount.minor.toFloat() / maxValue) }

        fun drawSeries(getAmount: (TrendPoint) -> Money, color: Color) {
            val path = Path()
            points.forEachIndexed { index, point ->
                val x = xFor(index)
                val y = yFor(getAmount(point))
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = color, style = Stroke(width = 4f))
            points.forEachIndexed { index, point ->
                drawCircle(color = color, radius = 5f, center = Offset(xFor(index), yFor(getAmount(point))))
            }
        }

        drawSeries({ it.expense }, expenseTint)
        drawSeries({ it.income }, incomeColor)

        val step = max(1, (points.size + 5) / 6)
        points.forEachIndexed { index, point ->
            if (index % step == 0 || index == points.lastIndex) {
                val text = when {
                    point.bucket.length >= 10 -> point.bucket.takeLast(5)
                    point.bucket.length >= 7 -> point.bucket.takeLast(4)
                    else -> point.bucket
                }
                val layout = textMeasurer.measure(text, labelStyle)
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(xFor(index) - layout.size.width / 2f, bottom + 10f),
                )
            }
        }
    }
}

/** 自绘分类构成环形图：按占比绘制扇区，中心留给调用方叠放总额文本。 */
@Composable
internal fun CategoryDonutChart(
    slices: List<DonutSlice>,
    total: Money,
    colors: SkinColorTokens,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.fillMaxWidth().height(180.dp)) {
        drawDonut(slices, total, colors.track)
    }
}

private fun DrawScope.drawDonut(slices: List<DonutSlice>, total: Money, trackColor: Color) {
    val diameter = minOf(size.width, size.height) * 0.86f
    val radius = diameter / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    val strokeWidth = radius * 0.34f
    val style = Stroke(width = strokeWidth)

    drawCircle(color = trackColor, radius = radius - strokeWidth / 2f, center = center, style = style)

    if (slices.isEmpty() || total.minor <= 0) return
    var startAngle = -90f
    slices.forEach { slice ->
        val sweep = 360f * slice.amount.minor.toFloat() / total.minor.toFloat()
        if (sweep > 0f) {
            drawArc(
                color = slice.color,
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(center.x - radius + strokeWidth / 2f, center.y - radius + strokeWidth / 2f),
                size = androidx.compose.ui.geometry.Size(diameter - strokeWidth, diameter - strokeWidth),
                style = style,
            )
            startAngle += sweep
        }
    }
}

internal data class DonutSlice(val label: String, val amount: Money, val color: Color)

private val DonutPalette: List<Color> = listOf(
    Color(0xFF3482FF), Color(0xFFFFA940), Color(0xFF34C759), Color(0xFFFF5F57),
    Color(0xFF5AC8FA), Color(0xFFAF52DE), Color(0xFFFF2D55), Color(0xFF8E8E93),
)

internal fun donutColor(index: Int): Color = DonutPalette[index % DonutPalette.size]
