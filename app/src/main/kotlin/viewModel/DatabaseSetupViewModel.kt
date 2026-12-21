package viewModel

import application.userPreference.usecases.SetupDatabaseLocationUseCase
import domain.enums.DatabaseLocationError
import infrastructure.config.AppSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class DatabaseSetupMode { DEFAULT, CUSTOM_DIRECTORY, EXISTING_FILE }

data class DatabaseSetupState(
    val defaultPath: String = "",
    val mode: DatabaseSetupMode = DatabaseSetupMode.DEFAULT,
    val directory: String = "",
    val existingFile: String = "",
    val error: DatabaseLocationError? = null,
    val saveFailed: Boolean = false,
)

/**
 * First-run form. Built without ApplicationContainer on purpose: the container opens Hibernate,
 * which must not happen before the database location is known.
 */
class DatabaseSetupViewModel(
    private val useCase: SetupDatabaseLocationUseCase = SetupDatabaseLocationUseCase(AppSettingsRepository()),
) {
    private val _state = MutableStateFlow(DatabaseSetupState(defaultPath = useCase.defaultPath()))
    val state: StateFlow<DatabaseSetupState> = _state.asStateFlow()

    fun selectMode(mode: DatabaseSetupMode) = _state.update { it.copy(mode = mode, error = null, saveFailed = false) }

    fun onDirectoryInput(value: String) = _state.update { it.copy(directory = value, error = null, saveFailed = false) }

    fun onExistingFileInput(value: String) = _state.update { it.copy(existingFile = value, error = null, saveFailed = false) }

    /** @return true when the location was saved and the startup can continue. */
    fun confirm(): Boolean {
        val current = _state.value
        return runCatching {
            when (current.mode) {
                DatabaseSetupMode.DEFAULT -> useCase.execute(null)
                DatabaseSetupMode.CUSTOM_DIRECTORY -> useCase.execute(current.directory)
                DatabaseSetupMode.EXISTING_FILE -> useCase.useExistingFile(current.existingFile)
            }
        }.fold(
            onSuccess = { error ->
                _state.update { it.copy(error = error) }
                error == null
            },
            onFailure = {
                _state.update { it.copy(saveFailed = true) }
                false
            },
        )
    }
}
