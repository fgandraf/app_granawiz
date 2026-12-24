package application.userPreference.usecases

import domain.enums.DatabaseLocationError
import domain.enums.DatabaseRelocation
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class ChangeDatabaseLocationUseCaseTest {

    @TempDir
    lateinit var tmp: Path

    private fun setup(): Pair<FakeAppSettingsRepository, ChangeDatabaseLocationUseCase> {
        val active = tmp.resolve("current/granawiz.db").toString()
        Files.createDirectories(tmp.resolve("current"))
        Files.write(tmp.resolve("current/granawiz.db"), SQLITE_HEADER_BYTES)
        val repo = FakeAppSettingsRepository(active = active)
        return repo to ChangeDatabaseLocationUseCase(repo)
    }

    private fun failure(result: ChangeDatabaseLocationResult) =
        (result as ChangeDatabaseLocationResult.Failure).error

    @Test
    fun `blank input is rejected`() {
        val (repo, useCase) = setup()
        assertEquals(DatabaseLocationError.EMPTY, failure(useCase.execute("  ")))
        assertTrue(repo.scheduled.isEmpty())
    }

    @Test
    fun `file without db extension is rejected`() {
        val (_, useCase) = setup()
        val result = useCase.execute(tmp.resolve("data.sqlite").toString())
        assertEquals(DatabaseLocationError.INVALID_EXTENSION, failure(result))
    }

    @Test
    fun `same path as active database is rejected`() {
        val (repo, useCase) = setup()
        assertEquals(DatabaseLocationError.SAME_PATH, failure(useCase.execute(repo.active)))
    }

    @Test
    fun `going back to active database cancels pending change without restart`() {
        val (repo, useCase) = setup()
        repo.configured = tmp.resolve("other/x.db").toString()

        val result = useCase.execute(repo.active) as ChangeDatabaseLocationResult.Success

        assertFalse(result.requiresRestart)
        assertEquals(repo.active to DatabaseRelocation.NONE, repo.scheduled.single())
    }

    @Test
    fun `read-only folder is rejected`() {
        val (_, useCase) = setup()
        val readOnly = Files.createDirectories(tmp.resolve("ro"))
        val target = Files.write(readOnly.resolve("a.db"), SQLITE_HEADER_BYTES)
        readOnly.toFile().setWritable(false)
        try {
            if (Files.isWritable(readOnly)) return // running as root: permission cannot be enforced
            assertEquals(DatabaseLocationError.NOT_WRITABLE, failure(useCase.execute(target.toString())))
        } finally {
            readOnly.toFile().setWritable(true)
        }
    }

    @Test
    fun `existing file that is not sqlite is rejected`() {
        val (_, useCase) = setup()
        val target = tmp.resolve("notes.db")
        Files.writeString(target, "hello")
        assertEquals(DatabaseLocationError.NOT_SQLITE_FILE, failure(useCase.execute(target.toString())))
    }

    @Test
    fun `existing sqlite file is used without relocation`() {
        val (repo, useCase) = setup()
        val target = tmp.resolve("existing.db")
        Files.write(target, SQLITE_HEADER_BYTES)

        val result = useCase.execute(target.toString()) as ChangeDatabaseLocationResult.Success

        assertTrue(result.requiresRestart)
        assertEquals(target.toString() to DatabaseRelocation.NONE, repo.scheduled.single())
    }

    @Test
    fun `missing file is rejected`() {
        val (repo, useCase) = setup()
        val target = tmp.resolve("new/sub/granawiz.db")

        assertEquals(DatabaseLocationError.FILE_NOT_FOUND, failure(useCase.execute(target.toString())))
        assertTrue(repo.scheduled.isEmpty())
        assertFalse(Files.exists(target.parent), "validation must not create folders")
    }
}
