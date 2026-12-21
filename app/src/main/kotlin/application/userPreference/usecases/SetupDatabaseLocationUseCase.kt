package application.userPreference.usecases

import domain.contracts.IAppSettingsRepository
import domain.enums.DatabaseLocationError
import domain.enums.DatabaseRelocation
import java.nio.file.Files

/** First run: stores the database location (default location, a directory for a new database, or an existing file). */
class SetupDatabaseLocationUseCase(private val appSettings: IAppSettingsRepository) {

    fun defaultPath(): String = appSettings.defaultDatabasePath()

    /**
     * @param directory null to use the default location; otherwise the directory that will hold `granawiz.db`.
     * @return null on success, or the validation error.
     */
    fun execute(directory: String?): DatabaseLocationError? {
        if (directory == null) {
            appSettings.scheduleDatabaseChange(appSettings.defaultDatabasePath(), DatabaseRelocation.NONE)
            return null
        }
        if (directory.isBlank()) return DatabaseLocationError.EMPTY
        val dir = DatabaseFileChecks.normalize(directory)
        if (Files.exists(dir) && !Files.isDirectory(dir)) return DatabaseLocationError.NOT_A_DIRECTORY
        if (!DatabaseFileChecks.isWritableDirectory(dir)) return DatabaseLocationError.NOT_WRITABLE
        val target = dir.resolve(DB_FILE_NAME)
        // Reinstall pointing to a folder that already holds a database: reuse it.
        if (Files.exists(target) && !DatabaseFileChecks.isSqliteFile(target)) return DatabaseLocationError.NOT_SQLITE_FILE
        appSettings.scheduleDatabaseChange(target.toString(), DatabaseRelocation.NONE)
        return null
    }

    /**
     * Uses an existing database file, whatever its name (e.g. a renamed or backed-up `banco.db`).
     * @return null on success, or the validation error.
     */
    fun useExistingFile(path: String): DatabaseLocationError? {
        if (path.isBlank()) return DatabaseLocationError.EMPTY
        val file = DatabaseFileChecks.normalize(path)
        if (!file.fileName.toString().lowercase().endsWith(".db")) return DatabaseLocationError.INVALID_EXTENSION
        if (!Files.isRegularFile(file)) return DatabaseLocationError.FILE_NOT_FOUND
        if (!DatabaseFileChecks.isSqliteFile(file)) return DatabaseLocationError.NOT_SQLITE_FILE
        // SQLite writes its journal next to the database, so the folder must be writable too.
        if (!Files.isWritable(file) || !DatabaseFileChecks.isWritableDirectory(file.parent)) return DatabaseLocationError.NOT_WRITABLE
        appSettings.scheduleDatabaseChange(file.toString(), DatabaseRelocation.NONE)
        return null
    }

    companion object {
        const val DB_FILE_NAME = "granawiz.db"
    }
}
