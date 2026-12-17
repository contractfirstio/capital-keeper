package capitalkeeper

import capitalkeeper.gateway.DailyPrice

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
    val securityType: String = "STK",
    val dailyPriceCount: Int = 0,
    val lastClose: Double? = null,
)

interface WatchList {
    fun symbols(): List<WatchSymbol>
    fun add(symbol: WatchSymbol)
    fun remove(symbol: String)
    fun replacePrices(symbol: String, prices: List<DailyPrice>)
    fun prices(symbol: String): List<DailyPrice>
}

expect fun openWatchList(): WatchList
