package infrastructure.config

import domain.enums.DatabaseRelocation
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class AppSettingsRepositoryTest {

    @TempDir
    lateinit var tmp: Path

    private val settings by lazy { AppSettingsFile(tmp.resolve(".granawiz")) }
    private val active by lazy { tmp.resolve("active/granawiz.db") }
    private val repo by lazy { AppSettingsRepository(settings) { active.toString() } }

    @Test
    fun `new empty database at a missing path is allowed to be created`() {
        repo.scheduleDatabaseChange(tmp.resolve("new/granawiz.db").toString(), DatabaseRelocation.NONE)
        assertTrue(settings.allowCreate())
    }

    @Test
    fun `pointing to an existing file does not allow creation`() {
        val existing = Files.writeString(tmp.resolve("banco.db"), "x")
        repo.scheduleDatabaseChange(existing.toString(), DatabaseRelocation.NONE)
        assertFalse(settings.allowCreate())
    }

    @Test
    fun `move and copy do not allow creation`() {
        for (relocation in listOf(DatabaseRelocation.MOVE, DatabaseRelocation.COPY)) {
            repo.scheduleDatabaseChange(tmp.resolve("new/granawiz.db").toString(), relocation)
            assertFalse(settings.allowCreate())
            assertEquals(active, settings.pending()?.from)
        }
    }
}
