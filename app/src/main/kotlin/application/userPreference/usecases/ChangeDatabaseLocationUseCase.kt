package application.userPreference.usecases

import domain.contracts.IAppSettingsRepository
import domain.enums.DatabaseLocationError
import domain.enums.DatabaseRelocation
import java.nio.file.Files

sealed interface ChangeDatabaseLocationResult {
    /** Saved; [requiresRestart] is false when the user went back to the database already in use. */
    data class Success(val path: String, val requiresRestart: Boolean) : ChangeDatabaseLocationResult
    data class Failure(val error: DatabaseLocationError) : ChangeDatabaseLocationResult
}

/** Changes the database file used from the next startup on (Settings screen). */
class ChangeDatabaseLocationUseCase(private val appSettings: IAppSettingsRepository) {

    /** Normalized target path, or null when the input is blank. */
    fun normalize(raw: String): String? = raw.takeIf { it.isNotBlank() }?.let { DatabaseFileChecks.normalize(it).toString() }

    fun targetExists(raw: String): Boolean = normalize(raw)?.let { Files.exists(java.nio.file.Path.of(it)) } ?: false

    fun execute(raw: String, relocation: DatabaseRelocation): ChangeDatabaseLocationResult {
        validate(raw)?.let { return ChangeDatabaseLocationResult.Failure(it) }
        val target = DatabaseFileChecks.normalize(raw)
        val active = DatabaseFileChecks.normalize(appSettings.activeDatabasePath())
        val configured = DatabaseFileChecks.normalize(appSettings.configuredDatabasePath())

        if (target == active) {
            if (configured == active) return ChangeDatabaseLocationResult.Failure(DatabaseLocationError.SAME_PATH)
            // Going back to the database in use cancels the pending change.
            appSettings.scheduleDatabaseChange(target.toString(), DatabaseRelocation.NONE)
            return ChangeDatabaseLocationResult.Success(target.toString(), requiresRestart = false)
        }

        // An existing file is simply used; nothing is moved or copied over it.
        val effective = if (Files.exists(target)) DatabaseRelocation.NONE else relocation
        appSettings.scheduleDatabaseChange(target.toString(), effective)
        return ChangeDatabaseLocationResult.Success(target.toString(), requiresRestart = true)
    }

    fun validate(raw: String): DatabaseLocationError? {
        if (raw.isBlank()) return DatabaseLocationError.EMPTY
        val target = DatabaseFileChecks.normalize(raw)
        if (!target.fileName.toString().lowercase().endsWith(".db")) return DatabaseLocationError.INVALID_EXTENSION
        if (Files.isDirectory(target)) return DatabaseLocationError.INVALID_EXTENSION
        val parent = target.parent ?: return DatabaseLocationError.NOT_WRITABLE
        if (!DatabaseFileChecks.isWritableDirectory(parent)) return DatabaseLocationError.NOT_WRITABLE
        if (Files.exists(target) && !DatabaseFileChecks.isSqliteFile(target)) return DatabaseLocationError.NOT_SQLITE_FILE
        return null
    }
}
