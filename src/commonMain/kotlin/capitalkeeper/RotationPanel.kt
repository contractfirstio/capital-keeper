package capitalkeeper

import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import capitalkeeper.gateway.Gateway
import capitalkeeper.theme.BrandRed
import capitalkeeper.theme.DarkBackground
import capitalkeeper.theme.GainGreen
import capitalkeeper.theme.LossRed
import capitalkeeper.theme.SurfaceDark
import capitalkeeper.theme.TableHeaderBg
import capitalkeeper.theme.TextSecondary
import kotlinx.coroutines.launch

private enum class RotationMode {
    Floating,
    Collapsed,
    Expanded,
}

@Composable
fun RotationPanel(
    gateway: Gateway,
    watchList: WatchList,
    store: RotationStore,
    canvasWidth: Dp,
    canvasHeight: Dp,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val saved = remember { store.config() }
    var trendField by remember { mutableStateOf(saved.trendSessions.toString()) }
    var slopeField by remember { mutableStateOf(saved.slopeSessions.toString()) }
    var shortField by remember { mutableStateOf(saved.shortSessions.toString()) }
    var mediumField by remember { mutableStateOf(saved.mediumSessions.toString()) }
    var momentumField by remember { mutableStateOf(saved.momentumSessions.toString()) }
    var stopField by remember { mutableStateOf(saved.stopPercent.toString()) }
    var targetField by remember { mutableStateOf(saved.targetPercent.toString()) }
    var slopeMinimumField by remember { mutableStateOf(saved.slopeMinimumBps.toString()) }
    var bufferField by remember { mutableStateOf(saved.trendBufferPercent.toString()) }
    var closesField by remember { mutableStateOf(saved.consecutiveCloses.toString()) }
    var cooldownField by remember { mutableStateOf(saved.cooldownSessions.toString()) }
    var hurdleField by remember { mutableStateOf(saved.cashHurdlePercent.toString()) }
    var vixField by remember { mutableStateOf(saved.vixElevated.toString()) }
    var volFloorField by remember { mutableStateOf(saved.volFloorBps.toString()) }
    var sessionField by remember { mutableStateOf(saved.session) }
    var automated by remember { mutableStateOf(saved.automated) }
    var evaluating by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<RotationResult?>(null) }
    var mode by remember { mutableStateOf(RotationMode.Floating) }
    val density = LocalDensity.current
    val initialWidth = 1120.dp.coerceAtMost((canvasWidth - 96.dp).coerceAtLeast(MinPanelWidth))
    val initialHeight = DefaultPanelHeight.coerceAtMost((canvasHeight - 96.dp).coerceAtLeast(MinPanelHeight))
    val panelOffset = remember {
        mutableStateOf(
            DpOffset(
                (canvasWidth - initialWidth - 48.dp).coerceAtLeast(0.dp),
                48.dp.coerceAtMost((canvasHeight - initialHeight).coerceAtLeast(0.dp)),
            ),
        )
    }
    val panelSize = remember { mutableStateOf(DpSize(initialWidth, initialHeight)) }
    val maxX = (canvasWidth - panelSize.value.width).coerceAtLeast(0.dp)
    val maxY = (canvasHeight - panelSize.value.height).coerceAtLeast(0.dp)
    val placement = when (mode) {
        RotationMode.Expanded -> Modifier.size(canvasWidth, canvasHeight)
        RotationMode.Collapsed ->
            Modifier
                .offset(panelOffset.value.x, panelOffset.value.y)
                .width(panelSize.value.width)
                .wrapContentHeight()
        RotationMode.Floating ->
            Modifier
                .offset(panelOffset.value.x, panelOffset.value.y)
                .size(panelSize.value.width, panelSize.value.height)
    }

    Surface(
        modifier = placement.testTag("rotation-panel"),
        color = SurfaceDark,
        shape = RoundedCornerShape(8.dp),
        shadowElevation = 16.dp,
    ) {
        Box(modifier = if (mode == RotationMode.Collapsed) Modifier else Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .then(if (mode == RotationMode.Collapsed) Modifier else Modifier.fillMaxSize())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .pointerInput(maxX, maxY, mode) {
                            if (mode == RotationMode.Expanded) return@pointerInput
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
                        }
                        .semantics { contentDescription = "ACS title" },
                ) {
                    Text(
                        text = "ACS",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                    )
                    Text(
                        text = "Adaptive capital rotation",
                        color = TextSecondary,
                        fontSize = 12.sp,
                    )
                }
                IconButton(
                    onClick = {
                        mode = if (mode == RotationMode.Collapsed) RotationMode.Floating else RotationMode.Collapsed
                    },
                ) {
                    Icon(
                        imageVector = if (mode == RotationMode.Collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                        contentDescription = if (mode == RotationMode.Collapsed) "Restore rotation" else "Collapse rotation",
                        tint = TextSecondary,
                    )
                }
                IconButton(
                    onClick = {
                        mode = if (mode == RotationMode.Expanded) RotationMode.Floating else RotationMode.Expanded
                    },
                ) {
                    Icon(
                        imageVector = if (mode == RotationMode.Expanded) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull,
                        contentDescription = if (mode == RotationMode.Expanded) "Restore rotation" else "Expand rotation",
                        tint = TextSecondary,
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "Close rotation", tint = TextSecondary)
                }
            }
            if (mode != RotationMode.Collapsed) {
            val scroll = rememberScrollState()
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DarkBackground, RoundedCornerShape(8.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FieldGroup("Trend") {
                        LabeledNumber("Trend", "Trend sessions", trendField) { trendField = it }
                        LabeledNumber("Slope", "Slope sessions", slopeField) { slopeField = it }
                        LabeledNumber("Short", "Short sessions", shortField) { shortField = it }
                        LabeledNumber("Medium", "Medium sessions", mediumField) { mediumField = it }
                        LabeledNumber("Momentum", "Momentum sessions", momentumField) { momentumField = it }
                    }
                    FieldGroup("Risk") {
                        LabeledNumber("Stop %", "Stop percent", stopField) { stopField = it }
                        LabeledNumber("Target %", "Target percent", targetField) { targetField = it }
                        LabeledNumber("Slope bps", "Slope minimum", slopeMinimumField) { slopeMinimumField = it }
                        LabeledNumber("Buffer %", "Trend buffer", bufferField) { bufferField = it }
                        LabeledNumber("Closes", "Consecutive closes", closesField) { closesField = it }
                    }
                    FieldGroup("Regime") {
                        LabeledNumber("Cooldown", "Cooldown sessions", cooldownField) { cooldownField = it }
                        LabeledNumber("Hurdle %", "Cash hurdle", hurdleField) { hurdleField = it }
                        LabeledNumber("VIX high", "VIX elevated", vixField) { vixField = it }
                        LabeledNumber("Vol bps", "Volatility floor", volFloorField) { volFloorField = it }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Session", color = TextSecondary, fontSize = 11.sp)
                            SessionField(sessionField) { sessionField = it }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { automated = !automated },
                        modifier = Modifier
                            .border(1.dp, TableHeaderBg, RoundedCornerShape(6.dp))
                            .semantics {
                                contentDescription = if (automated) "Use advisory mode" else "Use automated mode"
                            },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            if (automated) "Switch to advisory" else "Switch to automated",
                            color = Color.White,
                            fontSize = 13.sp,
                        )
                    }
                    Button(
                        onClick = {
                            if (evaluating) return@Button
                            evaluating = true
                            failure = null
                            result = null
                            val config = draftConfig(
                                trendField,
                                slopeField,
                                shortField,
                                mediumField,
                                momentumField,
                                stopField,
                                targetField,
                                slopeMinimumField,
                                bufferField,
                                closesField,
                                cooldownField,
                                hurdleField,
                                vixField,
                                volFloorField,
                                sessionField,
                                automated,
                            )
                            scope.launch {
                                val outcome = runCatching {
                                    val history = watchList.symbols().mapNotNull { entry ->
                                        if (RotationUniverse.none { it.symbol == entry.symbol }) return@mapNotNull null
                                        val prices = watchList.prices(entry.symbol)
                                        if (prices.isEmpty()) null else entry.symbol to prices
                                    }.toMap()
                                    val account = gateway.positions()
                                    val evaluation = evaluateRotation(history, store.book(), account, config, store.exits())
                                    if (evaluation.orders.isNotEmpty()) gateway.placeOrders(evaluation.orders)
                                    store.saveBook(evaluation.book)
                                    store.saveExits(evaluation.exits)
                                    store.saveConfig(config.copy(session = evaluation.session))
                                    evaluation
                                }
                                outcome.onSuccess { evaluation ->
                                    if (evaluation.session.isNotBlank()) sessionField = evaluation.session
                                    result = evaluation
                                }
                                outcome.onFailure { thrown ->
                                    failure = thrown.message ?: "The session could not be evaluated."
                                }
                                evaluating = false
                            }
                        },
                        modifier = Modifier
                            .height(36.dp)
                            .semantics { contentDescription = "Evaluate session" },
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandRed),
                    ) {
                        Text("Check today", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (evaluating) {
                Text("Checking today…", color = TextSecondary, fontSize = 13.sp)
            }
            failure?.let { message ->
                Text(
                    message,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, LossRed.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    color = Color.White,
                    fontSize = 13.sp,
                )
            }
            result?.let { evaluation ->
                EvaluationBody(evaluation)
            }
            }
            if (scroll.maxValue > 0) {
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(scroll),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .semantics { contentDescription = "ACS scroll bar" },
                    style = ScrollbarStyle(
                        minimalHeight = 16.dp,
                        thickness = 8.dp,
                        shape = RoundedCornerShape(4.dp),
                        hoverDurationMillis = 300,
                        unhoverColor = TextSecondary,
                        hoverColor = Color.White,
                    ),
                )
            }
            }
            }
        }
        if (mode == RotationMode.Floating) {
            PanelResizeHandle(
                panelSize = panelSize,
                panelOffset = panelOffset,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                description = "Resize rotation",
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
            )
        }
        }
    }
}

@Composable
private fun EvaluationBody(evaluation: RotationResult) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (evaluation.session.isNotBlank()) {
            Text(
                "Session ${evaluation.session}",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PositionTable(
                title = "Account",
                header = AccountTableHeader,
                rows = if (evaluation.account.isEmpty()) listOf("None") else evaluation.account.map(::accountLine),
                modifier = Modifier.weight(0.85f),
            )
            PositionTable(
                title = "Should be",
                header = TargetTableHeader,
                rows = evaluation.targets.map(::targetLine),
                modifier = Modifier.weight(1.35f),
            )
        }
        DeploymentLine(evaluation.deploymentLine)
        if (evaluation.rules.isNotEmpty()) {
            ReviewBlock(evaluation.rules)
        }
        if (evaluation.orders.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                evaluation.orders.forEach { order ->
                    val buy = order.action == "BUY"
                    val side = if (buy) "buy" else "sell"
                    Text(
                        "Routed $side ${order.symbol}",
                        modifier = Modifier
                            .background(if (buy) Color(0xFF14301C) else Color(0xFF3A1612), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        color = if (buy) GainGreen else LossRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun DeploymentLine(line: String) {
    val standingBy = line.startsWith("Capital is standing by")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(DarkBackground, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(if (standingBy) TextSecondary else GainGreen, CircleShape),
        )
        Spacer(Modifier.width(10.dp))
        Text(line, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ReviewBlock(rules: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel("Review")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(DarkBackground, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            rules.forEach { line ->
                val passed = " passed:" in line
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 3.dp, height = 14.dp)
                            .background(if (passed) GainGreen else LossRed, RoundedCornerShape(2.dp)),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(line, color = Color.White, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = TextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
    )
}

@Composable
private fun FieldGroup(title: String, content: @Composable RowScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(title)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
            content = content,
        )
    }
}

@Composable
private fun PositionTable(title: String, header: String, rows: List<String>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .border(1.dp, TableHeaderBg, RoundedCornerShape(8.dp))
            .background(DarkBackground, RoundedCornerShape(8.dp)),
    ) {
        Text(
            title,
            modifier = Modifier
                .fillMaxWidth()
                .background(TableHeaderBg, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(header, color = TextSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace, softWrap = false)
            rows.forEach { row ->
                Text(row, color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace, softWrap = false)
            }
        }
    }
}

@Composable
private fun LabeledNumber(label: String, description: String, value: String, onValue: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = TextSecondary, fontSize = 11.sp)
        NumberField(description, value, onValue)
    }
}

@Composable
private fun NumberField(description: String, value: String, onValue: (String) -> Unit) {
    BasicTextField(
        value = value,
        onValueChange = { next -> onValue(next.filter { it.isDigit() }) },
        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
        cursorBrush = SolidColor(Color.White),
        singleLine = true,
        modifier = Modifier
            .width(68.dp)
            .background(SurfaceDark, RoundedCornerShape(6.dp))
            .border(1.dp, TableHeaderBg, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp)
            .semantics { contentDescription = description },
    )
}

@Composable
private fun SessionField(value: String, onValue: (String) -> Unit) {
    BasicTextField(
        value = value,
        onValueChange = { next -> onValue(next.filter { it.isDigit() || it == '-' }) },
        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
        cursorBrush = SolidColor(Color.White),
        singleLine = true,
        modifier = Modifier
            .width(112.dp)
            .background(SurfaceDark, RoundedCornerShape(6.dp))
            .border(1.dp, TableHeaderBg, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp)
            .semantics { contentDescription = "Session" },
    )
}

private fun draftConfig(
    trend: String,
    slope: String,
    short: String,
    medium: String,
    momentum: String,
    stop: String,
    target: String,
    slopeMinimum: String,
    buffer: String,
    closes: String,
    cooldown: String,
    hurdle: String,
    vix: String,
    volFloor: String,
    session: String,
    automated: Boolean,
) = RotationConfig(
    trendSessions = trend.toIntOrNull()?.takeIf { it > 0 } ?: 150,
    slopeSessions = slope.toIntOrNull()?.takeIf { it > 0 } ?: 20,
    shortSessions = short.toIntOrNull()?.takeIf { it > 0 } ?: 20,
    mediumSessions = medium.toIntOrNull()?.takeIf { it > 0 } ?: 50,
    momentumSessions = momentum.toIntOrNull()?.takeIf { it > 0 } ?: 63,
    stopPercent = stop.toIntOrNull()?.takeIf { it >= 0 } ?: 8,
    targetPercent = target.toIntOrNull()?.takeIf { it >= 0 } ?: 25,
    slopeMinimumBps = slopeMinimum.toIntOrNull()?.takeIf { it >= 0 } ?: 20,
    trendBufferPercent = buffer.toIntOrNull()?.takeIf { it >= 0 } ?: 1,
    consecutiveCloses = closes.toIntOrNull()?.takeIf { it >= 0 } ?: 5,
    cooldownSessions = cooldown.toIntOrNull()?.takeIf { it >= 0 } ?: 10,
    cashHurdlePercent = hurdle.toIntOrNull()?.takeIf { it >= 0 } ?: 0,
    vixElevated = vix.toIntOrNull()?.takeIf { it >= 0 } ?: 25,
    volFloorBps = volFloor.toIntOrNull()?.takeIf { it >= 0 } ?: 50,
    session = session.trim(),
    automated = automated,
)
