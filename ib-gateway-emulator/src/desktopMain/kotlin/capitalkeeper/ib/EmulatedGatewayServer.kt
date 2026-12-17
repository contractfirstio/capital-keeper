package capitalkeeper.ib

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import kotlin.concurrent.thread

/**
 * Speaks the TWS string protocol at server version 199, below the protobuf
 * threshold, so the same IB client can connect here or to a live gateway.
 */
class EmulatedGatewayServer {
    private var serverSocket: ServerSocket? = null
    private val clients = Collections.synchronizedList(mutableListOf<Socket>())

    val url: String
        get() {
            val socket = serverSocket ?: error("emulator is not started")
            return "ib://127.0.0.1:${socket.localPort}"
        }

    fun start(port: Int = 0) {
        val listening = ServerSocket()
        listening.reuseAddress = true
        listening.bind(InetSocketAddress("127.0.0.1", port))
        serverSocket = listening
        thread(isDaemon = true, name = "ib-gateway-emulator-accept") {
            while (!listening.isClosed) {
                val client = try {
                    listening.accept()
                } catch (_: Exception) {
                    break
                }
                clients.add(client)
                thread(isDaemon = true, name = "ib-gateway-emulator") {
                    try {
                        serve(client)
                    } catch (_: EOFException) {
                    } catch (thrown: Exception) {
                        thrown.printStackTrace()
                    } finally {
                        clients.remove(client)
                        client.close()
                    }
                }
            }
        }
    }

    fun stop() {
        serverSocket?.close()
        serverSocket = null
        clients.toList().forEach { it.close() }
        clients.clear()
    }

    private fun serve(client: Socket) {
        client.tcpNoDelay = true
        val input = DataInputStream(client.getInputStream())
        val output = DataOutputStream(client.getOutputStream())
        readHandshake(input)
        writeFrame(output, listOf(SERVER_VERSION, "20260101 00:00:00"))
        while (true) {
            val fields = readFrame(input)
            when (fields.firstOrNull()) {
                START_API -> writeFrame(output, listOf(NEXT_VALID_ID, "1", "1"))
                REQ_CONTRACT_DATA -> answerContract(output, fields)
                REQ_MARKET_RULE -> answerRule(output, fields)
                REQ_HISTORICAL_DATA -> answerPrices(output, fields)
                REQ_POSITIONS -> answerPositions(output)
            }
        }
    }

    private fun answerContract(output: DataOutputStream, fields: List<String>) {
        val reqId = fields.getOrNull(2) ?: return
        val symbol = fields.getOrNull(4).orEmpty()
        val securityType = fields.getOrNull(5).orEmpty()
        val exchange = fields.getOrNull(10).orEmpty()
        val currency = fields.getOrNull(12).orEmpty()
        Catalog.match(symbol, securityType, exchange, currency).forEach { listing ->
            writeFrame(output, contractData(reqId, listing))
        }
        writeFrame(output, listOf(CONTRACT_DATA_END, "1", reqId))
    }

    private fun answerPrices(output: DataOutputStream, fields: List<String>) {
        val reqId = fields.getOrNull(1) ?: return
        val contractId = fields.getOrNull(2)?.toIntOrNull()
        val securityType = fields.getOrNull(4).orEmpty()
        val listing = contractId?.let(Catalog::findById)
        val bars = if (listing != null && listing.securityType.equals(securityType, ignoreCase = true)) {
            PriceCatalog.bars(listing.contractId)
        } else {
            emptyList()
        }
        writeFrame(
            output,
            buildList {
                add(HISTORICAL_DATA)
                add(reqId)
                add(bars.size.toString())
                bars.forEach { addAll(it.fields()) }
            },
        )
        writeFrame(
            output,
            listOf(
                HISTORICAL_DATA_END,
                reqId,
                bars.firstOrNull()?.date.orEmpty(),
                bars.lastOrNull()?.date.orEmpty(),
            ),
        )
    }

    private data class SessionBar(
        val date: String,
        val open: String,
        val high: String,
        val low: String,
        val close: String,
        val volume: String,
        val wap: String,
        val count: String,
    ) {
        fun fields(): List<String> = listOf(date, open, high, low, close, volume, wap, count)
    }

    private fun answerPositions(output: DataOutputStream) {
        accountPositions().forEach { (symbol, quantity, averageCost) ->
            val listing = Catalog.find(symbol) ?: return@forEach
            writeFrame(
                output,
                listOf(
                    POSITION,
                    "3",
                    "DU123456",
                    listing.contractId.toString(),
                    listing.symbol,
                    "STK",
                    "",
                    "0",
                    "",
                    "",
                    listing.exchange,
                    listing.currency,
                    listing.symbol,
                    listing.symbol,
                    quantity,
                    averageCost,
                ),
            )
        }
        writeFrame(output, listOf(POSITION_END, "1"))
    }

    private fun accountPositions(): List<Triple<String, String, String>> =
        System.getProperty(POSITIONS_PROPERTY).orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { token ->
                val parts = token.split(':')
                if (parts.size != 3) null else Triple(parts[0], parts[1], parts[2])
            }

    private fun answerRule(output: DataOutputStream, fields: List<String>) {
        val ruleId = fields.getOrNull(1)?.toIntOrNull() ?: return
        val tick = Catalog.tick(ruleId) ?: return
        writeFrame(
            output,
            listOf(MARKET_RULE, ruleId.toString(), "1", "0", tick),
        )
    }

    private fun contractData(reqId: String, listing: Listing): List<String> = listOf(
        CONTRACT_DATA,
        reqId,
        listing.symbol,
        listing.securityType,
        "",
        "",
        "0",
        "",
        listing.exchange,
        listing.currency,
        listing.symbol,
        listing.primaryExchange,
        listing.symbol,
        listing.contractId.toString(),
        listing.tick,
        "",
        "",
        listing.primaryExchange,
        "1",
        "0",
        listing.companyName,
        listing.primaryExchange,
        "",
        "",
        "",
        "",
        "",
        "",
        "",
        "",
        "0",
        "0",
        "0",
        "",
        "",
        listing.contractId.toString(),
        "",
        "",
        listing.minimum.toString(),
        listing.step.toString(),
        listing.step.toString(),
        "0",
    )

    private fun readHandshake(input: DataInputStream) {
        val magic = ByteArray(4)
        input.readFully(magic)
        val version = ByteArray(input.readInt())
        input.readFully(version)
    }

    private fun readFrame(input: DataInputStream): List<String> {
        val length = input.readInt()
        val body = ByteArray(length)
        input.readFully(body)
        return body.toString(Charsets.UTF_8).split('\u0000').dropLastWhile { it.isEmpty() }
    }

    private fun writeFrame(output: DataOutputStream, fields: List<String>) {
        val body = buildString {
            fields.forEach { append(it).append('\u0000') }
        }.toByteArray(Charsets.UTF_8)
        output.writeInt(body.size)
        output.write(body)
        output.flush()
    }

    private data class Listing(
        val symbol: String,
        val companyName: String,
        val exchange: String,
        val primaryExchange: String,
        val currency: String,
        val contractId: Int,
        val minimum: Int,
        val step: Int,
        val tick: String,
        val securityType: String,
    )

    private object Catalog {
        fun find(symbol: String): Listing? = listings.firstOrNull { it.symbol == symbol }

        fun findById(contractId: Int): Listing? = listings.firstOrNull { it.contractId == contractId }

        fun match(symbol: String, securityType: String, exchange: String, currency: String): List<Listing> =
            listings.filter {
                it.symbol == symbol &&
                    it.securityType.equals(securityType, ignoreCase = true) &&
                    it.exchange == exchange &&
                    it.currency == currency
            }

        fun tick(ruleId: Int): String? = listings.firstOrNull { it.contractId == ruleId }?.tick

        private val listings = listOf(
            stock("AAPL", "Apple Inc.", "NASDAQ", "USD", 1001, "0.01"),
            stock("AMD", "Advanced Micro Devices", "NASDAQ", "USD", 1002, "0.01"),
            stock("AMZN", "Amazon.com Inc.", "NASDAQ", "USD", 1003, "0.01"),
            stock("META", "Meta Platforms Inc.", "NASDAQ", "USD", 1004, "0.01"),
            stock("MSFT", "Microsoft Corp.", "NASDAQ", "USD", 1005, "0.01"),
            stock("NVDA", "NVIDIA Corp.", "NASDAQ", "USD", 1006, "0.01"),
            stock("QQQ", "Invesco QQQ Trust", "NASDAQ", "USD", 1007, "0.01"),
            stock("SPY", "SPDR S&P 500 ETF Trust", "ARCA", "USD", 1008, "0.01"),
            stock("TSLA", "Tesla Inc.", "NASDAQ", "USD", 1009, "0.01"),
            stock("700", "Tencent Holdings Ltd.", "SEHK", "HKD", 1010, "0.20", exchange = "SEHK", minimum = 100, step = 100),
            stock("9988", "Alibaba Group Holding Ltd.", "SEHK", "HKD", 1011, "0.05", exchange = "SEHK", minimum = 100, step = 100),
            stock("NWG", "NatWest Group plc", "NYSE", "USD", 1012, "0.01"),
            stock("NWG", "NatWest Group PLC", "LSE", "GBP", 1013, "0.01"),
            stock("IWM", "iShares Russell 2000 ETF", "ARCA", "USD", 1101, "0.01"),
            stock("RSP", "Invesco S&P 500 Equal Weight ETF", "ARCA", "USD", 1102, "0.01"),
            stock("GLD", "SPDR Gold Shares", "ARCA", "USD", 1103, "0.01"),
            stock("TLT", "iShares 20+ Year Treasury Bond ETF", "ARCA", "USD", 1104, "0.01"),
            stock("UUP", "Invesco DB US Dollar Index Bullish Fund", "ARCA", "USD", 1105, "0.01"),
            stock("SH", "ProShares Short S&P 500", "ARCA", "USD", 1106, "0.01"),
            stock("PSQ", "ProShares Short QQQ", "ARCA", "USD", 1107, "0.01"),
            stock("BOXX", "Alpha Architect 1-3 Month Box ETF", "BATS", "USD", 1108, "0.01"),
            stock("DIA", "SPDR Dow Jones Industrial Average ETF Trust", "ARCA", "USD", 1109, "0.01"),
            stock("VIX", "CBOE Volatility Index", "CBOE", "USD", 1110, "0.01", exchange = "CBOE", securityType = "IND"),
            stock("DBA", "Invesco DB Agriculture Fund", "ARCA", "USD", 1111, "0.01"),
            stock("USO", "United States Oil Fund", "ARCA", "USD", 1112, "0.01"),
            stock("VOO", "Vanguard S&P 500 ETF", "ARCA", "USD", 1113, "0.01"),
            stock("IVV", "iShares Core S&P 500 ETF", "ARCA", "USD", 1114, "0.01"),
            stock("XLK", "Technology Select Sector SPDR Fund", "ARCA", "USD", 1115, "0.01"),
            stock("IAU", "iShares Gold Trust", "ARCA", "USD", 1116, "0.01"),
            stock("IEF", "iShares 7-10 Year Treasury Bond ETF", "ARCA", "USD", 1117, "0.01"),
            stock("USDU", "WisdomTree Bloomberg US Dollar Bullish Fund", "ARCA", "USD", 1118, "0.01"),
            stock("SGOV", "iShares 0-3 Month Treasury Bond ETF", "ARCA", "USD", 1119, "0.01"),
            stock("BIL", "SPDR Bloomberg 1-3 Month T-Bill ETF", "ARCA", "USD", 1120, "0.01"),
        )

        private fun stock(
            symbol: String,
            companyName: String,
            primaryExchange: String,
            currency: String,
            contractId: Int,
            tick: String,
            exchange: String = "SMART",
            minimum: Int = 1,
            step: Int = 1,
            securityType: String = "STK",
        ) = Listing(symbol, companyName, exchange, primaryExchange, currency, contractId, minimum, step, tick, securityType)
    }

    private object PriceCatalog {
        fun bars(contractId: Int): List<SessionBar> = loaded[contractId].orEmpty()

        private val loaded: Map<Int, List<SessionBar>> = load()

        private fun load(): Map<Int, List<SessionBar>> {
            val stream = PriceCatalog::class.java.getResourceAsStream("/capitalkeeper/daily-prices.csv")
                ?: error("daily price catalog is missing")
            val quoted = stream.bufferedReader().useLines { lines ->
                lines.drop(1)
                    .map { it.split(',') }
                    .filter { it.size == 7 }
                    .groupBy(
                        { it[0].toInt() },
                        { row ->
                            SessionBar(
                                date = row[1],
                                open = row[2],
                                high = row[3],
                                low = row[4],
                                close = row[5],
                                volume = row[6],
                                wap = row[5],
                                count = "0",
                            )
                        },
                    )
                    .mapValues { (_, series) -> series.sortedBy { it.date } }
            }
            val dates = quoted[1007].orEmpty().map { it.date }
            if (dates.isEmpty()) return quoted
            val last = dates.lastIndex
            return quoted + mapOf(
                1101 to compound(dates, listOf(179 to 1.0013, last to 1.00005)),
                1102 to compound(dates, listOf(last to 1.0008)),
                1103 to compound(dates, listOf(last to 1.00105)),
                1104 to compound(dates, listOf(last to 0.9990)),
                1105 to flat(dates, 25.0),
                1106 to compound(dates, listOf(189 to 1.0, last to 1.0022)),
                1107 to compound(dates, listOf(last to 0.9992)),
                1108 to flat(dates, 91.50),
                1109 to compound(dates, listOf(last to 1.0006)),
                1110 to vix(dates),
                1111 to compound(dates, listOf(last to 1.0003)),
                1112 to compound(dates, listOf(last to 1.0002)),
                1113 to compound(dates, listOf(last to 1.0012)),
                1114 to flat(dates, 100.0),
                1115 to flat(dates, 100.0),
                1116 to flat(dates, 100.0),
                1117 to flat(dates, 100.0),
                1118 to flat(dates, 25.0),
                1119 to flat(dates, 100.0),
                1120 to flat(dates, 91.50),
            )
        }

        private fun compound(dates: List<String>, steps: List<Pair<Int, Double>>, start: Double = 100.0): List<SessionBar> {
            var price = start
            return dates.mapIndexed { index, date ->
                var daily = steps.last().second
                for ((until, rate) in steps) {
                    if (index <= until) {
                        daily = rate
                        break
                    }
                }
                price *= daily
                bar(date, price)
            }
        }

        private fun flat(dates: List<String>, price: Double): List<SessionBar> =
            dates.map { date -> bar(date, price) }

        private fun vix(dates: List<String>): List<SessionBar> {
            var price = 16.0
            return dates.mapIndexed { index, date ->
                if (index > 210) price *= 1.014
                bar(date, price)
            }
        }

        private fun bar(date: String, close: Double): SessionBar {
            val text = java.lang.Double.toString(close)
            return SessionBar(date, text, text, text, text, "1000000", text, "0")
        }
    }

    private companion object {
        const val SERVER_VERSION = "199"
        const val START_API = "71"
        const val NEXT_VALID_ID = "9"
        const val REQ_CONTRACT_DATA = "9"
        const val CONTRACT_DATA = "10"
        const val CONTRACT_DATA_END = "52"
        const val REQ_MARKET_RULE = "91"
        const val MARKET_RULE = "93"
        const val REQ_HISTORICAL_DATA = "20"
        const val HISTORICAL_DATA = "17"
        const val HISTORICAL_DATA_END = "108"
        const val REQ_POSITIONS = "61"
        const val POSITION = "61"
        const val POSITION_END = "62"
        const val POSITIONS_PROPERTY = "capitalkeeper.positions"
    }
}

fun main(args: Array<String>) {
    val port = args.firstOrNull()?.toIntOrNull() ?: error("Usage: EmulatedGatewayServer <port>")
    val server = EmulatedGatewayServer()
    server.start(port)
    println(server.url)
    Runtime.getRuntime().addShutdownHook(Thread { server.stop() })
    Thread.currentThread().join()
}
