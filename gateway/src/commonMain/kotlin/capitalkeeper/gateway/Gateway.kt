package capitalkeeper.gateway

data class PriceBand(
    val lowEdge: Double,
    val increment: Double,
)

data class InstrumentListing(
    val symbol: String,
    val companyName: String,
    val exchange: String,
    val primaryExchange: String,
    val currency: String,
    val contractId: Long,
    val session: String,
    val venueLine: String,
    val minimumSize: Int,
    val sizeStep: Int,
    val minimumTick: Double,
    val priceBands: List<PriceBand>,
)

data class ContractRef(
    val symbol: String,
    val exchange: String,
    val primaryExchange: String,
    val currency: String,
    val contractId: Long,
)

data class DailyPrice(
    val date: String,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Long,
)

interface Gateway {
    suspend fun resolve(symbol: String): List<InstrumentListing>

    suspend fun dailyPrices(contract: ContractRef): List<DailyPrice>
}
