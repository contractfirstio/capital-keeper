package capitalkeeper

import capitalkeeper.gateway.AccountPosition
import capitalkeeper.gateway.DailyPrice
import capitalkeeper.gateway.OrderIntent
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

data class RotationConfig(
    val trendSessions: Int = 150,
    val slopeSessions: Int = 20,
    val shortSessions: Int = 20,
    val mediumSessions: Int = 50,
    val momentumSessions: Int = 63,
    val stopPercent: Int = 8,
    val targetPercent: Int = 25,
    val slopeMinimumBps: Int = 20,
    val trendBufferPercent: Int = 1,
    val consecutiveCloses: Int = 5,
    val cooldownSessions: Int = 10,
    val cashHurdlePercent: Int = 0,
    val vixElevated: Int = 25,
    val volFloorBps: Int = 50,
    val session: String = "",
    val automated: Boolean = false,
) {
    val stopFraction: Double get() = stopPercent / 100.0
    val targetFraction: Double get() = targetPercent / 100.0
    val slopeMinimum: Double get() = slopeMinimumBps / 10000.0
    val trendBuffer: Double get() = trendBufferPercent / 100.0
    val cashHurdle: Double get() = cashHurdlePercent / 100.0
    val volFloor: Double get() = volFloorBps / 10000.0
}

enum class FundRole {
    Growth,
    Defensive,
    Inverse,
    Cash,
    Reference,
}

data class RotationFund(
    val symbol: String,
    val companyName: String,
    val role: FundRole,
    val exchange: String,
    val primaryExchange: String,
    val currency: String,
    val contractId: Long,
)

data class HeldPosition(
    val symbol: String,
    val weightPercent: Int,
    val entry: Double,
    val stop: Double,
    val target: Double,
)

data class ExitMark(
    val symbol: String,
    val session: String,
)

data class TargetRow(
    val symbol: String,
    val weightPercent: Int,
    val action: String,
    val entry: Double,
    val stop: Double,
    val goal: Double,
    val stage: String,
    val showPrices: Boolean = true,
)

data class RotationResult(
    val session: String,
    val deploymentLine: String,
    val rules: List<String>,
    val contextLine: String,
    val commodityLine: String?,
    val account: List<AccountPosition>,
    val targets: List<TargetRow>,
    val performance: List<String>,
    val book: List<HeldPosition>,
    val orders: List<OrderIntent>,
    val exits: List<ExitMark>,
)

internal const val AccountTableHeader = "Symbol  Shares    Average"
internal const val TargetTableHeader = "Symbol  Weight  Action          Stage        Entry     Stop      Goal"

internal fun accountLine(position: AccountPosition): String =
    column(position.symbol, 8) + column(formatShares(position.quantity), 10) + formatPrice(position.averageCost)

internal fun targetLine(row: TargetRow): String {
    val base = column(row.symbol, 8) +
        column("${row.weightPercent}%", 8) +
        column(row.action, 16) +
        column(row.stage, 13)
    if (!row.showPrices) return base.trimEnd()
    return base +
        column(formatPrice(row.entry), 10) +
        column(formatPrice(row.stop), 10) +
        formatPrice(row.goal)
}

private fun column(value: String, width: Int): String = value.padEnd(width)

internal fun formatShares(quantity: Double): String {
    val whole = quantity.toLong()
    return if (quantity == whole.toDouble()) whole.toString() else formatPrice(quantity)
}

const val BaseBandFraction = 0.03
const val MaxActivePositions = 2

private val largeCapSymbols = listOf("SPY", "VOO", "IVV")

private data class Sleeve(
    val symbols: List<String>,
    val role: FundRole,
    val underlying: String? = null,
)

private val decisionSleeves = listOf(
    Sleeve(listOf("QQQ", "XLK"), FundRole.Growth),
    Sleeve(listOf("SPY", "VOO", "IVV"), FundRole.Growth),
    Sleeve(listOf("IWM"), FundRole.Growth),
    Sleeve(listOf("GLD", "IAU"), FundRole.Defensive),
    Sleeve(listOf("TLT", "IEF"), FundRole.Defensive),
    Sleeve(listOf("UUP", "USDU"), FundRole.Defensive),
    Sleeve(listOf("SH"), FundRole.Inverse, underlying = "SPY"),
    Sleeve(listOf("PSQ"), FundRole.Inverse, underlying = "QQQ"),
)

private val cashSymbols = listOf("BOXX", "SGOV", "BIL")

val RotationUniverse = listOf(
    fund("QQQ", "Invesco QQQ Trust", FundRole.Growth, "NASDAQ", 1007),
    fund("XLK", "Technology Select Sector SPDR Fund", FundRole.Growth, "ARCA", 1115),
    fund("SPY", "SPDR S&P 500 ETF Trust", FundRole.Growth, "ARCA", 1008),
    fund("VOO", "Vanguard S&P 500 ETF", FundRole.Growth, "ARCA", 1113),
    fund("IVV", "iShares Core S&P 500 ETF", FundRole.Growth, "ARCA", 1114),
    fund("IWM", "iShares Russell 2000 ETF", FundRole.Growth, "ARCA", 1101),
    fund("RSP", "Invesco S&P 500 Equal Weight ETF", FundRole.Reference, "ARCA", 1102),
    fund("DIA", "SPDR Dow Jones Industrial Average ETF Trust", FundRole.Reference, "ARCA", 1109),
    fund("VIX", "CBOE Volatility Index", FundRole.Reference, "CBOE", 1110),
    fund("DBA", "Invesco DB Agriculture Fund", FundRole.Reference, "ARCA", 1111),
    fund("USO", "United States Oil Fund", FundRole.Reference, "ARCA", 1112),
    fund("GLD", "SPDR Gold Shares", FundRole.Defensive, "ARCA", 1103),
    fund("IAU", "iShares Gold Trust", FundRole.Defensive, "ARCA", 1116),
    fund("TLT", "iShares 20+ Year Treasury Bond ETF", FundRole.Defensive, "ARCA", 1104),
    fund("IEF", "iShares 7-10 Year Treasury Bond ETF", FundRole.Defensive, "ARCA", 1117),
    fund("UUP", "Invesco DB US Dollar Index Bullish Fund", FundRole.Defensive, "ARCA", 1105),
    fund("USDU", "WisdomTree Bloomberg US Dollar Bullish Fund", FundRole.Defensive, "ARCA", 1118),
    fund("SH", "ProShares Short S&P 500", FundRole.Inverse, "ARCA", 1106),
    fund("PSQ", "ProShares Short QQQ", FundRole.Inverse, "ARCA", 1107),
    fund("BOXX", "Alpha Architect 1-3 Month Box ETF", FundRole.Cash, "BATS", 1108),
    fund("SGOV", "iShares 0-3 Month Treasury Bond ETF", FundRole.Cash, "ARCA", 1119),
    fund("BIL", "SPDR Bloomberg 1-3 Month T-Bill ETF", FundRole.Cash, "ARCA", 1120),
)

private fun fund(
    symbol: String,
    companyName: String,
    role: FundRole,
    primaryExchange: String,
    contractId: Long,
) = RotationFund(symbol, companyName, role, "SMART", primaryExchange, "USD", contractId)

fun evaluateRotation(
    history: Map<String, List<DailyPrice>>,
    book: List<HeldPosition>,
    account: List<AccountPosition>,
    config: RotationConfig,
    exits: List<ExitMark> = emptyList(),
): RotationResult {
    val remembered = holdings(account, book, config)
    val aligned = align(history, config.session) ?: return idleRotation(config, account, withWeight(remembered, 100), exits)
    val session = aligned.dates.last()
    val last = aligned.dates.lastIndex
    val stages = stagesAt(aligned.closes, last, config)
    val exitIndexes = exits.mapNotNull { mark ->
        val index = aligned.dates.indexOf(mark.session)
        if (index < 0) null else mark.symbol to index
    }.toMap()
    val heldSymbols = remembered.map { it.symbol }.toSet()
    val candidates = evaluateCandidates(aligned.closes, last, config, exitIndexes, heldSymbols)
    val ranked = candidates.filter { it.passed }.sortedWith(compareByDescending<Candidate> { it.score }.thenBy { it.symbol })
    val leaders = ranked.take(MaxActivePositions).map { it.symbol }
    val leaderSet = leaders.toSet()
    val slot = if (leaders.isEmpty()) 0 else 100 / leaders.size
    val held = remembered.map { position ->
        when {
            position.symbol in leaderSet && slot > 0 -> position.copy(weightPercent = slot)
            position.weightPercent > 0 -> position
            else -> position.copy(weightPercent = 100)
        }
    }
    val prior = held.associateBy { it.symbol }
    val targets = mutableListOf<TargetRow>()
    val nextBook = mutableListOf<HeldPosition>()
    val orders = mutableListOf<OrderIntent>()
    val exitMap = exits.associate { it.symbol to it.session }.toMutableMap()
    val cashSymbol = cashSymbol(aligned.closes)
    held.sortedBy { it.symbol }.forEach { position ->
        if (position.symbol == cashSymbol) return@forEach
        val close = aligned.closes[position.symbol]?.getOrNull(last)
        val stage = stages[position.symbol] ?: "Transition"
        val trail = close?.let { money(it * (1.0 - config.stopFraction)) }
        val keeping = close != null && position.symbol in leaderSet
        when {
            !keeping -> {
                val signal = if (leaderSet.isEmpty()) "EXIT_TO_CASH" else "ROTATE"
                targets += targetRow(position.symbol, position.weightPercent, signal, position.entry, position.stop, position.target, stage)
                orders += order(position.symbol, "SELL", position.weightPercent)
                exitMap[position.symbol] = session
            }
            close <= position.stop -> {
                targets += targetRow(position.symbol, position.weightPercent, "EXIT_TO_CASH", position.entry, position.stop, position.target, stage)
                orders += order(position.symbol, "SELL", position.weightPercent)
                exitMap[position.symbol] = session
            }
            slot < position.weightPercent -> {
                val stop = if (trail != null && trail > position.stop) trail else position.stop
                targets += targetRow(position.symbol, slot, "PARTIAL_TRIM", position.entry, stop, position.target, stage)
                nextBook += position.copy(weightPercent = slot, stop = stop)
                orders += order(position.symbol, "SELL", position.weightPercent - slot)
                exitMap.remove(position.symbol)
            }
            trail != null && trail > position.stop + 0.001 -> {
                targets += targetRow(position.symbol, slot, "ADJUST_STOP", position.entry, trail, position.target, stage)
                nextBook += position.copy(weightPercent = slot, stop = trail)
                if (slot > position.weightPercent) orders += order(position.symbol, "BUY", slot - position.weightPercent)
                exitMap.remove(position.symbol)
            }
            slot > position.weightPercent -> {
                targets += targetRow(position.symbol, slot, "ENTER", position.entry, position.stop, position.target, stage)
                nextBook += position.copy(weightPercent = slot)
                orders += order(position.symbol, "BUY", slot - position.weightPercent)
                exitMap.remove(position.symbol)
            }
            else -> {
                targets += targetRow(position.symbol, slot, "HOLD", position.entry, position.stop, position.target, stage)
                nextBook += position.copy(weightPercent = slot)
                exitMap.remove(position.symbol)
            }
        }
    }
    leaders.forEach { symbol ->
        if (symbol in prior) return@forEach
        val close = aligned.closes.getValue(symbol)[last]
        val entry = money(close)
        val stop = money(close * (1.0 - config.stopFraction))
        val goal = money(close * (1.0 + config.targetFraction))
        targets += targetRow(symbol, slot, "ENTER", entry, stop, goal, stages[symbol] ?: "Advancing")
        nextBook += HeldPosition(symbol, slot, entry, stop, goal)
        orders += order(symbol, "BUY", slot)
        exitMap.remove(symbol)
    }
    val cash = 100 - nextBook.sumOf { it.weightPercent }
    cashSleeve(
        cash = cash,
        held = held.find { it.symbol == cashSymbol },
        close = aligned.closes[cashSymbol]?.getOrNull(last),
        stage = stages[cashSymbol] ?: "Cash",
        symbol = cashSymbol,
        config = config,
        targets = targets,
        nextBook = nextBook,
        orders = orders,
    )
    val deployed = leaders.filter { symbol -> nextBook.any { it.symbol == symbol } }
    return RotationResult(
        session = session,
        deploymentLine = deploymentLine(deployed, cash, cashSymbol),
        rules = ruleLines(candidates, ranked),
        contextLine = contextLine(stages, aligned.closes, last, config),
        commodityLine = commodityLine(stages),
        account = shownAccount(account),
        targets = targets,
        performance = performance(aligned, config),
        book = nextBook,
        orders = if (config.automated) orders else emptyList(),
        exits = exitMap.map { (symbol, marked) -> ExitMark(symbol, marked) }.sortedBy { it.symbol },
    )
}

private data class AlignedHistory(
    val dates: List<String>,
    val closes: Map<String, List<Double>>,
)

private data class Candidate(
    val symbol: String,
    val passed: Boolean,
    val detail: String,
    val score: Double,
)

private fun align(history: Map<String, List<DailyPrice>>, session: String): AlignedHistory? {
    val byDate = RotationUniverse.mapNotNull { fund ->
        val prices = history[fund.symbol].orEmpty()
        if (prices.isEmpty()) null else fund.symbol to prices.associate { it.date to it.close }
    }.toMap()
    if (byDate.isEmpty()) return null
    val dates = byDate.values
        .map { it.keys }
        .reduce { shared, next -> shared.intersect(next) }
        .filter { session.isBlank() || it <= session }
        .sorted()
    if (dates.isEmpty()) return null
    return AlignedHistory(
        dates = dates,
        closes = byDate.mapValues { (_, prices) -> dates.map { prices.getValue(it) } },
    )
}

private fun evaluateCandidates(
    closes: Map<String, List<Double>>,
    index: Int,
    config: RotationConfig,
    exitIndexes: Map<String, Int>,
    held: Set<String>,
): List<Candidate> {
    val benchmark = largeCapSymbols.firstOrNull { it in closes }
    val diverging = when {
        benchmark == null || "RSP" !in closes -> null
        else -> stageOf(closes.getValue(benchmark), index, config) == "Advancing" &&
            stageOf(closes.getValue("RSP"), index, config) != "Advancing"
    }
    val vix = closes["VIX"]?.getOrNull(index)
    val vixHigh = vix != null && vix >= config.vixElevated
    return decisionSleeves.mapNotNull { sleeve ->
        val symbol = sleeve.symbols.firstOrNull { it in closes } ?: return@mapNotNull null
        val series = closes.getValue(symbol)
        if (!priceAligned(series, index, config)) {
            val detail = if (sleeve.role == FundRole.Defensive) {
                "failed consecutive-close / slope buffer"
            } else {
                "price and trend are not aligned"
            }
            return@mapNotNull Candidate(symbol, false, detail, 0.0)
        }
        if (sleeve.role == FundRole.Growth) {
            if (diverging == null || diverging) {
                return@mapNotNull Candidate(symbol, false, "breadth does not confirm", 0.0)
            }
            val dia = closes["DIA"]?.let { stageOf(it, index, config) }
            if (dia == null || dia == "Declining") {
                return@mapNotNull Candidate(symbol, false, "blue-chip trend is not confirmed", 0.0)
            }
            if (vix == null) return@mapNotNull Candidate(symbol, false, "volatility regime is not confirmed", 0.0)
            if (vixHigh) return@mapNotNull Candidate(symbol, false, "volatility regime is elevated", 0.0)
        }
        if (sleeve.role == FundRole.Inverse) {
            val underlying = sleeve.underlying
            val underlyingStage = underlying?.let { name -> closes[name]?.let { stageOf(it, index, config) } }
            if (underlyingStage != "Declining") {
                return@mapNotNull Candidate(symbol, false, "$underlying not in confirmed Stage 4", 0.0)
            }
            if (diverging != true && !vixHigh) {
                return@mapNotNull Candidate(symbol, false, "breadth and volatility do not confirm distribution", 0.0)
            }
        }
        val momentum = momentumOf(series, index, config.momentumSessions)
        if (momentum == null || momentum <= config.cashHurdle) {
            return@mapNotNull Candidate(symbol, false, "failed the cash hurdle", 0.0)
        }
        val exitIndex = exitIndexes[symbol]
        if (symbol !in held && exitIndex != null && index - exitIndex <= config.cooldownSessions) {
            return@mapNotNull Candidate(symbol, false, "re-entry cooldown", 0.0)
        }
        val detail = when (sleeve.role) {
            FundRole.Defensive -> "defensive buffer cleared"
            FundRole.Inverse -> "underlying index is in Stage 4 and distribution is confirmed"
            else -> "price, breadth, and momentum are aligned"
        }
        Candidate(symbol, true, detail, relativeStrength(closes, symbol, index, config, benchmark))
    }
}

private fun ruleLines(candidates: List<Candidate>, ranked: List<Candidate>): List<String> {
    val rankOf = ranked.mapIndexed { index, candidate -> candidate.symbol to (index + 1) }.toMap()
    return candidates.map { candidate ->
        if (!candidate.passed) {
            "${candidate.symbol} blocked: ${candidate.detail}"
        } else {
            val rank = rankOf[candidate.symbol] ?: 0
            val extra = if (rank > MaxActivePositions) ", rank $rank" else ""
            "${candidate.symbol} passed: ${candidate.detail}$extra"
        }
    }
}

private fun priceAligned(closes: List<Double>, index: Int, config: RotationConfig): Boolean {
    if (stageOf(closes, index, config) != "Advancing") return false
    val short = movingAverage(closes, index, config.shortSessions) ?: return false
    val medium = movingAverage(closes, index, config.mediumSessions) ?: return false
    val long = movingAverage(closes, index, config.trendSessions) ?: return false
    if (!(short > medium && medium > long)) return false
    if (long == 0.0 || closes[index] / long - 1.0 < config.trendBuffer) return false
    return consecutiveAbove(closes, index, config) >= config.consecutiveCloses
}

private fun consecutiveAbove(closes: List<Double>, index: Int, config: RotationConfig): Int {
    var count = 0
    var cursor = index
    while (cursor >= 0) {
        val average = movingAverage(closes, cursor, config.trendSessions) ?: break
        if (closes[cursor] <= average) break
        count += 1
        cursor -= 1
    }
    return count
}

private fun relativeStrength(
    closes: Map<String, List<Double>>,
    symbol: String,
    index: Int,
    config: RotationConfig,
    benchmark: String?,
): Double {
    val momentum = momentumOf(closes.getValue(symbol), index, config.momentumSessions) ?: return 0.0
    val benchmarkMomentum = benchmark?.let { momentumOf(closes.getValue(it), index, config.momentumSessions) } ?: 0.0
    val excess = if (benchmark == null) momentum else momentum - benchmarkMomentum
    val volatility = volatilityOf(closes.getValue(symbol), index, config.momentumSessions) ?: config.volFloor
    return excess / max(volatility, config.volFloor)
}

private fun stagesAt(closes: Map<String, List<Double>>, index: Int, config: RotationConfig): Map<String, String> =
    closes.mapValues { (_, series) -> stageOf(series, index, config) }

private fun stageOf(closes: List<Double>, index: Int, config: RotationConfig): String {
    val trend = config.trendSessions
    val slopeSessions = config.slopeSessions
    if (trend <= 0 || slopeSessions <= 0 || index + 1 < trend + slopeSessions) return "Transition"
    val average = mean(closes, index - trend + 1, index)
    val prior = mean(closes, index - slopeSessions - trend + 1, index - slopeSessions)
    if (average == 0.0) return "Transition"
    val slope = (average - prior) / average
    val flat = abs(slope) < config.slopeMinimum
    val close = closes[index]
    val above = close > average
    val near = abs(close - average) / average <= BaseBandFraction
    return when {
        above && !flat && slope > 0.0 -> "Advancing"
        close < average && !flat && slope < 0.0 -> "Declining"
        flat && near -> "Basing"
        above && (flat || slope <= 0.0) -> "Topping"
        else -> "Transition"
    }
}

private fun momentumOf(closes: List<Double>, index: Int, lookback: Int): Double? {
    if (lookback <= 0 || index < lookback) return null
    val base = closes[index - lookback]
    if (base == 0.0) return null
    return closes[index] / base - 1.0
}

private fun volatilityOf(closes: List<Double>, index: Int, lookback: Int): Double? {
    if (lookback <= 0 || index < lookback) return null
    var sum = 0.0
    val returns = DoubleArray(lookback)
    for (offset in 0 until lookback) {
        val at = index - lookback + 1 + offset
        val previous = closes[at - 1]
        if (previous == 0.0) return null
        val ret = closes[at] / previous - 1.0
        returns[offset] = ret
        sum += ret
    }
    val average = sum / lookback
    var squares = 0.0
    for (ret in returns) {
        val delta = ret - average
        squares += delta * delta
    }
    return sqrt(squares / lookback)
}

private fun movingAverage(closes: List<Double>, index: Int, window: Int): Double? {
    if (window <= 0 || index + 1 < window) return null
    return mean(closes, index - window + 1, index)
}

private fun mean(values: List<Double>, from: Int, to: Int): Double {
    var sum = 0.0
    for (index in from..to) sum += values[index]
    return sum / (to - from + 1)
}

private fun contextLine(
    stages: Map<String, String>,
    closes: Map<String, List<Double>>,
    index: Int,
    config: RotationConfig,
): String {
    val parts = mutableListOf<String>()
    listOf("SPY", "QQQ", "RSP", "DIA").forEach { symbol ->
        stages[symbol]?.let { stage -> parts += "$symbol $stage" }
    }
    val vix = closes["VIX"]?.getOrNull(index)
    if (vix != null) {
        val regime = if (vix >= config.vixElevated) "elevated" else "orderly"
        parts += "VIX ${formatPrice(vix)} $regime"
    }
    if (parts.isEmpty()) return "Context: none"
    return "Context: " + parts.joinToString(" · ")
}

private fun commodityLine(stages: Map<String, String>): String? {
    val parts = listOf("DBA", "USO").mapNotNull { symbol -> stages[symbol]?.let { "$symbol $it" } }
    if (parts.isEmpty()) return null
    return "Commodity context: " + parts.joinToString(" · ")
}

private fun deploymentLine(deployed: List<String>, cash: Int, cashSymbol: String): String = when {
    deployed.isEmpty() -> "Capital is standing by in $cashSymbol."
    cash <= 0 -> "Capital is deployed in ${deployed.joinToString(" and ")}."
    else -> "Capital is deployed in ${deployed.joinToString(" and ")}. Unallocated capital is standing by in $cashSymbol."
}

private fun cashSymbol(closes: Map<String, List<Double>>): String =
    cashSymbols.firstOrNull { it in closes } ?: "BOXX"

private fun performance(history: AlignedHistory, config: RotationConfig): List<String> {
    val start = config.trendSessions + config.slopeSessions - 1
    val end = history.dates.lastIndex
    if (start < 0 || end <= start) return emptyPerformance(spyAvailable = false)
    var equity = 1.0
    var peak = 1.0
    var maxDrawdown = 0.0
    var rotations = 0
    var cashSessions = 0
    var riskSessions = 0
    var defensiveSessions = 0
    var inverseSessions = 0
    var wins = 0
    var losses = 0
    var previous: Set<String>? = null
    val opened = mutableMapOf<String, Double>()
    val exitIndexes = mutableMapOf<String, Int>()
    val cashName = cashSymbol(history.closes)
    for (index in start until end) {
        val leaders = leadersAt(history.closes, index, config, exitIndexes)
        val leaderSet = leaders.toSet()
        if (previous == null) {
            if (leaderSet.isNotEmpty()) rotations += 1
        } else if (leaderSet != previous) {
            rotations += 1
            previous.filter { it !in leaderSet }.forEach { symbol ->
                exitIndexes[symbol] = index
                val entry = opened.remove(symbol) ?: return@forEach
                if (history.closes.getValue(symbol)[index] > entry) wins += 1 else losses += 1
            }
        }
        leaders.forEach { symbol ->
            opened.putIfAbsent(symbol, history.closes.getValue(symbol)[index])
            exitIndexes.remove(symbol)
        }
        if (leaders.isEmpty()) {
            cashSessions += 1
        } else {
            val roles = leaders.mapNotNull { roleOf(it) }.toSet()
            if (FundRole.Growth in roles) riskSessions += 1
            if (FundRole.Defensive in roles) defensiveSessions += 1
            if (FundRole.Inverse in roles) inverseSessions += 1
        }
        val weight = if (leaders.isEmpty()) 0.0 else 1.0 / leaders.size
        var ret = 0.0
        leaders.forEach { symbol ->
            val series = history.closes.getValue(symbol)
            ret += weight * (series[index + 1] / series[index] - 1.0)
        }
        val cashWeight = 1.0 - weight * leaders.size
        val bills = history.closes[cashName]
        if (bills != null) ret += cashWeight * (bills[index + 1] / bills[index] - 1.0)
        equity *= 1.0 + ret
        if (equity > peak) peak = equity
        val drawdown = if (peak == 0.0) 0.0 else (peak - equity) / peak
        if (drawdown > maxDrawdown) maxDrawdown = drawdown
        previous = leaderSet
    }
    val sessions = end - start
    val spy = history.closes["SPY"]
    val buyAndHold = spy?.let { it[end] / it[start] - 1.0 }
    val annual = rotations * 252.0 / sessions
    val winRate = if (wins + losses == 0) "n/a" else formatWholePercent(wins.toDouble() / (wins + losses))
    val lossRate = if (wins + losses == 0) "n/a" else formatWholePercent(losses.toDouble() / (wins + losses))
    return listOf(
        "Cumulative return ${formatSignedPercent(equity - 1.0)}",
        "Buy and hold SPY ${if (buyAndHold == null) "n/a" else formatSignedPercent(buyAndHold)}",
        "Maximum drawdown ${formatSignedPercent(maxDrawdown)}",
        "Win rate $winRate",
        "Loss rate $lossRate",
        "Rotations $rotations",
        "Annual rotations ${formatAnnual(annual)}",
        "Time in BOXX ${formatWholePercent(cashSessions.toDouble() / sessions)}",
        "Time in risk ${formatWholePercent(riskSessions.toDouble() / sessions)}",
        "Time in defensive ${formatWholePercent(defensiveSessions.toDouble() / sessions)}",
        "Time in inverse ${formatWholePercent(inverseSessions.toDouble() / sessions)}",
        "Completed ${history.dates[start]} through ${history.dates[end - 1]}",
    )
}

private fun leadersAt(
    closes: Map<String, List<Double>>,
    index: Int,
    config: RotationConfig,
    exitIndexes: Map<String, Int>,
): List<String> =
    evaluateCandidates(closes, index, config, exitIndexes, emptySet())
        .filter { it.passed }
        .sortedWith(compareByDescending<Candidate> { it.score }.thenBy { it.symbol })
        .take(MaxActivePositions)
        .map { it.symbol }

private fun roleOf(symbol: String): FundRole? =
    decisionSleeves.firstOrNull { symbol in it.symbols }?.role
        ?: if (symbol in cashSymbols) FundRole.Cash else null

private fun emptyPerformance(spyAvailable: Boolean): List<String> = listOf(
    "Cumulative return 0.00%",
    "Buy and hold SPY ${if (spyAvailable) "0.00%" else "n/a"}",
    "Maximum drawdown 0.00%",
    "Win rate n/a",
    "Loss rate n/a",
    "Rotations 0",
    "Annual rotations 0.00",
    "Time in BOXX 0%",
    "Time in risk 0%",
    "Time in defensive 0%",
    "Time in inverse 0%",
    "Completed sessions none",
)

private fun idleRotation(
    config: RotationConfig,
    account: List<AccountPosition>,
    book: List<HeldPosition>,
    exits: List<ExitMark>,
): RotationResult {
    val cashName = "BOXX"
    val targets = mutableListOf<TargetRow>()
    val orders = mutableListOf<OrderIntent>()
    val nextBook = mutableListOf<HeldPosition>()
    val exitMap = exits.associate { it.symbol to it.session }.toMutableMap()
    book.sortedBy { it.symbol }.forEach { position ->
        if (position.symbol == cashName) return@forEach
        targets += targetRow(position.symbol, position.weightPercent, "EXIT_TO_CASH", position.entry, position.stop, position.target, "Cash")
        orders += order(position.symbol, "SELL", position.weightPercent)
        if (config.session.isNotBlank()) exitMap[position.symbol] = config.session
    }
    cashSleeve(
        cash = 100,
        held = book.find { it.symbol == cashName },
        close = null,
        stage = "Cash",
        symbol = cashName,
        config = config,
        targets = targets,
        nextBook = nextBook,
        orders = orders,
    )
    return RotationResult(
        session = "",
        deploymentLine = "Capital is standing by in $cashName.",
        rules = emptyList(),
        contextLine = "Context: none",
        commodityLine = null,
        account = shownAccount(account),
        targets = targets,
        performance = emptyPerformance(spyAvailable = false),
        book = nextBook,
        orders = if (config.automated) orders else emptyList(),
        exits = exitMap.map { (symbol, session) -> ExitMark(symbol, session) }.sortedBy { it.symbol },
    )
}

private fun cashSleeve(
    cash: Int,
    held: HeldPosition?,
    close: Double?,
    stage: String,
    symbol: String,
    config: RotationConfig,
    targets: MutableList<TargetRow>,
    nextBook: MutableList<HeldPosition>,
    orders: MutableList<OrderIntent>,
) {
    val targetWeight = cash.coerceAtLeast(0)
    when {
        targetWeight == 0 && held == null -> return
        targetWeight == 0 && held != null -> {
            val selling = if (held.weightPercent > 0) held.weightPercent else 100
            targets += targetRow(symbol, selling, "ROTATE", held.entry, held.stop, held.target, stage)
            orders += order(symbol, "SELL", selling)
        }
        held == null -> {
            val prices = close?.let { sleevePrices(it, config) }
            if (prices == null) {
                targets += TargetRow(symbol, targetWeight, "ENTER", 0.0, 0.0, 0.0, "Cash", showPrices = false)
            } else {
                targets += targetRow(symbol, targetWeight, "ENTER", prices.first, prices.second, prices.third, stage)
                nextBook += HeldPosition(symbol, targetWeight, prices.first, prices.second, prices.third)
            }
            orders += order(symbol, "BUY", targetWeight)
        }
        held.weightPercent == targetWeight -> {
            targets += targetRow(symbol, targetWeight, "HOLD", held.entry, held.stop, held.target, stage)
            nextBook += held
        }
        targetWeight < held.weightPercent && targetWeight == held.weightPercent / 2 -> {
            targets += targetRow(symbol, targetWeight, "PARTIAL_TRIM", held.entry, held.stop, held.target, stage)
            nextBook += held.copy(weightPercent = targetWeight)
            orders += order(symbol, "SELL", held.weightPercent - targetWeight)
        }
        targetWeight < held.weightPercent -> {
            targets += targetRow(symbol, targetWeight, "ROTATE", held.entry, held.stop, held.target, stage)
            nextBook += held.copy(weightPercent = targetWeight)
            orders += order(symbol, "SELL", held.weightPercent - targetWeight)
        }
        else -> {
            targets += targetRow(symbol, targetWeight, "ENTER", held.entry, held.stop, held.target, stage)
            nextBook += held.copy(weightPercent = targetWeight)
            orders += order(symbol, "BUY", targetWeight - held.weightPercent)
        }
    }
}

private fun sleevePrices(close: Double, config: RotationConfig): Triple<Double, Double, Double> {
    val entry = money(close)
    val stop = money(close * (1.0 - config.stopFraction))
    val goal = money(close * (1.0 + config.targetFraction))
    return Triple(entry, stop, goal)
}

private fun holdings(
    account: List<AccountPosition>,
    memory: List<HeldPosition>,
    config: RotationConfig,
): List<HeldPosition> {
    val remembered = memory.associateBy { it.symbol }
    return account.mapNotNull { position ->
        if (position.quantity <= 0.0) return@mapNotNull null
        val fund = RotationUniverse.find { it.symbol == position.symbol } ?: return@mapNotNull null
        if (fund.role == FundRole.Reference) return@mapNotNull null
        val entry = position.averageCost
        val prior = remembered[position.symbol]
        if (prior != null) {
            prior.copy(entry = entry)
        } else {
            HeldPosition(
                symbol = position.symbol,
                weightPercent = 0,
                entry = entry,
                stop = money(entry * (1.0 - config.stopFraction)),
                target = money(entry * (1.0 + config.targetFraction)),
            )
        }
    }
}

private fun withWeight(positions: List<HeldPosition>, weight: Int): List<HeldPosition> =
    positions.map { position -> if (position.weightPercent > 0) position else position.copy(weightPercent = weight) }

private fun shownAccount(account: List<AccountPosition>): List<AccountPosition> =
    account.filter { it.quantity > 0.0 }.sortedBy { it.symbol }

private fun targetRow(
    symbol: String,
    weight: Int,
    signal: String,
    entry: Double,
    stop: Double,
    goal: Double,
    stage: String,
) = TargetRow(symbol, weight, signal, entry, stop, goal, stage)

private fun order(symbol: String, action: String, quantity: Int): OrderIntent {
    val fund = RotationUniverse.first { it.symbol == symbol }
    return OrderIntent(symbol, action, quantity, fund.exchange, fund.primaryExchange, fund.currency, fund.contractId)
}

internal fun money(value: Double): Double {
    val cents = floor(value * 100.0 + 0.5).toLong()
    return cents / 100.0
}

internal fun formatSignedPercent(value: Double): String {
    val cents = floor(value * 10000.0 + 0.5).toLong()
    val sign = if (cents < 0) "-" else ""
    val absolute = abs(cents)
    val whole = absolute / 100
    val fraction = (absolute % 100).toString().padStart(2, '0')
    return "$sign$whole.$fraction%"
}

internal fun formatWholePercent(fraction: Double): String {
    val value = floor(fraction * 100.0 + 0.5).toInt()
    return "$value%"
}

internal fun formatAnnual(value: Double): String {
    val cents = floor(value * 100.0 + 0.5).toLong()
    val sign = if (cents < 0) "-" else ""
    val absolute = abs(cents)
    val whole = absolute / 100
    val fraction = (absolute % 100).toString().padStart(2, '0')
    return "$sign$whole.$fraction"
}
