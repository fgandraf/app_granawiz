package viewModel

import application.userPreference.UserPreferenceHandler
import application.userPreference.usecases.ChangeDatabaseLocationResult
import domain.enums.DatabaseLocationError
import domain.enums.DatabaseRelocation
import infrastructure.di.ApplicationContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.*

data class DatabaseLocationState(
    /** Database used by this session. */
    val activePath: String = "",
    /** Text in the field. */
    val input: String = "",
    /** Configured for the next startup, when different from [activePath]. */
    val pendingPath: String? = null,
    val error: DatabaseLocationError? = null,
    /** Unexpected failure while saving the parameter file. */
    val saveFailed: Boolean = false,
    /** Target does not exist yet: ask whether to move, copy or start empty. */
    val askRelocation: Boolean = false,
    val showRestartDialog: Boolean = false,
) {
    val canApply: Boolean get() = input.isNotBlank() && input.trim() != (pendingPath ?: activePath)
}

class SettingsViewModel(private val handler: UserPreferenceHandler = ApplicationContainer.userPreferenceHandler) {

    private val _dbState = MutableStateFlow(initialDbState())
    val dbState: StateFlow<DatabaseLocationState> = _dbState.asStateFlow()

    fun setTheme(isLightTheme: Boolean) {
        UserPreferences.isLightTheme = isLightTheme
        handler.updateTheme(isLightTheme)
    }

    fun setCurrencySymbol(label: String) {
        UserPreferences.currencyLabel = label
        handler.updateCurrencySymbol(label)
    }

    fun setCurrencyFormat(format: String) {
        UserPreferences.currencyFormat = format
        handler.updateCurrencyFormat(format)
    }

    fun setLanguage(tag: String) {
        Locale.setDefault(Locale.forLanguageTag(tag))
        UserPreferences.language = tag
        handler.updateLanguage(tag)
    }

    fun setTitleBarStyle(style: String) {
        UserPreferences.titleBarStyle = style
        handler.updateTitleBarStyle(style)
    }

    // ─── Database location ──────────────────────────────────────────────

    fun onDatabasePathInput(value: String) {
        _dbState.update { it.copy(input = value, error = null, saveFailed = false) }
    }

    fun onDatabaseFileSelected(path: String) {
        onDatabasePathInput(path)
    }

    fun onApplyDatabasePath() {
        val input = _dbState.value.input
        val error = handler.validateDatabaseLocation(input)
        if (error != null) {
            _dbState.update { it.copy(error = error) }
            return
        }
        val normalized = handler.normalizeDatabasePath(input)
        val active = handler.normalizeDatabasePath(_dbState.value.activePath)
        if (normalized != active && !handler.databaseTargetExists(input)) {
            _dbState.update { it.copy(askRelocation = true) }
        } else {
            applyDatabasePath(DatabaseRelocation.NONE)
        }
    }

    fun onRelocationChosen(relocation: DatabaseRelocation) {
        _dbState.update { it.copy(askRelocation = false) }
        applyDatabasePath(relocation)
    }

    fun onRelocationCancelled() {
        _dbState.update { it.copy(askRelocation = false) }
    }

    fun dismissRestartDialog() {
        _dbState.update { it.copy(showRestartDialog = false) }
    }

    private fun applyDatabasePath(relocation: DatabaseRelocation) {
        runCatching { handler.changeDatabaseLocation(_dbState.value.input, relocation) }
            .onSuccess { result ->
                when (result) {
                    is ChangeDatabaseLocationResult.Failure ->
                        _dbState.update { it.copy(error = result.error) }
                    is ChangeDatabaseLocationResult.Success ->
                        _dbState.update {
                            it.copy(
                                input = result.path,
                                pendingPath = result.path.takeIf { result.requiresRestart },
                                error = null,
                                showRestartDialog = result.requiresRestart,
                            )
                        }
                }
            }
            .onFailure { _dbState.update { it.copy(saveFailed = true) } }
    }

    private fun initialDbState(): DatabaseLocationState {
        val active = handler.activeDatabasePath()
        val configured = runCatching { handler.configuredDatabasePath() }.getOrDefault(active)
        return DatabaseLocationState(
            activePath = active,
            input = configured,
            pendingPath = configured.takeIf { it != active },
        )
    }
}
