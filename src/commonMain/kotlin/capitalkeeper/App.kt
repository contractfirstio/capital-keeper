package capitalkeeper

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import capitalkeeper.gateway.ContractRef
import capitalkeeper.gateway.DailyPrice
import capitalkeeper.theme.BrandRed
import kotlin.math.abs
import kotlin.math.round
import kotlinx.coroutines.launch
import capitalkeeper.theme.DarkBackground
import capitalkeeper.theme.SurfaceDark
import capitalkeeper.theme.TableHeaderBg
import capitalkeeper.theme.TextSecondary

internal val DefaultPanelWidth = 640.dp
internal val DefaultPanelHeight = 560.dp
internal val MinPanelWidth = 480.dp
internal val MinPanelHeight = 240.dp
private val ResizeHandleSize = 24.dp
private val WatchListScrollbar = ScrollbarStyle(
    minimalHeight = 16.dp,
    thickness = 8.dp,
    shape = RoundedCornerShape(4.dp),
    hoverDurationMillis = 300,
    unhoverColor = TextSecondary,
    hoverColor = Color.White,
)

private enum class PanelMode {
    Floating,
    Collapsed,
    Expanded,
}

@Composable
fun App() {
    val gateway = remember { openGateway() }
    val watchList = remember { openWatchList() }
    val rotationStore = remember { openRotationStore() }
    val scope = rememberCoroutineScope()
    var symbols by remember { mutableStateOf(watchList.symbols()) }
    var adding by remember { mutableStateOf(false) }
    var chartSymbol by remember { mutableStateOf<String?>(null) }
    var rotationOpen by remember { mutableStateOf(false) }
    var chartPrices by remember { mutableStateOf<List<DailyPrice>>(emptyList()) }
    var mode by remember { mutableStateOf(PanelMode.Floating) }
    val panelOffset = remember { mutableStateOf(DpOffset(48.dp, 48.dp)) }
    val panelSize = remember { mutableStateOf(DpSize(DefaultPanelWidth, DefaultPanelHeight)) }
    val density = LocalDensity.current

    MaterialTheme {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .testTag("canvas"),
        ) {
            val canvasWidth = maxWidth
            val canvasHeight = maxHeight
            val maxX = (canvasWidth - panelSize.value.width).coerceAtLeast(0.dp)
            val maxY = (canvasHeight - panelSize.value.height).coerceAtLeast(0.dp)
            val placement = when (mode) {
                PanelMode.Expanded -> Modifier.size(canvasWidth, canvasHeight)
                PanelMode.Collapsed ->
                    Modifier
                        .offset(panelOffset.value.x, panelOffset.value.y)
                        .width(panelSize.value.width)
                        .wrapContentHeight()
                PanelMode.Floating ->
                    Modifier
                        .offset(panelOffset.value.x, panelOffset.value.y)
                        .size(panelSize.value.width, panelSize.value.height)
            }
            Surface(
                modifier = placement.testTag("watch-list-panel"),
                color = SurfaceDark,
                shape = RoundedCornerShape(8.dp),
                shadowElevation = 16.dp,
            ) {
                Box(
                    modifier = if (mode == PanelMode.Collapsed) Modifier else Modifier.fillMaxSize(),
                ) {
                Column(
                    modifier = Modifier
                        .then(if (mode == PanelMode.Collapsed) Modifier else Modifier.fillMaxSize())
                        .padding(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Watch list (${symbols.size})",
                            modifier = Modifier
                                .weight(1f)
                                .pointerInput(maxX, maxY, mode) {
                                    if (mode == PanelMode.Expanded) return@pointerInput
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
                        Button(
                            onClick = { adding = true },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandRed),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add symbol")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add symbol")
                        }
                        TextButton(
                            onClick = { rotationOpen = true },
                            modifier = Modifier.semantics { contentDescription = "Open rotation" },
                        ) {
                            Text("ACS", color = TextSecondary, fontSize = 14.sp)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                mode = if (mode == PanelMode.Collapsed) PanelMode.Floating else PanelMode.Collapsed
                            },
                        ) {
                            Icon(
                                imageVector = if (mode == PanelMode.Collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                                contentDescription = if (mode == PanelMode.Collapsed) "Restore" else "Collapse",
                                tint = TextSecondary,
                            )
                        }
                        IconButton(
                            onClick = {
                                mode = if (mode == PanelMode.Expanded) PanelMode.Floating else PanelMode.Expanded
                            },
                        ) {
                            Icon(
                                imageVector = if (mode == PanelMode.Expanded) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull,
                                contentDescription = if (mode == PanelMode.Expanded) "Restore" else "Expand",
                                tint = TextSecondary,
                            )
                        }
                    }
                    if (mode != PanelMode.Collapsed) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .border(1.dp, TableHeaderBg, RoundedCornerShape(8.dp))
                            .background(DarkBackground, RoundedCornerShape(8.dp)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    TableHeaderBg,
                                    RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = "Symbol",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (symbols.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No symbols yet",
                                    color = TextSecondary,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        } else {
                            val scroll = rememberScrollState()
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(scroll)
                                    .padding(end = 12.dp),
                            ) {
                            symbols.forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 8.dp)) {
                                        Text(
                                            text = entry.symbol,
                                            color = TextSecondary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (entry.companyName.isNotBlank()) {
                                            Text(
                                                text = entry.companyName,
                                                color = TextSecondary,
                                                fontSize = 14.sp,
                                            )
                                        }
                                        if (entry.venueLine.isNotBlank()) {
                                            Text(
                                                text = entry.venueLine,
                                                color = TextSecondary,
                                                fontSize = 14.sp,
                                            )
                                        }
                                        if (entry.dailyPriceCount > 0 && entry.lastClose != null) {
                                            Text(
                                                text = "${entry.dailyPriceCount} daily prices",
                                                color = TextSecondary,
                                                fontSize = 14.sp,
                                            )
                                            Text(
                                                text = "Last close ${formatPrice(entry.lastClose)}",
                                                color = TextSecondary,
                                                fontSize = 14.sp,
                                            )
                                        }
                                    }
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                val prices = runCatching {
                                                    gateway.dailyPrices(
                                                        ContractRef(
                                                            symbol = entry.symbol,
                                                            exchange = entry.exchange,
                                                            primaryExchange = entry.primaryExchange,
                                                            currency = entry.currency,
                                                            contractId = entry.contractId,
                                                            securityType = entry.securityType,
                                                        ),
                                                    )
                                                }.getOrElse {
                                                    it.printStackTrace()
                                                    emptyList()
                                                }
                                                if (prices.isEmpty()) return@launch
                                                watchList.replacePrices(entry.symbol, prices)
                                                symbols = watchList.symbols()
                                                if (chartSymbol == entry.symbol) {
                                                    chartPrices = watchList.prices(entry.symbol)
                                                }
                                            }
                                        },
                                        modifier = Modifier.semantics {
                                            contentDescription = "Update prices for ${entry.symbol}"
                                        },
                                    ) {
                                        Text("Update prices", color = TextSecondary, fontSize = 12.sp)
                                    }
                                    IconButton(
                                        onClick = {
                                            if (entry.dailyPriceCount == 0) return@IconButton
                                            val series = watchList.prices(entry.symbol)
                                            if (series.isEmpty()) return@IconButton
                                            chartSymbol = entry.symbol
                                            chartPrices = series
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                            contentDescription = "Chart for ${entry.symbol}",
                                            tint = TextSecondary,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            watchList.remove(entry.symbol)
                                            if (chartSymbol == entry.symbol) {
                                                chartSymbol = null
                                                chartPrices = emptyList()
                                            }
                                            symbols = watchList.symbols()
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Remove ${entry.symbol}",
                                            tint = TextSecondary,
                                        )
                                    }
                                }
                            }
                            }
                            if (scroll.maxValue > 0) {
                                VerticalScrollbar(
                                    adapter = rememberScrollbarAdapter(scroll),
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .fillMaxHeight()
                                        .semantics { contentDescription = "Watch list scroll bar" },
                                    style = WatchListScrollbar,
                                )
                            }
                            }
                        }
                    }
                }
                }
                if (mode == PanelMode.Floating) {
                    PanelResizeHandle(
                        panelSize = panelSize,
                        panelOffset = panelOffset,
                        canvasWidth = canvasWidth,
                        canvasHeight = canvasHeight,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                    )
                }
                }
            }
            val shown = chartSymbol
            if (shown != null && chartPrices.isNotEmpty()) {
                PriceChartPanel(
                    symbol = shown,
                    prices = chartPrices,
                    canvasWidth = canvasWidth,
                    canvasHeight = canvasHeight,
                    onClose = {
                        chartSymbol = null
                        chartPrices = emptyList()
                    },
                )
            }
            if (rotationOpen) {
                RotationPanel(
                    gateway = gateway,
                    watchList = watchList,
                    store = rotationStore,
                    canvasWidth = canvasWidth,
                    canvasHeight = canvasHeight,
                    onClose = { rotationOpen = false },
                )
            }
            if (adding) {
                AddSymbolDialog(
                    gateway = gateway,
                    onDismiss = { adding = false },
                    onAdd = { entry ->
                        watchList.add(entry)
                        symbols = watchList.symbols()
                        adding = false
                    },
                )
            }
        }
    }
}

internal fun formatPrice(value: Double): String {
    val cents = round(value * 100).toLong()
    val whole = abs(cents) / 100
    val fraction = (abs(cents) % 100).toString().padStart(2, '0')
    val sign = if (cents < 0) "-" else ""
    return "$sign$whole.$fraction"
}

@Composable
internal fun PanelResizeHandle(
    panelSize: MutableState<DpSize>,
    panelOffset: MutableState<DpOffset>,
    canvasWidth: Dp,
    canvasHeight: Dp,
    description: String = "Resize",
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(ResizeHandleSize)
            .semantics { contentDescription = description }
            .pointerInput(canvasWidth, canvasHeight) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val current = panelSize.value
                    val roomWidth = (canvasWidth - panelOffset.value.x).coerceAtLeast(current.width)
                    val roomHeight = (canvasHeight - panelOffset.value.y).coerceAtLeast(current.height)
                    panelSize.value = DpSize(
                        (current.width + dragAmount.x.toDp()).coerceIn(MinPanelWidth.coerceAtMost(roomWidth), roomWidth),
                        (current.height + dragAmount.y.toDp()).coerceIn(MinPanelHeight.coerceAtMost(roomHeight), roomHeight),
                    )
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 2.dp.toPx()
            val inset = 1.dp.toPx()
            drawLine(
                color = TextSecondary,
                start = Offset(size.width * 0.42f, size.height - inset),
                end = Offset(size.width - inset, size.height * 0.42f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = TextSecondary,
                start = Offset(size.width * 0.68f, size.height - inset),
                end = Offset(size.width - inset, size.height * 0.68f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}
