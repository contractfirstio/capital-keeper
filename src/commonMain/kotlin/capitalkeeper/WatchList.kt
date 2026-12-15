package capitalkeeper

data class WatchSymbol(
    val symbol: String,
    val companyName: String,
    val venueLine: String,
    val session: String,
    val currency: String,
    val exchange: String,
    val primaryExchange: String,
    val contractId: Long,
    val minimumSize: Int,
    val sizeStep: Int,
    val minimumTick: Double,
    val priceBands: String,
)

interface WatchList {
    fun symbols(): List<WatchSymbol>
    fun add(symbol: WatchSymbol)
    fun remove(symbol: String)
}

expect fun openWatchList(): WatchList
