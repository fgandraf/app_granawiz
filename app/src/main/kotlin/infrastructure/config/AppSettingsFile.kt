package infrastructure.config

import domain.enums.DatabaseRelocation
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

data class PendingRelocation(val action: DatabaseRelocation, val from: Path)

/**
 * Parameter file (`granawiz.properties`) kept outside the database:
 * ```
 * database.path=/home/user/.granawiz/database/granawiz.db
 * database.pending.action=MOVE|COPY   (only while a relocation is pending)
 * database.pending.from=/old/path.db  (only while a relocation is pending)
 * database.allowCreate=true           (only until a new database the user asked for is created)
 * ```
 */
class AppSettingsFile(private val baseDir: Path) {

    val file: Path = baseDir.resolve(FILE_NAME)
    val defaultDbPath: Path = baseDir.resolve("database").resolve(DEFAULT_DB_NAME).toAbsolutePath().normalize()

    fun exists(): Boolean = Files.exists(file)

    fun databasePath(): Path? =
        load().getProperty(KEY_DB_PATH)?.trim()?.takeIf { it.isNotEmpty() }?.let { Path.of(it).toAbsolutePath().normalize() }

    fun pending(): PendingRelocation? {
        val props = load()
        val action = props.getProperty(KEY_PENDING_ACTION)
            ?.let { runCatching { DatabaseRelocation.valueOf(it.trim()) }.getOrNull() }
            ?.takeIf { it != DatabaseRelocation.NONE }
            ?: return null
        val from = props.getProperty(KEY_PENDING_FROM)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return PendingRelocation(action, Path.of(from))
    }

    /** True when the configured database may be created because it is missing (the user asked for a new one). */
    fun allowCreate(): Boolean = load().getProperty(KEY_ALLOW_CREATE)?.trim().toBoolean()

    fun setAllowCreate(allow: Boolean) {
        val props = load()
        if (allow) props.setProperty(KEY_ALLOW_CREATE, "true")
        else if (props.remove(KEY_ALLOW_CREATE) == null) return
        save(props)
    }

    fun writeDatabasePath(path: Path, pending: PendingRelocation?, allowCreate: Boolean = false) {
        val props = load()
        props.setProperty(KEY_DB_PATH, path.toAbsolutePath().normalize().toString())
        if (allowCreate) props.setProperty(KEY_ALLOW_CREATE, "true") else props.remove(KEY_ALLOW_CREATE)
        if (pending == null) {
            props.remove(KEY_PENDING_ACTION)
            props.remove(KEY_PENDING_FROM)
        } else {
            props.setProperty(KEY_PENDING_ACTION, pending.action.name)
            props.setProperty(KEY_PENDING_FROM, pending.from.toAbsolutePath().normalize().toString())
        }
        save(props)
    }

    fun clearPending() {
        val props = load()
        val removed = listOf(KEY_PENDING_ACTION, KEY_PENDING_FROM).map { props.remove(it) != null }
        if (removed.any { it }) save(props)
    }

    private fun load(): Properties {
        val props = Properties()
        if (Files.exists(file)) Files.newBufferedReader(file, Charsets.UTF_8).use { props.load(it) }
        return props
    }

    private fun save(props: Properties) {
        Files.createDirectories(baseDir)
        val tmp = baseDir.resolve("$FILE_NAME.tmp")
        Files.newBufferedWriter(tmp, Charsets.UTF_8).use { props.store(it, "GranaWiz settings") }
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    companion object {
        const val FILE_NAME = "granawiz.properties"
        const val DEFAULT_DB_NAME = "granawiz.db"
        const val KEY_DB_PATH = "database.path"
        const val KEY_PENDING_ACTION = "database.pending.action"
        const val KEY_PENDING_FROM = "database.pending.from"
        const val KEY_ALLOW_CREATE = "database.allowCreate"
    }
}
