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
    override fun symbols(): List<String> = use { connection ->
        ensure(connection)
        connection.prepareStatement("SELECT symbol FROM symbol ORDER BY symbol").use { statement ->
            statement.executeQuery().use { rows ->
                buildList {
                    while (rows.next()) {
                        add(rows.getString(1))
                    }
                }
            }
        }
    }

    override fun add(symbol: String) {
        use { connection ->
            ensure(connection)
            connection.prepareStatement("INSERT INTO symbol (symbol) VALUES (?)").use { statement ->
                statement.setString(1, symbol)
                statement.executeUpdate()
            }
        }
    }

    private fun ensure(connection: Connection) {
        connection.createStatement().use { statement ->
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS symbol (symbol TEXT NOT NULL PRIMARY KEY)"
            )
        }
    }

    private fun <T> use(block: (Connection) -> T): T =
        DriverManager.getConnection("jdbc:sqlite:$path").use(block)
}
