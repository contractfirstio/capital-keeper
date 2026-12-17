package capitalkeeper

import capitalkeeper.gateway.DailyPrice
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
            SELECT s.symbol, s.company_name, s.venue_line, s.session_name, s.currency, s.exchange,
                   s.primary_exchange, s.contract_id, s.minimum_size, s.size_step, s.minimum_tick, s.price_bands,
                   s.security_type,
                   (SELECT COUNT(*) FROM price p WHERE p.symbol = s.symbol) AS daily_price_count,
                   (SELECT p.close_price FROM price p WHERE p.symbol = s.symbol ORDER BY p.session_date DESC LIMIT 1) AS last_close
            FROM symbol s
            ORDER BY s.symbol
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
                                securityType = rows.getString("security_type").orEmpty().ifBlank { "STK" },
                                dailyPriceCount = rows.getInt("daily_price_count"),
                                lastClose = rows.getDouble("last_close").takeUnless { rows.wasNull() },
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
                    primary_exchange, contract_id, minimum_size, size_step, minimum_tick, price_bands,
                    security_type
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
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
                statement.setString(13, symbol.securityType.ifBlank { "STK" })
                statement.executeUpdate()
            }
        }
    }

    override fun remove(symbol: String) {
        use { connection ->
            ensure(connection)
            connection.prepareStatement("DELETE FROM price WHERE symbol = ?").use { statement ->
                statement.setString(1, symbol)
                statement.executeUpdate()
            }
            connection.prepareStatement("DELETE FROM symbol WHERE symbol = ?").use { statement ->
                statement.setString(1, symbol)
                statement.executeUpdate()
            }
        }
    }

    override fun replacePrices(symbol: String, prices: List<DailyPrice>) {
        if (prices.isEmpty()) return
        use { connection ->
            ensure(connection)
            connection.autoCommit = false
            try {
                connection.prepareStatement("DELETE FROM price WHERE symbol = ?").use { statement ->
                    statement.setString(1, symbol)
                    statement.executeUpdate()
                }
                connection.prepareStatement(
                    """
                    INSERT INTO price (
                        symbol, session_date, open_price, high_price, low_price, close_price, volume
                    ) VALUES (?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                ).use { statement ->
                    prices.forEach { price ->
                        statement.setString(1, symbol)
                        statement.setString(2, price.date)
                        statement.setDouble(3, price.open)
                        statement.setDouble(4, price.high)
                        statement.setDouble(5, price.low)
                        statement.setDouble(6, price.close)
                        statement.setLong(7, price.volume)
                        statement.addBatch()
                    }
                    statement.executeBatch()
                }
                connection.commit()
            } catch (thrown: Exception) {
                connection.rollback()
                throw thrown
            }
        }
    }

    override fun prices(symbol: String): List<DailyPrice> = use { connection ->
        ensure(connection)
        connection.prepareStatement(
            """
            SELECT session_date, open_price, high_price, low_price, close_price, volume
            FROM price
            WHERE symbol = ?
            ORDER BY session_date
            """.trimIndent(),
        ).use { statement ->
            statement.setString(1, symbol)
            statement.executeQuery().use { rows ->
                buildList {
                    while (rows.next()) {
                        add(
                            DailyPrice(
                                date = rows.getString("session_date"),
                                open = rows.getDouble("open_price"),
                                high = rows.getDouble("high_price"),
                                low = rows.getDouble("low_price"),
                                close = rows.getDouble("close_price"),
                                volume = rows.getLong("volume"),
                            ),
                        )
                    }
                }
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
                    price_bands TEXT,
                    security_type TEXT NOT NULL DEFAULT 'STK'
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
            "security_type" to "TEXT NOT NULL DEFAULT 'STK'",
        )
        connection.createStatement().use { statement ->
            missing.filter { (name, _) -> name !in columns }.forEach { (name, type) ->
                statement.executeUpdate("ALTER TABLE symbol ADD COLUMN $name $type")
            }
            statement.executeUpdate(
                """
                CREATE TABLE IF NOT EXISTS price (
                    symbol TEXT NOT NULL,
                    session_date TEXT NOT NULL,
                    open_price REAL NOT NULL,
                    high_price REAL NOT NULL,
                    low_price REAL NOT NULL,
                    close_price REAL NOT NULL,
                    volume INTEGER NOT NULL,
                    PRIMARY KEY (symbol, session_date)
                )
                """.trimIndent(),
            )
        }
    }

    private fun <T> use(block: (Connection) -> T): T =
        DriverManager.getConnection("jdbc:sqlite:$path").use(block)
}
