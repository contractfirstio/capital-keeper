package capitalkeeper

import capitalkeeper.gateway.AccountPosition
import capitalkeeper.gateway.DailyPrice
import capitalkeeper.gateway.OrderIntent
import kotlin.math.abs
import kotlin.math.floor

data class RotationConfig(
    val trendSessions: Int = 150,
    val slopeSessions: Int = 20,
    val momentumSessions: Int = 63,
    val stopPercent: Int = 8,
    val targetPercent: Int = 25,
    val session: String = "",
    val automated: Boolean = false,
) {
    val stopFraction: Double get() = stopPercent / 100.0
    val targetFraction: Double get() = targetPercent / 100.0
}

enum class FundRole {
    Growth,
    Breadth,
    Defensive,
    Inverse,
    Cash,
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

data class TargetRow(
    val symbol: String,
    val weightPercent: Int,
    val action: String,
    val entry: Double,
    val stop: Double,
    val goal: Double,
    val showPrices: Boolean = true,
)

data class RotationResult(
    val session: String,
    val configLine: String,
    val modeLine: String,
    val stagesLine: String,
    val rankLine: String?,
    val rankFormula: String,
    val consideredLine: String,
    val account: List<AccountPosition>,
    val targets: List<TargetRow>,
    val cashLine: String,
    val waitLine: String?,
    val performance: List<String>,
    val book: List<HeldPosition>,
    val orders: List<OrderIntent>,
)

internal const val AccountTableHeader = "Symbol  Shares    Average"
internal const val TargetTableHeader = "Symbol  Weight  Action      Entry     Stop      Goal"

internal fun accountLine(position: AccountPosition): String =
    column(position.symbol, 8) + column(formatShares(position.quantity), 10) + formatPrice(position.averageCost)

internal fun targetLine(row: TargetRow): String {
    val base = column(row.symbol, 8) + column("${row.weightPercent}%", 8) + column(row.action, 12)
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

const val FlatSlopeFraction = 0.002
const val BaseBandFraction = 0.03
const val MaxActivePositions = 2

val RotationUniverse = listOf(
    fund("QQQ", "Invesco QQQ Trust", FundRole.Growth, "NASDAQ", 1007),
    fund("SPY", "SPDR S&P 500 ETF Trust", FundRole.Growth, "ARCA", 1008),
    fund("IWM", "iShares Russell 2000 ETF", FundRole.Growth, "ARCA", 1101),
    fund("RSP", "Invesco S&P 500 Equal Weight ETF", FundRole.Breadth, "ARCA", 1102),
    fund("GLD", "SPDR Gold Shares", FundRole.Defensive, "ARCA", 1103),
    fund("TLT", "iShares 20+ Year Treasury Bond ETF", FundRole.Defensive, "ARCA", 1104),
    fund("UUP", "Invesco DB US Dollar Index Bullish Fund", FundRole.Defensive, "ARCA", 1105),
    fund("SH", "ProShares Short S&P 500", FundRole.Inverse, "ARCA", 1106),
    fund("PSQ", "ProShares Short QQQ", FundRole.Inverse, "ARCA", 1107),
    fund("BOXX", "Alpha Architect 1-3 Month Box ETF", FundRole.Cash, "BATS", 1108),
)

private val cashSymbol: String
    get() = RotationUniverse.first { it.role == FundRole.Cash }.symbol

private fun fund(
    symbol: String,
    companyName: String,
    role: FundRole,
    primaryExchange: String,
    contractId: Long,
) = RotationFund(symbol, companyName, role, "SMART", primaryExchange, "USD", contractId)

fun configLine(config: RotationConfig): String =
    "Trend ${config.trendSessions} sessions. Slope ${config.slopeSessions} sessions. " +
        "Momentum ${config.momentumSessions} sessions. Stop ${config.stopPercent}%. Target ${config.targetPercent}%."

fun modeLine(automated: Boolean): String =
    if (automated) "The app sends the orders. Your money stays in your account."
    else "You place the orders yourself."

fun evaluateRotation(
    history: Map<String, List<DailyPrice>>,
    book: List<HeldPosition>,
    account: List<AccountPosition>,
    config: RotationConfig,
): RotationResult {
    val remembered = holdings(account, book, config)
    val aligned = align(history, config.session) ?: return idleRotation(config, account, withWeight(remembered, 100))
    val session = aligned.dates.last()
    val last = aligned.dates.lastIndex
    val stages = stagesAt(aligned.closes, last, config)
    val ranked = leadersAt(aligned.closes, last, config)
    val leaders = ranked.take(MaxActivePositions).map { it.first }
    val slot = if (leaders.isEmpty()) 0 else 100 / leaders.size
    val held = remembered.map { position ->
        when {
            position.symbol in leaders && slot > 0 -> position.copy(weightPercent = slot)
            position.weightPercent > 0 -> position
            else -> position.copy(weightPercent = 100)
        }
    }
    val prior = held.associateBy { it.symbol }
    val targets = mutableListOf<TargetRow>()
    val nextBook = mutableListOf<HeldPosition>()
    val orders = mutableListOf<OrderIntent>()
    held.sortedBy { it.symbol }.forEach { position ->
        if (position.symbol == cashSymbol) return@forEach
        val close = aligned.closes[position.symbol]?.get(last)
        val trail = close?.let { money(it * (1.0 - config.stopFraction)) }
        when {
            close == null || position.symbol !in leaders -> {
                val signal = if (leaders.isEmpty()) "EXIT_TO_CASH" else "ROTATE"
                targets += targetRow(position.symbol, position.weightPercent, signal, position.entry, position.stop, position.target)
                orders += order(position.symbol, "SELL", position.weightPercent)
            }
            close <= position.stop -> {
                targets += targetRow(position.symbol, position.weightPercent, "STOP", position.entry, position.stop, position.target)
                orders += order(position.symbol, "SELL", position.weightPercent)
            }
            trail != null && trail > position.stop + 0.001 -> {
                targets += targetRow(position.symbol, position.weightPercent, "ADJUST_STOP", position.entry, trail, position.target)
                nextBook += position.copy(stop = trail)
            }
            else -> {
                targets += targetRow(
                    position.symbol,
                    position.weightPercent,
                    "HOLD",
                    position.entry,
                    position.stop,
                    position.target,
                )
                nextBook += position
            }
        }
    }
    ranked.forEachIndexed { index, (symbol, _) ->
        if (symbol !in leaders || symbol in prior) return@forEachIndexed
        val close = aligned.closes.getValue(symbol)[last]
        val entry = money(close)
        val stop = money(close * (1.0 - config.stopFraction))
        val target = money(close * (1.0 + config.targetFraction))
        targets += targetRow(symbol, slot, "ENTER", entry, stop, target)
        nextBook += HeldPosition(symbol, slot, entry, stop, target)
        orders += order(symbol, "BUY", slot)
    }
    val cash = 100 - nextBook.sumOf { it.weightPercent }
    cashSleeve(
        cash = cash,
        held = held.find { it.symbol == cashSymbol },
        close = aligned.closes[cashSymbol]?.getOrNull(last),
        config = config,
        targets = targets,
        nextBook = nextBook,
        orders = orders,
    )
    val third = ranked.getOrNull(2)
    return RotationResult(
        session = session,
        configLine = configLine(config),
        modeLine = modeLine(config.automated),
        stagesLine = stagesLine(stages),
        rankLine = third?.let { (symbol, _) -> "$symbol is also rising, but it is only third, so do not buy it." },
        rankFormula = "Strength is how much a fund rose over the last ${config.momentumSessions} days. The biggest rise comes first.",
        consideredLine = "Gold, bonds, the dollar, and funds that rise when the market falls were checked before using cash.",
        account = shownAccount(account),
        targets = targets,
        cashLine = "Cash $cash% in $cashSymbol",
        waitLine = if (leaders.isEmpty()) "Do nothing today. No fund is rising strongly enough to buy." else null,
        performance = performance(aligned, config),
        book = nextBook,
        orders = if (config.automated) orders else emptyList(),
    )
}

private data class AlignedHistory(
    val dates: List<String>,
    val closes: Map<String, List<Double>>,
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

private fun stagesLine(stages: Map<String, String>): String {
    val present = RotationUniverse.filter { it.symbol in stages }
    if (present.isEmpty()) return "Stages: none"
    return "Stages: " + present.joinToString(" · ") { fund -> "${fund.symbol} ${stages.getValue(fund.symbol)}" }
}

private fun stagesAt(closes: Map<String, List<Double>>, index: Int, config: RotationConfig): Map<String, String> =
    closes.mapValues { (_, series) -> stageOf(series, index, config) }

private fun leadersAt(closes: Map<String, List<Double>>, index: Int, config: RotationConfig): List<Pair<String, Double>> =
    RotationUniverse.mapNotNull { fund ->
        if (fund.role == FundRole.Breadth || fund.role == FundRole.Cash) return@mapNotNull null
        val series = closes[fund.symbol] ?: return@mapNotNull null
        if (stageOf(series, index, config) != "Advancing") return@mapNotNull null
        val momentum = momentumOf(series, index, config.momentumSessions) ?: return@mapNotNull null
        fund.symbol to momentum
    }.sortedWith(compareByDescending<Pair<String, Double>> { it.second }.thenBy { it.first })

private fun stageOf(closes: List<Double>, index: Int, config: RotationConfig): String {
    val trend = config.trendSessions
    val slopeSessions = config.slopeSessions
    if (trend <= 0 || slopeSessions <= 0 || index + 1 < trend + slopeSessions) return "Transition"
    val average = mean(closes, index - trend + 1, index)
    val prior = mean(closes, index - slopeSessions - trend + 1, index - slopeSessions)
    if (average == 0.0) return "Transition"
    val slope = average - prior
    val flat = abs(slope) / average < FlatSlopeFraction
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

private fun mean(values: List<Double>, from: Int, to: Int): Double {
    var sum = 0.0
    for (index in from..to) sum += values[index]
    return sum / (to - from + 1)
}

private fun performance(history: AlignedHistory, config: RotationConfig): List<String> {
    val start = config.trendSessions + config.slopeSessions - 1
    val end = history.dates.lastIndex
    if (start < 0 || end <= start) {
        return listOf(
            "Cumulative return 0.00%",
            "Buy and hold SPY 0.00%",
            "Maximum drawdown 0.00%",
            "Win rate n/a",
            "Rotations 0",
            "Annual rotations 0.00",
            "Time in cash 0%",
            "Time invested 0%",
            "Completed sessions none",
        )
    }
    var equity = 1.0
    var peak = 1.0
    var maxDrawdown = 0.0
    var rotations = 0
    var cashSessions = 0
    var investedSessions = 0
    var wins = 0
    var losses = 0
    var previous: Set<String>? = null
    val opened = mutableMapOf<String, Double>()
    for (index in start until end) {
        val leaders = leadersAt(history.closes, index, config).take(MaxActivePositions).map { it.first }.toSet()
        if (previous == null) {
            if (leaders.isNotEmpty()) rotations += 1
        } else if (leaders != previous) {
            rotations += 1
            previous.filter { it !in leaders }.forEach { symbol ->
                val entry = opened.remove(symbol) ?: return@forEach
                if (history.closes.getValue(symbol)[index] > entry) wins += 1 else losses += 1
            }
        }
        leaders.forEach { symbol -> opened.putIfAbsent(symbol, history.closes.getValue(symbol)[index]) }
        if (leaders.isEmpty()) cashSessions += 1 else investedSessions += 1
        val weight = if (leaders.isEmpty()) 0.0 else 1.0 / leaders.size
        var ret = 0.0
        leaders.forEach { symbol ->
            val series = history.closes.getValue(symbol)
            ret += weight * (series[index + 1] / series[index] - 1.0)
        }
        val cashWeight = 1.0 - weight * leaders.size
        val bills = history.closes[cashSymbol]
        if (bills != null) ret += cashWeight * (bills[index + 1] / bills[index] - 1.0)
        equity *= 1.0 + ret
        if (equity > peak) peak = equity
        val drawdown = if (peak == 0.0) 0.0 else (peak - equity) / peak
        if (drawdown > maxDrawdown) maxDrawdown = drawdown
        previous = leaders
    }
    val sessions = end - start
    val spy = history.closes["SPY"]
    val buyAndHold = spy?.let { it[end] / it[start] - 1.0 }
    val annual = rotations * 252.0 / sessions
    val winRate = if (wins + losses == 0) "n/a" else formatWholePercent(wins.toDouble() / (wins + losses))
    return listOf(
        "Cumulative return ${formatSignedPercent(equity - 1.0)}",
        "Buy and hold SPY ${if (buyAndHold == null) "n/a" else formatSignedPercent(buyAndHold)}",
        "Maximum drawdown ${formatSignedPercent(maxDrawdown)}",
        "Win rate $winRate",
        "Rotations $rotations",
        "Annual rotations ${formatAnnual(annual)}",
        "Time in cash ${formatWholePercent(cashSessions.toDouble() / sessions)}",
        "Time invested ${formatWholePercent(investedSessions.toDouble() / sessions)}",
        "Completed ${history.dates[start]} through ${history.dates[end - 1]}",
    )
}

private fun idleRotation(
    config: RotationConfig,
    account: List<AccountPosition>,
    book: List<HeldPosition>,
): RotationResult {
    val targets = mutableListOf<TargetRow>()
    val orders = mutableListOf<OrderIntent>()
    val nextBook = mutableListOf<HeldPosition>()
    book.sortedBy { it.symbol }.forEach { position ->
        if (position.symbol == cashSymbol) return@forEach
        targets += targetRow(position.symbol, position.weightPercent, "EXIT_TO_CASH", position.entry, position.stop, position.target)
        orders += order(position.symbol, "SELL", position.weightPercent)
    }
    cashSleeve(
        cash = 100,
        held = book.find { it.symbol == cashSymbol },
        close = null,
        config = config,
        targets = targets,
        nextBook = nextBook,
        orders = orders,
    )
    return RotationResult(
        session = "",
        configLine = configLine(config),
        modeLine = modeLine(config.automated),
        stagesLine = "Stages: none",
        rankLine = null,
        rankFormula = "Strength is how much a fund rose over the last ${config.momentumSessions} days. The biggest rise comes first.",
        consideredLine = "Gold, bonds, the dollar, and funds that rise when the market falls were checked before using cash.",
        account = shownAccount(account),
        targets = targets,
        cashLine = "Cash 100% in $cashSymbol",
        waitLine = "Do nothing today. No fund is rising strongly enough to buy.",
        performance = listOf(
            "Cumulative return 0.00%",
            "Buy and hold SPY n/a",
            "Maximum drawdown 0.00%",
            "Win rate n/a",
            "Rotations 0",
            "Annual rotations 0.00",
            "Time in cash 0%",
            "Time invested 0%",
            "Completed sessions none",
        ),
        book = nextBook,
        orders = if (config.automated) orders else emptyList(),
    )
}

private fun cashSleeve(
    cash: Int,
    held: HeldPosition?,
    close: Double?,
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
            targets += targetRow(cashSymbol, selling, "ROTATE", held.entry, held.stop, held.target)
            orders += order(cashSymbol, "SELL", selling)
        }
        held == null -> {
            val prices = close?.let { sleevePrices(it, config) }
            if (prices == null) {
                targets += TargetRow(cashSymbol, targetWeight, "Buy", 0.0, 0.0, 0.0, showPrices = false)
            } else {
                targets += targetRow(cashSymbol, targetWeight, "ENTER", prices.first, prices.second, prices.third)
                nextBook += HeldPosition(cashSymbol, targetWeight, prices.first, prices.second, prices.third)
            }
            orders += order(cashSymbol, "BUY", targetWeight)
        }
        held.weightPercent == targetWeight -> {
            targets += targetRow(cashSymbol, targetWeight, "HOLD", held.entry, held.stop, held.target)
            nextBook += held
        }
        targetWeight < held.weightPercent && targetWeight == held.weightPercent / 2 -> {
            targets += targetRow(cashSymbol, targetWeight, "PARTIAL_TRIM", held.entry, held.stop, held.target)
            nextBook += held.copy(weightPercent = targetWeight)
            orders += order(cashSymbol, "SELL", held.weightPercent - targetWeight)
        }
        targetWeight < held.weightPercent -> {
            targets += targetRow(cashSymbol, targetWeight, "ROTATE", held.entry, held.stop, held.target)
            nextBook += held.copy(weightPercent = targetWeight)
            orders += order(cashSymbol, "SELL", held.weightPercent - targetWeight)
        }
        else -> {
            targets += targetRow(cashSymbol, targetWeight, "ENTER", held.entry, held.stop, held.target)
            nextBook += held.copy(weightPercent = targetWeight)
            orders += order(cashSymbol, "BUY", targetWeight - held.weightPercent)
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
) = TargetRow(symbol, weight, actionLabel(signal), entry, stop, goal)

private fun actionLabel(signal: String): String = when (signal) {
    "ENTER" -> "Buy"
    "HOLD" -> "Keep"
    "ADJUST_STOP" -> "Raise stop"
    "PARTIAL_TRIM" -> "Sell half"
    "ROTATE", "EXIT_TO_CASH", "STOP" -> "Sell"
    else -> signal
}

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
