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

interface Gateway {
    suspend fun resolve(symbol: String): List<InstrumentListing>
}
