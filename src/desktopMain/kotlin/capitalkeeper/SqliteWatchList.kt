package capitalkeeper

import java.io.File
import java.sql.Connection
import java.sql.DriverManager

actual fun openWatchList(): WatchList {
    Class.forName("org.sqlite.JDBC")
    val path = System.getProperty("capitalkeeper.db")?.takeIf { it.isNotBlank() } ?: defaultDatabasePath()
    File(path).parentFile?.mkdirs()
    return SqliteWatchList(path)
}

private fun defaultDatabasePath(): String {
    val directory = File(System.getProperty("user.home"), "Library/Application Support/Capital Keeper")
    return File(directory, "capital-keeper.db").absolutePath
}

private class SqliteWatchList(private val path: String) : WatchList {
    override fun symbols(): List<WatchSymbol> = use { connection ->
        ensure(connection)
        connection.prepareStatement(
            """
            SELECT symbol, company_name, venue_line, session_name, currency, exchange,
                   primary_exchange, contract_id, minimum_size, size_step, minimum_tick, price_bands
            FROM symbol
            ORDER BY symbol
            """.trimIndent(),
        ).use { statement ->
            statement.executeQuery().use { rows ->
                buildList {
                    while (rows.next()) {
                        add(
                            WatchSymbol(
                                symbol = rows.getString("symbol"),
                                companyName = rows.getString("company_name").orEmpty(),
                                venueLine = rows.getString("venue_line").orEmpty(),
                                session = rows.getString("session_name").orEmpty(),
                                currency = rows.getString("currency").orEmpty(),
                                exchange = rows.getString("exchange").orEmpty(),
                                primaryExchange = rows.getString("primary_exchange").orEmpty(),
                                contractId = rows.getLong("contract_id"),
                                minimumSize = rows.getInt("minimum_size"),
                                sizeStep = rows.getInt("size_step"),
                                minimumTick = rows.getDouble("minimum_tick"),
                                priceBands = rows.getString("price_bands").orEmpty(),
                            ),
                        )
                    }
                }
            }
        }
    }

    override fun add(symbol: WatchSymbol) {
        use { connection ->
            ensure(connection)
            val exists = connection.prepareStatement("SELECT 1 FROM symbol WHERE symbol = ?").use { statement ->
                statement.setString(1, symbol.symbol)
                statement.executeQuery().use { it.next() }
            }
            if (exists) return@use
            connection.prepareStatement(
                """
                INSERT INTO symbol (
                    symbol, company_name, venue_line, session_name, currency, exchange,
                    primary_exchange, contract_id, minimum_size, size_step, minimum_tick, price_bands
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
            ).use { statement ->
                statement.setString(1, symbol.symbol)
                statement.setString(2, symbol.companyName)
                statement.setString(3, symbol.venueLine)
                statement.setString(4, symbol.session)
                statement.setString(5, symbol.currency)
                statement.setString(6, symbol.exchange)
                statement.setString(7, symbol.primaryExchange)
                statement.setLong(8, symbol.contractId)
                statement.setInt(9, symbol.minimumSize)
                statement.setInt(10, symbol.sizeStep)
                statement.setDouble(11, symbol.minimumTick)
                statement.setString(12, symbol.priceBands)
                statement.executeUpdate()
            }
        }
    }

    override fun remove(symbol: String) {
        use { connection ->
            ensure(connection)
            connection.prepareStatement("DELETE FROM symbol WHERE symbol = ?").use { statement ->
                statement.setString(1, symbol)
                statement.executeUpdate()
            }
        }
    }

    private fun ensure(connection: Connection) {
        connection.createStatement().use { statement ->
            statement.executeUpdate(
                """
                CREATE TABLE IF NOT EXISTS symbol (
                    symbol TEXT NOT NULL PRIMARY KEY,
                    company_name TEXT,
                    venue_line TEXT,
                    session_name TEXT,
                    currency TEXT,
                    exchange TEXT,
                    primary_exchange TEXT,
                    contract_id INTEGER,
                    minimum_size INTEGER,
                    size_step INTEGER,
                    minimum_tick REAL,
                    price_bands TEXT
                )
                """.trimIndent(),
            )
        }
        val columns = connection.createStatement().use { statement ->
            statement.executeQuery("PRAGMA table_info(symbol)").use { rows ->
                buildSet {
                    while (rows.next()) add(rows.getString("name"))
                }
            }
        }
        val missing = listOf(
            "company_name" to "TEXT",
            "venue_line" to "TEXT",
            "session_name" to "TEXT",
            "currency" to "TEXT",
            "exchange" to "TEXT",
            "primary_exchange" to "TEXT",
            "contract_id" to "INTEGER",
            "minimum_size" to "INTEGER",
            "size_step" to "INTEGER",
            "minimum_tick" to "REAL",
            "price_bands" to "TEXT",
        )
        connection.createStatement().use { statement ->
            missing.filter { (name, _) -> name !in columns }.forEach { (name, type) ->
                statement.executeUpdate("ALTER TABLE symbol ADD COLUMN $name $type")
            }
        }
    }

    private fun <T> use(block: (Connection) -> T): T =
        DriverManager.getConnection("jdbc:sqlite:$path").use(block)
}
