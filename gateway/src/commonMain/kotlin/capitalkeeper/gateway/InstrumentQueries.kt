package capitalkeeper.gateway

data class ContractQuery(
    val symbol: String,
    val exchange: String,
    val currency: String,
    val securityType: String = "STK",
)

object InstrumentQueries {
    fun forSymbol(raw: String): List<ContractQuery> {
        val trimmed = raw.trim()
        if (trimmed.length < 2) return emptyList()
        val symbol = normalize(trimmed)
        return if (isHongKong(trimmed)) {
            listOf(ContractQuery(symbol, "SEHK", "HKD"))
        } else {
            listOf(
                ContractQuery(symbol, "SMART", "USD"),
                ContractQuery(symbol, "SMART", "GBP"),
                ContractQuery(symbol, "CBOE", "USD", "IND"),
            )
        }
    }

    fun normalize(raw: String): String {
        val trimmed = raw.trim().uppercase().removeSuffix(".HK")
        if (trimmed.isNotEmpty() && trimmed.all { it.isDigit() }) {
            return trimmed.toLongOrNull()?.toString() ?: trimmed.trimStart('0').ifEmpty { trimmed }
        }
        return trimmed
    }

    fun isHongKong(raw: String): Boolean {
        val normalized = raw.trim().uppercase().removeSuffix(".HK")
        return normalized.isNotEmpty() && normalized.all { it.isDigit() }
    }
}
