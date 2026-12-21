package application.userPreference.usecases

import java.nio.file.Files
import java.nio.file.Path

internal object DatabaseFileChecks {

    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    /** Turns user input into an absolute, normalized path (expands a leading `~`). */
    fun normalize(raw: String): Path {
        val trimmed = raw.trim()
        val expanded = when {
            trimmed == "~" -> System.getProperty("user.home")
            trimmed.startsWith("~/") || trimmed.startsWith("~\\") -> System.getProperty("user.home") + trimmed.substring(1)
            else -> trimmed
        }
        return Path.of(expanded).toAbsolutePath().normalize()
    }

    /** True when [dir] exists and is writable, or can be created under a writable ancestor. */
    fun isWritableDirectory(dir: Path): Boolean {
        var current: Path? = dir
        while (current != null && !Files.exists(current)) current = current.parent
        return current != null && Files.isDirectory(current) && Files.isWritable(current)
    }

    /** An empty file is accepted: SQLite treats it as a new database. */
    fun isSqliteFile(file: Path): Boolean {
        if (!Files.isRegularFile(file)) return false
        if (Files.size(file) == 0L) return true
        val header = ByteArray(SQLITE_HEADER.size)
        val read = Files.newInputStream(file).use { it.readNBytes(header, 0, header.size) }
        return read == header.size && header.contentEquals(SQLITE_HEADER)
    }
}
