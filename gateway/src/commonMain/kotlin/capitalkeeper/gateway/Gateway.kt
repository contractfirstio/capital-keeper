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
    val securityType: String = "STK",
)

data class ContractRef(
    val symbol: String,
    val exchange: String,
    val primaryExchange: String,
    val currency: String,
    val contractId: Long,
    val securityType: String = "STK",
)

data class DailyPrice(
    val date: String,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Long,
)

data class AccountPosition(
    val symbol: String,
    val quantity: Double,
    val averageCost: Double,
)

data class OrderIntent(
    val symbol: String,
    val action: String,
    val quantity: Int,
    val exchange: String,
    val primaryExchange: String,
    val currency: String,
    val contractId: Long,
)

interface Gateway {
    suspend fun resolve(symbol: String): List<InstrumentListing>

    suspend fun dailyPrices(contract: ContractRef): List<DailyPrice>

    suspend fun placeOrders(orders: List<OrderIntent>)

    suspend fun positions(): List<AccountPosition>
}
