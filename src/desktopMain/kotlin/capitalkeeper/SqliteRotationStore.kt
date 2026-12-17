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
            SELECT trend_sessions, slope_sessions, short_sessions, medium_sessions, momentum_sessions,
                   stop_percent, target_percent, slope_minimum_bps, trend_buffer_percent, consecutive_closes,
                   cooldown_sessions, cash_hurdle_percent, vix_elevated, vol_floor_bps, session_date, automated
            FROM rotation_config WHERE id = 1
            """.trimIndent(),
        ).use { statement ->
            statement.executeQuery().use { rows ->
                if (!rows.next()) return@use RotationConfig()
                RotationConfig(
                    trendSessions = rows.getInt("trend_sessions"),
                    slopeSessions = rows.getInt("slope_sessions"),
                    shortSessions = rows.getInt("short_sessions"),
                    mediumSessions = rows.getInt("medium_sessions"),
                    momentumSessions = rows.getInt("momentum_sessions"),
                    stopPercent = rows.getInt("stop_percent"),
                    targetPercent = rows.getInt("target_percent"),
                    slopeMinimumBps = rows.getInt("slope_minimum_bps"),
                    trendBufferPercent = rows.getInt("trend_buffer_percent"),
                    consecutiveCloses = rows.getInt("consecutive_closes"),
                    cooldownSessions = rows.getInt("cooldown_sessions"),
                    cashHurdlePercent = rows.getInt("cash_hurdle_percent"),
                    vixElevated = rows.getInt("vix_elevated"),
                    volFloorBps = rows.getInt("vol_floor_bps"),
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
                    id, trend_sessions, slope_sessions, short_sessions, medium_sessions, momentum_sessions,
                    stop_percent, target_percent, slope_minimum_bps, trend_buffer_percent, consecutive_closes,
                    cooldown_sessions, cash_hurdle_percent, vix_elevated, vol_floor_bps, session_date, automated
                ) VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    trend_sessions = excluded.trend_sessions,
                    slope_sessions = excluded.slope_sessions,
                    short_sessions = excluded.short_sessions,
                    medium_sessions = excluded.medium_sessions,
                    momentum_sessions = excluded.momentum_sessions,
                    stop_percent = excluded.stop_percent,
                    target_percent = excluded.target_percent,
                    slope_minimum_bps = excluded.slope_minimum_bps,
                    trend_buffer_percent = excluded.trend_buffer_percent,
                    consecutive_closes = excluded.consecutive_closes,
                    cooldown_sessions = excluded.cooldown_sessions,
                    cash_hurdle_percent = excluded.cash_hurdle_percent,
                    vix_elevated = excluded.vix_elevated,
                    vol_floor_bps = excluded.vol_floor_bps,
                    session_date = excluded.session_date,
                    automated = excluded.automated
                """.trimIndent(),
            ).use { statement ->
                statement.setInt(1, config.trendSessions)
                statement.setInt(2, config.slopeSessions)
                statement.setInt(3, config.shortSessions)
                statement.setInt(4, config.mediumSessions)
                statement.setInt(5, config.momentumSessions)
                statement.setInt(6, config.stopPercent)
                statement.setInt(7, config.targetPercent)
                statement.setInt(8, config.slopeMinimumBps)
                statement.setInt(9, config.trendBufferPercent)
                statement.setInt(10, config.consecutiveCloses)
                statement.setInt(11, config.cooldownSessions)
                statement.setInt(12, config.cashHurdlePercent)
                statement.setInt(13, config.vixElevated)
                statement.setInt(14, config.volFloorBps)
                statement.setString(15, config.session)
                statement.setInt(16, if (config.automated) 1 else 0)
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

    override fun exits(): List<ExitMark> = use { connection ->
        ensure(connection)
        connection.prepareStatement(
            """
            SELECT symbol, session_date
            FROM rotation_exit
            ORDER BY symbol
            """.trimIndent(),
        ).use { statement ->
            statement.executeQuery().use { rows ->
                buildList {
                    while (rows.next()) {
                        add(ExitMark(rows.getString("symbol"), rows.getString("session_date")))
                    }
                }
            }
        }
    }

    override fun saveExits(exits: List<ExitMark>) {
        use { connection ->
            ensure(connection)
            connection.autoCommit = false
            try {
                connection.createStatement().use { it.executeUpdate("DELETE FROM rotation_exit") }
                connection.prepareStatement(
                    "INSERT INTO rotation_exit (symbol, session_date) VALUES (?, ?)",
                ).use { statement ->
                    exits.forEach { mark ->
                        statement.setString(1, mark.symbol)
                        statement.setString(2, mark.session)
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
                    short_sessions INTEGER NOT NULL DEFAULT 20,
                    medium_sessions INTEGER NOT NULL DEFAULT 50,
                    momentum_sessions INTEGER NOT NULL,
                    stop_percent INTEGER NOT NULL,
                    target_percent INTEGER NOT NULL,
                    slope_minimum_bps INTEGER NOT NULL DEFAULT 20,
                    trend_buffer_percent INTEGER NOT NULL DEFAULT 1,
                    consecutive_closes INTEGER NOT NULL DEFAULT 5,
                    cooldown_sessions INTEGER NOT NULL DEFAULT 10,
                    cash_hurdle_percent INTEGER NOT NULL DEFAULT 0,
                    vix_elevated INTEGER NOT NULL DEFAULT 25,
                    vol_floor_bps INTEGER NOT NULL DEFAULT 50,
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
                CREATE TABLE IF NOT EXISTS rotation_exit (
                    symbol TEXT PRIMARY KEY,
                    session_date TEXT NOT NULL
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
        listOf(
            "short_sessions" to "INTEGER NOT NULL DEFAULT 20",
            "medium_sessions" to "INTEGER NOT NULL DEFAULT 50",
            "slope_minimum_bps" to "INTEGER NOT NULL DEFAULT 20",
            "trend_buffer_percent" to "INTEGER NOT NULL DEFAULT 1",
            "consecutive_closes" to "INTEGER NOT NULL DEFAULT 5",
            "cooldown_sessions" to "INTEGER NOT NULL DEFAULT 10",
            "cash_hurdle_percent" to "INTEGER NOT NULL DEFAULT 0",
            "vix_elevated" to "INTEGER NOT NULL DEFAULT 25",
            "vol_floor_bps" to "INTEGER NOT NULL DEFAULT 50",
        ).forEach { (column, type) -> addColumn(connection, "rotation_config", column, type) }
    }

    private fun addColumn(connection: Connection, table: String, column: String, type: String) {
        val present = connection.prepareStatement("PRAGMA table_info($table)").use { statement ->
            statement.executeQuery().use { rows ->
                buildList {
                    while (rows.next()) add(rows.getString("name"))
                }
            }
        }
        if (column in present) return
        connection.createStatement().use { it.executeUpdate("ALTER TABLE $table ADD COLUMN $column $type") }
    }

    private fun <T> use(block: (Connection) -> T): T =
        DriverManager.getConnection("jdbc:sqlite:$path").use(block)
}
