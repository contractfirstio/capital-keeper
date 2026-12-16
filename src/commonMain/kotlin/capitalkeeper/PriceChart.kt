package capitalkeeper

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import capitalkeeper.gateway.DailyPrice
import capitalkeeper.theme.CandleGreen
import capitalkeeper.theme.CandleRed
import capitalkeeper.theme.DarkBackground
import capitalkeeper.theme.TableHeaderBg
import capitalkeeper.theme.TextSecondary
import capitalkeeper.theme.TradeBlueBorder
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

private val DateRowHeight = 16.dp
private val PlotBottomGap = 14.dp

private enum class ChartMode {
    Floating,
    Collapsed,
    Expanded,
}

@Composable
fun PriceChartPanel(
    symbol: String,
    prices: List<DailyPrice>,
    canvasWidth: Dp,
    canvasHeight: Dp,
    onClose: () -> Unit,
) {
    if (prices.isEmpty()) return
    val density = LocalDensity.current
    var mode by remember { mutableStateOf(ChartMode.Floating) }
    var showAverage by remember { mutableStateOf(false) }
    val panelOffset = remember {
        mutableStateOf(
            DpOffset(
                (canvasWidth - DefaultPanelWidth - 48.dp).coerceAtLeast(0.dp),
                48.dp.coerceAtMost((canvasHeight - DefaultPanelHeight).coerceAtLeast(0.dp)),
            ),
        )
    }
    val panelSize = remember { mutableStateOf(DpSize(DefaultPanelWidth, DefaultPanelHeight)) }
    val maxX = (canvasWidth - panelSize.value.width).coerceAtLeast(0.dp)
    val maxY = (canvasHeight - panelSize.value.height).coerceAtLeast(0.dp)
    val placement = when (mode) {
        ChartMode.Expanded -> Modifier.size(canvasWidth, canvasHeight)
        ChartMode.Collapsed ->
            Modifier
                .offset(panelOffset.value.x, panelOffset.value.y)
                .width(panelSize.value.width)
                .wrapContentHeight()
        ChartMode.Floating ->
            Modifier
                .offset(panelOffset.value.x, panelOffset.value.y)
                .size(panelSize.value.width, panelSize.value.height)
    }
    val title = "Daily · $symbol · ${formatPrice(prices.last().close)}"
    Surface(
        modifier = placement.testTag("price-chart-panel"),
        color = TableHeaderBg,
        shape = RoundedCornerShape(8.dp),
        shadowElevation = 16.dp,
    ) {
        Box(modifier = if (mode == ChartMode.Collapsed) Modifier else Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .then(if (mode == ChartMode.Collapsed) Modifier else Modifier.fillMaxSize())
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        modifier = Modifier
                            .weight(1f)
                            .pointerInput(maxX, maxY, mode) {
                                if (mode == ChartMode.Expanded) return@pointerInput
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val current = panelOffset.value
                                    val nextX = current.x + with(density) { dragAmount.x.toDp() }
                                    val nextY = current.y + with(density) { dragAmount.y.toDp() }
                                    panelOffset.value = DpOffset(
                                        nextX.coerceIn(0.dp, maxX),
                                        nextY.coerceIn(0.dp, maxY),
                                    )
                                }
                            },
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(onClick = { showAverage = !showAverage }) {
                        Text(
                            text = "150 day",
                            color = if (showAverage) TradeBlueBorder else TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close chart",
                            tint = TextSecondary,
                        )
                    }
                    IconButton(
                        onClick = {
                            mode = if (mode == ChartMode.Collapsed) ChartMode.Floating else ChartMode.Collapsed
                        },
                    ) {
                        Icon(
                            imageVector = if (mode == ChartMode.Collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                            contentDescription = if (mode == ChartMode.Collapsed) "Restore chart" else "Collapse chart",
                            tint = TextSecondary,
                        )
                    }
                    IconButton(
                        onClick = {
                            mode = if (mode == ChartMode.Expanded) ChartMode.Floating else ChartMode.Expanded
                        },
                    ) {
                        Icon(
                            imageVector = if (mode == ChartMode.Expanded) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull,
                            contentDescription = if (mode == ChartMode.Expanded) "Restore chart" else "Expand chart",
                            tint = TextSecondary,
                        )
                    }
                }
                if (mode != ChartMode.Collapsed) {
                    DailyCandles(
                        prices = prices,
                        showAverage = showAverage,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
            if (mode == ChartMode.Floating) {
                PanelResizeHandle(
                    panelSize = panelSize,
                    panelOffset = panelOffset,
                    canvasWidth = canvasWidth,
                    canvasHeight = canvasHeight,
                    description = "Resize chart",
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                )
            }
        }
    }
}

@Composable
private fun DailyCandles(
    prices: List<DailyPrice>,
    showAverage: Boolean,
    modifier: Modifier = Modifier,
) {
    val low = prices.minOf { it.low }
    val high = prices.maxOf { it.high }
    val pad = max((high - low) * 0.06, high * 0.0005)
    val scaleLow = low - pad
    val scaleHigh = high + pad
    val candleDescriptions = prices.map { price ->
        val direction = if (price.close >= price.open) "up" else "down"
        "${price.date} closed $direction"
    }
    BoxWithConstraints(modifier) {
        val plotWidth = (maxWidth - PlotLeft - PlotRight).coerceAtLeast(1.dp)
        val plotHeight = (maxHeight - PlotTop - PlotBottomGap - DateRowHeight).coerceAtLeast(1.dp)
        val dateMarks = axisMarks(prices, plotWidth)
        val priceMarks = priceMarks(scaleLow, scaleHigh, plotHeight)
        val average = if (showAverage) movingAverage(prices.map { it.close }, MovingAverageWindow) else emptyList()
        val latestAverage = average.filterNotNull().lastOrNull()
        val labelCeiling = maxHeight - DateRowHeight - 12.dp
        Box(Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { this[SemanticsProperties.ContentDescription] = candleDescriptions },
            ) {
                val plotLeft = PlotLeft.toPx()
                val plotRight = size.width - PlotRight.toPx()
                val plotTop = PlotTop.toPx()
                val plotBottom = size.height - (PlotBottomGap + DateRowHeight).toPx()
                val plotWidthPx = (plotRight - plotLeft).coerceAtLeast(1f)
                val plotHeightPx = (plotBottom - plotTop).coerceAtLeast(1f)
                drawRect(
                    color = DarkBackground.copy(alpha = 0.35f),
                    topLeft = Offset(plotLeft, plotTop),
                    size = Size(plotWidthPx, plotHeightPx),
                )
                val grid = TextSecondary.copy(alpha = 0.22f)
                val span = (scaleHigh - scaleLow).coerceAtLeast(0.0001)
                fun yFor(price: Double): Float {
                    val fraction = ((scaleHigh - price) / span).toFloat().coerceIn(0f, 1f)
                    return plotTop + fraction * plotHeightPx
                }
                priceMarks.forEach { price ->
                    val y = yFor(price)
                    drawLine(
                        color = grid,
                        start = Offset(plotLeft, y),
                        end = Offset(plotRight, y),
                        strokeWidth = 1f,
                    )
                }
                val slot = plotWidthPx / prices.size.coerceAtLeast(1)
                dateMarks.forEach { mark ->
                    val x = plotLeft + slot * mark.index + slot / 2f
                    drawLine(
                        color = grid,
                        start = Offset(x, plotTop),
                        end = Offset(x, plotBottom),
                        strokeWidth = 1f,
                    )
                }
                val bodyWidth = slot * 0.55f
                val minBody = 2.dp.toPx()
                prices.forEachIndexed { index, bar ->
                    val centerX = plotLeft + slot * index + slot / 2f
                    val rising = bar.close >= bar.open
                    val color = if (rising) CandleGreen else CandleRed
                    drawLine(
                        color = color,
                        start = Offset(centerX, yFor(bar.high)),
                        end = Offset(centerX, yFor(bar.low)),
                        strokeWidth = 1.2f,
                        cap = StrokeCap.Round,
                    )
                    val top = minOf(yFor(bar.open), yFor(bar.close))
                    val bottom = maxOf(yFor(bar.open), yFor(bar.close))
                    drawRect(
                        color = color,
                        topLeft = Offset(centerX - bodyWidth / 2f, top),
                        size = Size(bodyWidth, (bottom - top).coerceAtLeast(minBody)),
                    )
                }
                val averagePoints = average.mapIndexedNotNull { index, value ->
                    value?.let { index to yFor(it) }
                }
                for (point in 0 until averagePoints.lastIndex) {
                    val (startIndex, startY) = averagePoints[point]
                    val (endIndex, endY) = averagePoints[point + 1]
                    drawLine(
                        color = TradeBlueBorder,
                        start = Offset(plotLeft + slot * startIndex + slot / 2f, startY),
                        end = Offset(plotLeft + slot * endIndex + slot / 2f, endY),
                        strokeWidth = 1.5f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            latestAverage?.let { value ->
                Text(
                    text = "150 day ${formatPrice(value)}",
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = PlotTop, end = PlotRight),
                    color = TradeBlueBorder,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
            priceMarks.forEach { price ->
                val span = (scaleHigh - scaleLow).coerceAtLeast(0.0001)
                val fraction = ((scaleHigh - price) / span).toFloat().coerceIn(0f, 1f)
                val y = (PlotTop + plotHeight * fraction - 6.dp).coerceIn(0.dp, labelCeiling)
                Text(
                    text = formatPrice(price),
                    modifier = Modifier.offset(x = 2.dp, y = y),
                    color = TextSecondary,
                    fontSize = 9.sp,
                    maxLines = 1,
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(DateRowHeight)
                    .padding(start = PlotLeft, end = PlotRight),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                dateMarks.forEach { mark ->
                    Text(
                        text = mark.date,
                        color = TextSecondary,
                        fontSize = 9.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private const val MovingAverageWindow = 150

private val PlotLeft = 44.dp
private val PlotRight = 4.dp
private val PlotTop = 6.dp

internal data class AxisMark(val index: Int, val date: String)

internal fun axisMarks(prices: List<DailyPrice>, plotWidth: Dp): List<AxisMark> {
    if (prices.isEmpty()) return emptyList()
    val count = when {
        prices.size == 1 -> 1
        plotWidth < 400.dp -> 4
        plotWidth < 800.dp -> 7
        plotWidth < 1400.dp -> 13
        else -> 19
    }.coerceIn(1, prices.size)
    if (count == 1) return listOf(AxisMark(0, prices.first().date))
    return List(count) { step ->
        val index = (step * prices.lastIndex) / (count - 1)
        AxisMark(index, prices[index].date)
    }.distinctBy { it.index }
}

internal fun movingAverage(closes: List<Double>, window: Int): List<Double?> {
    if (window <= 0) return emptyList()
    return closes.indices.map { index ->
        if (index < window - 1) null
        else closes.subList(index - window + 1, index + 1).average()
    }
}

internal fun priceMarks(low: Double, high: Double, plotHeight: Dp): List<Double> {
    val step = when {
        plotHeight < 300.dp -> 100.0
        plotHeight < 650.dp -> 50.0
        plotHeight < 1100.dp -> 20.0
        else -> 10.0
    }
    val span = (high - low).coerceAtLeast(0.0001)
    val marks = mutableListOf(low)
    var price = ceil(low / step) * step
    while (price < high) {
        val gap = plotHeight * (abs(price - low) / span).toFloat()
        val fromHigh = plotHeight * (abs(high - price) / span).toFloat()
        if (gap >= 18.dp && fromHigh >= 18.dp) marks.add(price)
        price += step
    }
    marks.add(high)
    return marks.distinctBy { formatPrice(it) }
}
