package domain.enums

/** What to do with the current database file when the database location changes. */
enum class DatabaseRelocation {
    /** Move the current database to the new location on next startup. */
    MOVE,
    /** Copy the current database to the new location on next startup (the original is kept). */
    COPY,
    /** Leave the current database untouched: use an existing file or start with an empty one. */
    NONE,
}
