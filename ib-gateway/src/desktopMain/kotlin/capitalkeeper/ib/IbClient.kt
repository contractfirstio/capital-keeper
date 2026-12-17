package capitalkeeper.ib

import capitalkeeper.gateway.AccountPosition
import capitalkeeper.gateway.ContractQuery
import capitalkeeper.gateway.ContractRef
import capitalkeeper.gateway.DailyPrice
import capitalkeeper.gateway.Gateway
import capitalkeeper.gateway.InstrumentListing
import capitalkeeper.gateway.InstrumentQueries
import capitalkeeper.gateway.OrderIntent
import capitalkeeper.gateway.PriceBand
import com.ib.client.Bar
import com.ib.client.Contract
import com.ib.client.ContractDetails
import com.ib.client.Decimal
import com.ib.client.DefaultEWrapper
import com.ib.client.EClientSocket
import com.ib.client.EJavaSignal
import com.ib.client.EReader
import com.ib.client.Order
import com.ib.client.PriceIncrement
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Collections
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.coroutines.suspendCoroutine

class GatewayAddress(val host: String, val port: Int) {
    companion object {
        fun parse(raw: String): GatewayAddress {
            val endpoint = raw.removePrefix("ib://")
            val host = endpoint.substringBeforeLast(":")
            val port = endpoint.substringAfterLast(":").toInt()
            return GatewayAddress(host, port)
        }
    }
}

class IbClient(private val address: GatewayAddress) : Gateway {
    private val signal = EJavaSignal()
    private val details = ConcurrentHashMap<Int, CompletableFuture<List<ContractDetails>>>()
    private val rules = ConcurrentHashMap<Int, CompletableFuture<List<PriceBand>>>()
    private val received = ConcurrentHashMap<Int, MutableList<ContractDetails>>()
    private val priceRequests = ConcurrentHashMap<Int, CompletableFuture<List<DailyPrice>>>()
    private val priceBars = ConcurrentHashMap<Int, MutableList<DailyPrice>>()
    private val ready = CompletableFuture<Boolean>()
    private val positionRequest = AtomicReference<CompletableFuture<List<AccountPosition>>?>(null)
    private val positionRows = Collections.synchronizedList(mutableListOf<AccountPosition>())
    private val reqIds = AtomicInteger(1)
    private val socket = EClientSocket(Wrapper(), signal)

    override suspend fun resolve(symbol: String): List<InstrumentListing> =
        suspendCoroutine { continuation ->
            thread(isDaemon = true, name = "ib-client-lookup") {
                continuation.resumeWith(runCatching { lookup(symbol) })
            }
        }

    private fun lookup(symbol: String): List<InstrumentListing> {
        val queries = InstrumentQueries.forSymbol(symbol)
        if (queries.isEmpty()) return emptyList()
        if (!connect()) return emptyList()
        return queries
            .flatMap { requestDetails(it) }
            .map { raw -> raw.listing.copy(priceBands = requestRule(raw.ruleId)) }
            .filter { it.session in SUPPORTED }
            .sortedWith(compareBy({ it.currency }, { it.primaryExchange }))
    }

    private fun connect(): Boolean {
        if (socket.isConnected) return true
        synchronized(this) {
            if (socket.isConnected) return true
            return try {
                val tcp = Socket()
                tcp.connect(InetSocketAddress(address.host, address.port), CONNECT_TIMEOUT_MS)
                socket.eConnect(tcp, CLIENT_ID)
                if (!socket.isConnected) return false
                startReader()
                ready.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            } catch (thrown: Exception) {
                if (socket.isConnected) thrown.printStackTrace()
                false
            }
        }
    }

    private fun startReader() {
        val reader = EReader(socket, signal)
        reader.start()
        thread(isDaemon = true, name = "ib-client-reader") {
            while (socket.isConnected) {
                signal.waitForSignal()
                try {
                    reader.processMsgs()
                } catch (thrown: Exception) {
                    thrown.printStackTrace()
                    break
                }
            }
        }
    }

    private fun requestDetails(query: ContractQuery): List<RawListing> {
        val reqId = reqIds.getAndIncrement()
        val future = CompletableFuture<List<ContractDetails>>()
        details[reqId] = future
        val contract = Contract()
        contract.symbol(query.symbol)
        contract.secType(query.securityType)
        contract.exchange(query.exchange)
        contract.currency(query.currency)
        socket.reqContractDetails(reqId, contract)
        return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).mapNotNull(::toRaw)
    }

    override suspend fun dailyPrices(contract: ContractRef): List<DailyPrice> =
        suspendCoroutine { continuation ->
            thread(isDaemon = true, name = "ib-client-prices") {
                continuation.resumeWith(runCatching { requestPrices(contract) })
            }
        }

    private fun requestPrices(contract: ContractRef): List<DailyPrice> {
        if (!connect()) return emptyList()
        val reqId = reqIds.getAndIncrement()
        val future = CompletableFuture<List<DailyPrice>>()
        priceRequests[reqId] = future
        priceBars[reqId] = Collections.synchronizedList(mutableListOf())
        val listed = Contract()
        listed.conid(contract.contractId.toInt())
        listed.symbol(contract.symbol)
        listed.secType(contract.securityType.ifBlank { "STK" })
        listed.exchange(contract.exchange)
        listed.primaryExch(contract.primaryExchange)
        listed.currency(contract.currency)
        socket.reqHistoricalData(reqId, listed, "", "1 Y", "1 day", "TRADES", 1, 1, false, emptyList())
        return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
    }

    override suspend fun placeOrders(orders: List<OrderIntent>) {
        if (orders.isEmpty()) return
        suspendCoroutine { continuation ->
            thread(isDaemon = true, name = "ib-client-orders") {
                continuation.resumeWith(runCatching { sendOrders(orders) })
            }
        }
    }

    override suspend fun positions(): List<AccountPosition> =
        suspendCoroutine { continuation ->
            thread(isDaemon = true, name = "ib-client-positions") {
                continuation.resumeWith(runCatching { requestPositions() })
            }
        }

    private fun requestPositions(): List<AccountPosition> {
        if (!connect()) error("The account positions could not be read.")
        val future = CompletableFuture<List<AccountPosition>>()
        positionRows.clear()
        positionRequest.set(future)
        socket.reqPositions()
        return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
    }

    private fun sendOrders(orders: List<OrderIntent>) {
        if (!connect()) error("gateway is not connected")
        orders.forEach { intent ->
            val contract = Contract()
            contract.symbol(intent.symbol)
            contract.secType("STK")
            contract.exchange(intent.exchange)
            contract.primaryExch(intent.primaryExchange)
            contract.currency(intent.currency)
            contract.conid(intent.contractId.toInt())
            val order = Order()
            order.action(intent.action)
            order.orderType("MKT")
            order.totalQuantity(Decimal.get(intent.quantity.toLong()))
            order.tif("DAY")
            socket.placeOrder(reqIds.getAndIncrement(), contract, order)
        }
    }

    private fun requestRule(ruleId: Int?): List<PriceBand> {
        if (ruleId == null) return emptyList()
        val future = CompletableFuture<List<PriceBand>>()
        rules[ruleId] = future
        socket.reqMarketRule(ruleId)
        return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
    }

    private fun toRaw(details: ContractDetails): RawListing? {
        val contract = details.contract()
        val currency = contract.currency().orEmpty()
        val exchange = contract.exchange().orEmpty()
        val primary = contract.primaryExch().orEmpty().ifBlank { exchange }
        val session = sessionOf(primary, exchange, currency) ?: return null
        val company = details.longName().orEmpty().ifBlank { details.marketName().orEmpty() }
        val ruleId = details.marketRuleIds()?.substringBefore(",")?.toIntOrNull()
        return RawListing(
            listing = InstrumentListing(
                symbol = contract.symbol().orEmpty(),
                companyName = company,
                exchange = exchange,
                primaryExchange = primary,
                currency = currency,
                contractId = contract.conid().toLong(),
                session = session,
                venueLine = "$primary · $currency",
                minimumSize = whole(details.minSize()),
                sizeStep = whole(details.sizeIncrement()),
                minimumTick = details.minTick(),
                priceBands = emptyList(),
                securityType = contract.getSecType().orEmpty().ifBlank { "STK" },
            ),
            ruleId = ruleId,
        )
    }

    private fun sessionOf(primary: String, exchange: String, currency: String): String? {
        val venue = "${primary.uppercase()} ${exchange.uppercase()}"
        val code = currency.uppercase()
        return when {
            "SEHK" in venue || code == "HKD" -> "HK"
            "LSE" in venue || "IOB" in venue || "CHIX" in venue || code == "GBP" -> "EUR"
            code == "USD" -> "US"
            else -> null
        }
    }

    private fun sessionDate(raw: String): String {
        val day = raw.take(8)
        if (day.length < 8 || day.any { !it.isDigit() }) return raw
        return "${day.substring(0, 4)}-${day.substring(4, 6)}-${day.substring(6, 8)}"
    }

    private fun whole(value: Decimal?): Int {
        val text = value?.toString()?.trim().orEmpty()
        return text.toDoubleOrNull()?.toInt()?.takeIf { it > 0 } ?: 1
    }

    private inner class Wrapper : DefaultEWrapper() {
        override fun nextValidId(orderId: Int) {
            ready.complete(true)
        }

        override fun contractDetails(reqId: Int, contractDetails: ContractDetails) {
            received.computeIfAbsent(reqId) { mutableListOf() }.add(contractDetails)
        }

        override fun contractDetailsEnd(reqId: Int) {
            val found = received.remove(reqId).orEmpty()
            details.remove(reqId)?.complete(found)
        }

        override fun marketRule(marketRuleId: Int, priceIncrements: Array<out PriceIncrement>) {
            val bands = priceIncrements.map { PriceBand(it.lowEdge(), it.increment()) }
            rules.remove(marketRuleId)?.complete(bands)
        }

        override fun historicalData(reqId: Int, bar: Bar) {
            priceBars[reqId]?.add(
                DailyPrice(
                    date = sessionDate(bar.time().orEmpty()),
                    open = bar.open(),
                    high = bar.high(),
                    low = bar.low(),
                    close = bar.close(),
                    volume = if (bar.volume().isValid()) bar.volume().longValue() else 0L,
                ),
            )
        }

        override fun historicalDataEnd(reqId: Int, startDateStr: String?, endDateStr: String?) {
            val found = priceBars.remove(reqId).orEmpty()
            priceRequests.remove(reqId)?.complete(found.toList())
        }

        override fun position(account: String?, contract: com.ib.client.Contract?, pos: Decimal?, avgCost: Double) {
            val symbol = contract?.symbol().orEmpty()
            val quantity = pos?.toString()?.toDoubleOrNull() ?: return
            if (symbol.isBlank() || quantity <= 0.0) return
            positionRows.add(AccountPosition(symbol, quantity, avgCost))
        }

        override fun positionEnd() {
            val found = positionRows.toList()
            positionRequest.getAndSet(null)?.complete(found)
        }

        override fun error(id: Int, errorTime: Long, errorCode: Int, errorMsg: String?, advancedOrderRejectJson: String?) {
            if (id < 0) return
            details.remove(id)?.complete(emptyList())
            priceBars.remove(id)
            priceRequests.remove(id)?.complete(emptyList())
        }
    }

    private data class RawListing(val listing: InstrumentListing, val ruleId: Int?)

    private companion object {
        const val CLIENT_ID = 1
        const val CONNECT_TIMEOUT_MS = 2_000
        const val TIMEOUT_SECONDS = 3L
        val SUPPORTED = setOf("US", "EUR", "HK")
    }
}
