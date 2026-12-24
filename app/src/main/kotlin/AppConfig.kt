import infrastructure.config.AppSettingsFile
import infrastructure.config.DatabaseLocationBootstrap
import java.nio.file.Paths

object AppConfig {
    val settings = AppSettingsFile(Paths.get(System.getProperty("user.home"), ".granawiz"))
    private val bootstrap = DatabaseLocationBootstrap(settings)

    @Volatile
    private var activePath: String? = null

    val dbAbsolutePath: String
        get() = activePath ?: (settings.databasePath() ?: settings.defaultDbPath).toString()

    fun needsFirstRunSetup(): Boolean = bootstrap.needsFirstRunSetup()

    /** Must run before Flyway/Hibernate: creates the parameter file if missing and applies pending moves/copies. */
    fun prepareDatabaseLocation() {
        bootstrap.ensureSettingsFile()
        activePath = bootstrap.prepare().toString()
    }

    /** Call after migrations succeed: the database exists, so a later disappearance must be reported again. */
    fun markDatabaseReady() = settings.setAllowCreate(false)

    fun allowCreatingDatabase() = settings.setAllowCreate(true)

    fun resetToDefaultLocation() {
        settings.writeDatabasePath(settings.defaultDbPath, null, allowCreate = true)
        activePath = null
    }
}
