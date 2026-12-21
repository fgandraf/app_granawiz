package application.userPreference.usecases

import domain.contracts.IAppSettingsRepository
import domain.enums.DatabaseRelocation

class FakeAppSettingsRepository(
    var active: String,
    var configured: String = active,
    var default: String = active,
) : IAppSettingsRepository {
    val scheduled = mutableListOf<Pair<String, DatabaseRelocation>>()

    override fun activeDatabasePath() = active
    override fun configuredDatabasePath() = configured
    override fun defaultDatabasePath() = default
    override fun scheduleDatabaseChange(newPath: String, relocation: DatabaseRelocation) {
        scheduled += newPath to relocation
        configured = newPath
    }
}

internal val SQLITE_HEADER_BYTES = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII) + ByteArray(84)
