package application.userPreference.usecases

import domain.enums.DatabaseLocationError
import domain.enums.DatabaseRelocation
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class SetupDatabaseLocationUseCaseTest {

    @TempDir
    lateinit var tmp: Path

    private val defaultPath get() = tmp.resolve("home/.granawiz/database/granawiz.db").toString()

    @Test
    fun `default option stores the default path`() {
        val repo = FakeAppSettingsRepository(active = defaultPath, default = defaultPath)
        assertNull(SetupDatabaseLocationUseCase(repo).execute(null))
        assertEquals(defaultPath to DatabaseRelocation.NONE, repo.scheduled.single())
    }

    @Test
    fun `custom directory stores granawiz db inside it`() {
        val repo = FakeAppSettingsRepository(active = defaultPath, default = defaultPath)
        val dir = tmp.resolve("custom/folder")

        assertNull(SetupDatabaseLocationUseCase(repo).execute(dir.toString()))

        assertEquals(dir.resolve("granawiz.db").toString() to DatabaseRelocation.NONE, repo.scheduled.single())
    }

    @Test
    fun `blank custom directory is rejected`() {
        val repo = FakeAppSettingsRepository(active = defaultPath)
        assertEquals(DatabaseLocationError.EMPTY, SetupDatabaseLocationUseCase(repo).execute(" "))
        assertTrue(repo.scheduled.isEmpty())
    }

    @Test
    fun `a file instead of a directory is rejected`() {
        val repo = FakeAppSettingsRepository(active = defaultPath)
        val file = Files.createFile(tmp.resolve("file.txt"))
        assertEquals(DatabaseLocationError.NOT_A_DIRECTORY, SetupDatabaseLocationUseCase(repo).execute(file.toString()))
    }

    @Test
    fun `existing non sqlite granawiz db is rejected`() {
        val repo = FakeAppSettingsRepository(active = defaultPath)
        Files.writeString(tmp.resolve("granawiz.db"), "garbage")
        assertEquals(DatabaseLocationError.NOT_SQLITE_FILE, SetupDatabaseLocationUseCase(repo).execute(tmp.toString()))
    }

    @Test
    fun `existing sqlite granawiz db is reused`() {
        val repo = FakeAppSettingsRepository(active = defaultPath)
        Files.write(tmp.resolve("granawiz.db"), SQLITE_HEADER_BYTES)
        assertNull(SetupDatabaseLocationUseCase(repo).execute(tmp.toString()))
        assertEquals(tmp.resolve("granawiz.db").toString(), repo.scheduled.single().first)
    }
}

class SetupDatabaseLocationUseCaseExistingFileTest {

    @TempDir
    lateinit var tmp: Path

    private val repo by lazy { FakeAppSettingsRepository(active = tmp.resolve("default/granawiz.db").toString()) }
    private val useCase by lazy { SetupDatabaseLocationUseCase(repo) }

    @Test
    fun `existing sqlite file with any name is used`() {
        val file = tmp.resolve("banco.db")
        Files.write(file, SQLITE_HEADER_BYTES)

        assertNull(useCase.useExistingFile(file.toString()))

        assertEquals(file.toString() to DatabaseRelocation.NONE, repo.scheduled.single())
    }

    @Test
    fun `missing file is rejected`() {
        assertEquals(DatabaseLocationError.FILE_NOT_FOUND, useCase.useExistingFile(tmp.resolve("nope.db").toString()))
        assertTrue(repo.scheduled.isEmpty())
    }

    @Test
    fun `directory is rejected as not found`() {
        val dir = Files.createDirectories(tmp.resolve("folder.db"))
        assertEquals(DatabaseLocationError.FILE_NOT_FOUND, useCase.useExistingFile(dir.toString()))
    }

    @Test
    fun `non sqlite file is rejected`() {
        val file = tmp.resolve("notes.db")
        Files.writeString(file, "text")
        assertEquals(DatabaseLocationError.NOT_SQLITE_FILE, useCase.useExistingFile(file.toString()))
    }

    @Test
    fun `wrong extension and blank input are rejected`() {
        assertEquals(DatabaseLocationError.INVALID_EXTENSION, useCase.useExistingFile(tmp.resolve("data.sqlite").toString()))
        assertEquals(DatabaseLocationError.EMPTY, useCase.useExistingFile(" "))
    }
}
