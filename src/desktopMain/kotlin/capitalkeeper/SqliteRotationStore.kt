package capitalkeeper

import capitalkeeper.gateway.DailyPrice
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

actual fun openRotationStore(): RotationStore {
    Class.forName("org.sqlite.JDBC")
    val path = System.getProperty("capitalkeeper.db")?.takeIf { it.isNotBlank() } ?: defaultRotationDatabasePath()
    File(path).parentFile?.mkdirs()
    return SqliteRotationStore(path)
}

private fun defaultRotationDatabasePath(): String {
    val directory = File(System.getProperty("user.home"), "Library/Application Support/Capital Keeper")
    return File(directory, "capital-keeper.db").absolutePath
}

private class SqliteRotationStore(private val path: String) : RotationStore {
    override fun config(): RotationConfig = use { connection ->
        ensure(connection)
        connection.prepareStatement(
            """
            SELECT trend_sessions, slope_sessions, momentum_sessions, stop_percent, target_percent, session_date, automated
            FROM rotation_config WHERE id = 1
            """.trimIndent(),
        ).use { statement ->
            statement.executeQuery().use { rows ->
                if (!rows.next()) return@use RotationConfig()
                RotationConfig(
                    trendSessions = rows.getInt("trend_sessions"),
                    slopeSessions = rows.getInt("slope_sessions"),
                    momentumSessions = rows.getInt("momentum_sessions"),
                    stopPercent = rows.getInt("stop_percent"),
                    targetPercent = rows.getInt("target_percent"),
                    session = rows.getString("session_date").orEmpty(),
                    automated = rows.getInt("automated") == 1,
                )
            }
        }
    }

    override fun saveConfig(config: RotationConfig) {
        use { connection ->
            ensure(connection)
            connection.prepareStatement(
                """
                INSERT INTO rotation_config (
                    id, trend_sessions, slope_sessions, momentum_sessions, stop_percent, target_percent, session_date, automated
                ) VALUES (1, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    trend_sessions = excluded.trend_sessions,
                    slope_sessions = excluded.slope_sessions,
                    momentum_sessions = excluded.momentum_sessions,
                    stop_percent = excluded.stop_percent,
                    target_percent = excluded.target_percent,
                    session_date = excluded.session_date,
                    automated = excluded.automated
                """.trimIndent(),
            ).use { statement ->
                statement.setInt(1, config.trendSessions)
                statement.setInt(2, config.slopeSessions)
                statement.setInt(3, config.momentumSessions)
                statement.setInt(4, config.stopPercent)
                statement.setInt(5, config.targetPercent)
                statement.setString(6, config.session)
                statement.setInt(7, if (config.automated) 1 else 0)
                statement.executeUpdate()
            }
        }
    }

    override fun book(): List<HeldPosition> = use { connection ->
        ensure(connection)
        connection.prepareStatement(
            """
            SELECT symbol, weight_percent, entry_price, stop_price, target_price
            FROM rotation_position
            ORDER BY symbol
            """.trimIndent(),
        ).use { statement ->
            statement.executeQuery().use { rows ->
                buildList {
                    while (rows.next()) {
                        add(
                            HeldPosition(
                                symbol = rows.getString("symbol"),
                                weightPercent = rows.getInt("weight_percent"),
                                entry = rows.getDouble("entry_price"),
                                stop = rows.getDouble("stop_price"),
                                target = rows.getDouble("target_price"),
                            ),
                        )
                    }
                }
            }
        }
    }

    override fun saveBook(positions: List<HeldPosition>) {
        use { connection ->
            ensure(connection)
            connection.autoCommit = false
            try {
                connection.createStatement().use { it.executeUpdate("DELETE FROM rotation_position") }
                connection.prepareStatement(
                    """
                    INSERT INTO rotation_position (symbol, weight_percent, entry_price, stop_price, target_price)
                    VALUES (?, ?, ?, ?, ?)
                    """.trimIndent(),
                ).use { statement ->
                    positions.forEach { position ->
                        statement.setString(1, position.symbol)
                        statement.setInt(2, position.weightPercent)
                        statement.setDouble(3, position.entry)
                        statement.setDouble(4, position.stop)
                        statement.setDouble(5, position.target)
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

    override fun replacePrices(symbol: String, prices: List<DailyPrice>) {
        if (prices.isEmpty()) return
        use { connection ->
            ensure(connection)
            connection.autoCommit = false
            try {
                connection.prepareStatement("DELETE FROM rotation_price WHERE symbol = ?").use { statement ->
                    statement.setString(1, symbol)
                    statement.executeUpdate()
                }
                connection.prepareStatement(
                    """
                    INSERT INTO rotation_price (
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

    override fun prices(): Map<String, List<DailyPrice>> = use { connection ->
        ensure(connection)
        connection.prepareStatement(
            """
            SELECT symbol, session_date, open_price, high_price, low_price, close_price, volume
            FROM rotation_price
            ORDER BY symbol, session_date
            """.trimIndent(),
        ).use { statement ->
            statement.executeQuery().use { rows ->
                val grouped = linkedMapOf<String, MutableList<DailyPrice>>()
                while (rows.next()) {
                    val symbol = rows.getString("symbol")
                    grouped.getOrPut(symbol) { mutableListOf() }.add(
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
                grouped
            }
        }
    }

    private fun ensure(connection: Connection) {
        connection.createStatement().use { statement ->
            statement.executeUpdate(
                """
                CREATE TABLE IF NOT EXISTS rotation_config (
                    id INTEGER PRIMARY KEY CHECK (id = 1),
                    trend_sessions INTEGER NOT NULL,
                    slope_sessions INTEGER NOT NULL,
                    momentum_sessions INTEGER NOT NULL,
                    stop_percent INTEGER NOT NULL,
                    target_percent INTEGER NOT NULL,
                    session_date TEXT NOT NULL,
                    automated INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            statement.executeUpdate(
                """
                CREATE TABLE IF NOT EXISTS rotation_position (
                    symbol TEXT PRIMARY KEY,
                    weight_percent INTEGER NOT NULL,
                    entry_price REAL NOT NULL,
                    stop_price REAL NOT NULL,
                    target_price REAL NOT NULL
                )
                """.trimIndent(),
            )
            statement.executeUpdate(
                """
                CREATE TABLE IF NOT EXISTS rotation_price (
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
