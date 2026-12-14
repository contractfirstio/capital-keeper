package capitalkeeper

interface WatchList {
    fun symbols(): List<String>
    fun add(symbol: String)
}

expect fun openWatchList(): WatchList
