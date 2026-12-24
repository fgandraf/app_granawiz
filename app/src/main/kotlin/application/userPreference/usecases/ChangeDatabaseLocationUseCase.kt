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

class ChangeDatabaseLocationUseCase(private val appSettings: IAppSettingsRepository) {

    fun normalize(raw: String): String? = raw.takeIf { it.isNotBlank() }?.let { DatabaseFileChecks.normalize(it).toString() }

    fun execute(raw: String): ChangeDatabaseLocationResult {
        validate(raw)?.let { return ChangeDatabaseLocationResult.Failure(it) }
        val target = DatabaseFileChecks.normalize(raw)
        val active = DatabaseFileChecks.normalize(appSettings.activeDatabasePath())
        val configured = DatabaseFileChecks.normalize(appSettings.configuredDatabasePath())

        if (target == active) {
            if (configured == active) return ChangeDatabaseLocationResult.Failure(DatabaseLocationError.SAME_PATH)
            appSettings.scheduleDatabaseChange(target.toString(), DatabaseRelocation.NONE)
            return ChangeDatabaseLocationResult.Success(target.toString(), requiresRestart = false)
        }

        appSettings.scheduleDatabaseChange(target.toString(), DatabaseRelocation.NONE)
        return ChangeDatabaseLocationResult.Success(target.toString(), requiresRestart = true)
    }

    fun validate(raw: String): DatabaseLocationError? {
        if (raw.isBlank()) return DatabaseLocationError.EMPTY
        val target = DatabaseFileChecks.normalize(raw)
        if (!target.fileName.toString().lowercase().endsWith(".db")) return DatabaseLocationError.INVALID_EXTENSION
        if (!Files.isRegularFile(target)) return DatabaseLocationError.FILE_NOT_FOUND
        if (!DatabaseFileChecks.isSqliteFile(target)) return DatabaseLocationError.NOT_SQLITE_FILE
        val parent = target.parent ?: return DatabaseLocationError.NOT_WRITABLE
        if (!Files.isWritable(target) || !DatabaseFileChecks.isWritableDirectory(parent)) return DatabaseLocationError.NOT_WRITABLE
        return null
    }
}
