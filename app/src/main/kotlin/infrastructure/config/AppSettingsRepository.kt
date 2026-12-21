package infrastructure.config

import domain.contracts.IAppSettingsRepository
import domain.enums.DatabaseRelocation
import java.nio.file.Files
import java.nio.file.Path

class AppSettingsRepository(
    private val settings: AppSettingsFile = AppConfig.settings,
    private val activePath: () -> String = { AppConfig.dbAbsolutePath },
) : IAppSettingsRepository {

    override fun activeDatabasePath(): String = activePath()

    override fun configuredDatabasePath(): String = (settings.databasePath() ?: settings.defaultDbPath).toString()

    override fun defaultDatabasePath(): String = settings.defaultDbPath.toString()

    override fun scheduleDatabaseChange(newPath: String, relocation: DatabaseRelocation) {
        val pending = when (relocation) {
            DatabaseRelocation.MOVE, DatabaseRelocation.COPY -> PendingRelocation(relocation, Path.of(activeDatabasePath()))
            DatabaseRelocation.NONE -> null
        }
        // A missing target with NONE means "start with an empty database": the user asked for its creation.
        val allowCreate = relocation == DatabaseRelocation.NONE && !Files.exists(Path.of(newPath))
        settings.writeDatabasePath(Path.of(newPath), pending, allowCreate)
    }
}
