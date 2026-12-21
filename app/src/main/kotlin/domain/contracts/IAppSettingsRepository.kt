package domain.contracts

import domain.enums.DatabaseRelocation

/** Settings that live outside the database (the database itself must be located before it is opened). */
interface IAppSettingsRepository {
    /** Database file used by the running session. */
    fun activeDatabasePath(): String

    /** Database file configured for the next startup (differs from [activeDatabasePath] while a change is pending). */
    fun configuredDatabasePath(): String

    /** Database file used when the user keeps the default location. */
    fun defaultDatabasePath(): String

    /**
     * Saves [newPath] as the database location for the next startup. With [DatabaseRelocation.MOVE] or
     * [DatabaseRelocation.COPY] the active database file is moved/copied there before it is opened.
     */
    fun scheduleDatabaseChange(newPath: String, relocation: DatabaseRelocation)
}
