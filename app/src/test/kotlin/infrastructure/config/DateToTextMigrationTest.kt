package infrastructure.config

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.sql.DriverManager
import java.time.LocalDateTime
import java.time.ZoneId

class DateToTextMigrationTest {

    @TempDir
    lateinit var tmp: Path

    @Test
    fun `converts epoch millis to local date text and keeps nulls and text`() {
        val url = "jdbc:sqlite:${tmp.resolve("test.db")}"
        migrate(url, target = "3")
        val millis = LocalDateTime.of(2026, 12, 7, 21, 31).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        execute(url, "INSERT INTO tbl_transactions (date, original_due_date, balance, type) VALUES ($millis, NULL, 1, 'GAIN')")
        execute(url, "INSERT INTO tbl_transactions (date, original_due_date, balance, type) VALUES ('2026-01-02 00:00:00', $millis, 1, 'GAIN')")

        migrate(url, target = "4")

        DriverManager.getConnection(url).use { connection ->
            val result = connection.createStatement()
                .executeQuery("SELECT date, original_due_date FROM tbl_transactions ORDER BY transaction_id")
            val rows = buildList { while (result.next()) add(result.getString(1) to result.getString(2)) }
            assertEquals(
                listOf("2026-12-07 21:31:00" to null, "2026-01-02 00:00:00" to "2026-12-07 21:31:00"),
                rows,
            )
        }
    }

    private fun migrate(url: String, target: String) {
        Flyway.configure().dataSource(url, null, null).target(target).load().migrate()
    }

    private fun execute(url: String, sql: String) {
        DriverManager.getConnection(url).use { it.createStatement().execute(sql) }
    }
}
