package capitalkeeper.ib

import capitalkeeper.gateway.ContractQuery
import capitalkeeper.gateway.Gateway
import capitalkeeper.gateway.InstrumentListing
import capitalkeeper.gateway.InstrumentQueries
import capitalkeeper.gateway.PriceBand
import com.ib.client.Contract
import com.ib.client.ContractDetails
import com.ib.client.Decimal
import com.ib.client.DefaultEWrapper
import com.ib.client.EClientSocket
import com.ib.client.EJavaSignal
import com.ib.client.EReader
import com.ib.client.PriceIncrement
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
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
    private val ready = CompletableFuture<Boolean>()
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
        contract.secType("STK")
        contract.exchange(query.exchange)
        contract.currency(query.currency)
        socket.reqContractDetails(reqId, contract)
        return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).mapNotNull(::toRaw)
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

        override fun error(id: Int, errorTime: Long, errorCode: Int, errorMsg: String?, advancedOrderRejectJson: String?) {
            if (id < 0) return
            details.remove(id)?.complete(emptyList())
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
