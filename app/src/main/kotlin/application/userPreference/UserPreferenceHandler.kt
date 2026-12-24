package application.userPreference

import application.userPreference.usecases.ChangeDatabaseLocationResult
import application.userPreference.usecases.ChangeDatabaseLocationUseCase
import domain.contracts.IAppSettingsRepository
import domain.contracts.IUserPreferenceRepository
import domain.entity.UserPreference
import domain.enums.DatabaseLocationError
import domain.enums.DatabaseRelocation

class UserPreferenceHandler(
    private val dao: IUserPreferenceRepository,
    private val appSettings: IAppSettingsRepository,
    private val changeDatabaseLocationUseCase: ChangeDatabaseLocationUseCase,
) {

    fun fetchPreferences(): UserPreference = dao.get()

    fun updateTheme(isLightTheme: Boolean) {
        val prefs = dao.get()
        prefs.isLightTheme = isLightTheme
        dao.update(prefs)
    }

    fun updateCurrencySymbol(symbol: String) {
        val prefs = dao.get()
        prefs.currencySymbol = symbol
        dao.update(prefs)
    }

    fun updateCurrencyFormat(format: String) {
        val prefs = dao.get()
        prefs.currencyFormat = format
        dao.update(prefs)
    }

    fun updateLanguage(language: String) {
        val prefs = dao.get()
        prefs.language = language
        dao.update(prefs)
    }

    fun updateTitleBarStyle(style: String) {
        val prefs = dao.get()
        prefs.titleBarStyle = style
        dao.update(prefs)
    }

    fun fetchCollapsedGroups(): Set<Long> = parseGroupIds(dao.get().collapsedGroups)

    fun setGroupCollapsed(groupId: Long, collapsed: Boolean) {
        val prefs = dao.get()
        val ids = parseGroupIds(prefs.collapsedGroups)
        prefs.collapsedGroups = (if (collapsed) ids + groupId else ids - groupId).joinToString(",")
        dao.update(prefs)
    }

    private fun parseGroupIds(stored: String): Set<Long> = stored.split(",").mapNotNull { it.toLongOrNull() }.toSet()

    fun activeDatabasePath(): String = appSettings.activeDatabasePath()

    fun configuredDatabasePath(): String = appSettings.configuredDatabasePath()

    fun normalizeDatabasePath(raw: String): String? = changeDatabaseLocationUseCase.normalize(raw)

    fun validateDatabaseLocation(raw: String): DatabaseLocationError? = changeDatabaseLocationUseCase.validate(raw)

    fun databaseTargetExists(raw: String): Boolean = changeDatabaseLocationUseCase.targetExists(raw)

    fun changeDatabaseLocation(raw: String, relocation: DatabaseRelocation): ChangeDatabaseLocationResult =
        changeDatabaseLocationUseCase.execute(raw, relocation)
}
