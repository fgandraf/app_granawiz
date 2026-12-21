package infrastructure.config

import domain.enums.DatabaseRelocation
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

class DatabaseLocationException(val path: String, cause: Throwable? = null) :
    RuntimeException("Database location is not accessible: $path", cause)

/**
 * The configured database file does not exist and the user did not ask for a new one (cloud folder not synced yet,
 * external drive unmounted, file moved or renamed). Creating it silently would show demo data instead of the user's.
 */
class DatabaseNotFoundException(val path: String) : RuntimeException("Database file not found: $path")

/** Resolves the database location on startup, before Flyway/Hibernate open any connection. */
class DatabaseLocationBootstrap(private val settings: AppSettingsFile) {

    /** First run: no parameter file and no database at the default location. */
    fun needsFirstRunSetup(): Boolean = !settings.exists() && !Files.exists(settings.defaultDbPath)

    /** Existing installations without a parameter file keep using the default database. */
    fun ensureSettingsFile() {
        if (!settings.exists()) settings.writeDatabasePath(settings.defaultDbPath, null)
    }

    /**
     * Creates the target directory and applies a pending move/copy.
     * @return the database file to open.
     * @throws DatabaseNotFoundException when the file is missing and was not requested as a new database.
     * @throws DatabaseLocationException when the location cannot be used.
     */
    fun prepare(): Path {
        val target = settings.databasePath() ?: settings.defaultDbPath
        val pending = settings.pending()
        val willRelocate = pending != null && pending.from != target && Files.exists(pending.from)
        // Checked before creating folders, so a missing mount point is not recreated on the local disk.
        if (!Files.exists(target) && !willRelocate && !settings.allowCreate()) {
            throw DatabaseNotFoundException(target.toString())
        }
        try {
            Files.createDirectories(target.parent)
        } catch (e: IOException) {
            throw DatabaseLocationException(target.toString(), e)
        }
        if (!Files.isWritable(target.parent)) throw DatabaseLocationException(target.toString())

        pending?.let { pending ->
            if (Files.exists(pending.from) && !Files.exists(target) && pending.from != target) {
                try {
                    relocate(pending, target)
                } catch (e: IOException) {
                    throw DatabaseLocationException(target.toString(), e)
                }
            }
            settings.clearPending()
        }
        return target
    }

    private fun relocate(pending: PendingRelocation, target: Path) {
        // The main file goes first; SQLite side files follow when present.
        for (suffix in SQLITE_FILE_SUFFIXES) {
            val src = Path.of(pending.from.toString() + suffix)
            if (!Files.exists(src)) continue
            val dst = Path.of(target.toString() + suffix)
            when (pending.action) {
                DatabaseRelocation.MOVE -> move(src, dst)
                DatabaseRelocation.COPY -> Files.copy(src, dst, StandardCopyOption.COPY_ATTRIBUTES)
                DatabaseRelocation.NONE -> Unit
            }
        }
    }

    private fun move(src: Path, dst: Path) {
        try {
            Files.move(src, dst)
        } catch (_: IOException) {
            // Different volumes or locked rename: copy, then remove the original.
            Files.copy(src, dst, StandardCopyOption.COPY_ATTRIBUTES)
            Files.delete(src)
        }
    }

    private companion object {
        val SQLITE_FILE_SUFFIXES = listOf("", "-wal", "-shm", "-journal")
    }
}
