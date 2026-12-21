package infrastructure.config

import domain.enums.DatabaseRelocation
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class DatabaseLocationBootstrapTest {

    @TempDir
    lateinit var tmp: Path

    private val settings by lazy { AppSettingsFile(tmp.resolve(".granawiz")) }
    private val bootstrap by lazy { DatabaseLocationBootstrap(settings) }

    @Test
    fun `fresh install needs first run setup`() {
        assertTrue(bootstrap.needsFirstRunSetup())
    }

    @Test
    fun `existing default database skips setup and gets a parameter file`() {
        Files.createDirectories(settings.defaultDbPath.parent)
        Files.writeString(settings.defaultDbPath, "data")

        assertFalse(bootstrap.needsFirstRunSetup())
        bootstrap.ensureSettingsFile()

        assertTrue(settings.exists())
        assertEquals(settings.defaultDbPath, settings.databasePath())
    }

    @Test
    fun `parameter file present skips setup`() {
        settings.writeDatabasePath(tmp.resolve("x/custom.db"), null)
        assertFalse(bootstrap.needsFirstRunSetup())
    }

    @Test
    fun `prepare creates the target folder`() {
        val target = tmp.resolve("a/b/c.db")
        settings.writeDatabasePath(target, null, allowCreate = true)

        assertEquals(target, bootstrap.prepare())
        assertTrue(Files.isDirectory(target.parent))
    }

    @Test
    fun `pending move relocates database and side files then clears pending`() {
        val from = Files.createDirectories(tmp.resolve("old")).resolve("granawiz.db")
        Files.writeString(from, "main")
        Files.writeString(Path.of("$from-wal"), "wal")
        val target = tmp.resolve("new/granawiz.db")
        settings.writeDatabasePath(target, PendingRelocation(DatabaseRelocation.MOVE, from))

        bootstrap.prepare()

        assertEquals("main", Files.readString(target))
        assertEquals("wal", Files.readString(Path.of("$target-wal")))
        assertFalse(Files.exists(from))
        assertNull(settings.pending())
    }

    @Test
    fun `pending copy keeps the original`() {
        val from = Files.createDirectories(tmp.resolve("old")).resolve("granawiz.db")
        Files.writeString(from, "main")
        val target = tmp.resolve("new/granawiz.db")
        settings.writeDatabasePath(target, PendingRelocation(DatabaseRelocation.COPY, from))

        bootstrap.prepare()

        assertEquals("main", Files.readString(target))
        assertTrue(Files.exists(from))
        assertNull(settings.pending())
    }

    @Test
    fun `pending relocation never overwrites an existing target`() {
        val from = Files.createDirectories(tmp.resolve("old")).resolve("granawiz.db")
        Files.writeString(from, "old")
        val target = Files.createDirectories(tmp.resolve("new")).resolve("granawiz.db")
        Files.writeString(target, "existing")
        settings.writeDatabasePath(target, PendingRelocation(DatabaseRelocation.MOVE, from))

        bootstrap.prepare()

        assertEquals("existing", Files.readString(target))
        assertTrue(Files.exists(from))
    }

    @Test
    fun `unusable folder throws DatabaseLocationException`() {
        val blocker = Files.writeString(tmp.resolve("blocker"), "file")
        settings.writeDatabasePath(blocker.resolve("db/granawiz.db"), null, allowCreate = true)

        assertThrows<DatabaseLocationException> { bootstrap.prepare() }
    }

    @Test
    fun `writeDatabasePath without pending removes old pending keys`() {
        settings.writeDatabasePath(tmp.resolve("a.db"), PendingRelocation(DatabaseRelocation.COPY, tmp.resolve("b.db")))
        assertNotNull(settings.pending())

        settings.writeDatabasePath(tmp.resolve("a.db"), null)

        assertNull(settings.pending())
    }

    @Test
    fun `missing database that was not requested throws without creating folders`() {
        val target = tmp.resolve("cloud/GranaWiz/granawiz.db")
        settings.writeDatabasePath(target, null)

        val e = assertThrows<DatabaseNotFoundException> { bootstrap.prepare() }

        assertEquals(target.toString(), e.path)
        assertFalse(Files.exists(target.parent))
    }

    @Test
    fun `missing database is created when the user allowed it`() {
        val target = tmp.resolve("new/granawiz.db")
        settings.writeDatabasePath(target, null)
        settings.setAllowCreate(true)

        assertEquals(target, bootstrap.prepare())
        assertTrue(settings.allowCreate(), "flag stays until migrations succeed")

        settings.setAllowCreate(false)
        assertFalse(settings.allowCreate())
    }

    @Test
    fun `pending relocation whose source vanished reports the missing database`() {
        val target = tmp.resolve("new/granawiz.db")
        settings.writeDatabasePath(target, PendingRelocation(DatabaseRelocation.MOVE, tmp.resolve("gone.db")))

        assertThrows<DatabaseNotFoundException> { bootstrap.prepare() }
    }

    @Test
    fun `existing database never needs the flag`() {
        val target = Files.createDirectories(tmp.resolve("db")).resolve("granawiz.db")
        Files.writeString(target, "data")
        settings.writeDatabasePath(target, null)

        assertEquals(target, bootstrap.prepare())
    }
}
