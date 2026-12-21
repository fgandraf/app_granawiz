package view.modules.firstRun

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.MaterialTheme
import androidx.compose.material.RadioButton
import androidx.compose.material.RadioButtonDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.felipegandra.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import view.shared.*
import view.theme.LightColorScheme
import view.theme.RedWarning
import viewModel.DatabaseSetupMode
import viewModel.DatabaseSetupViewModel
import java.awt.geom.RoundRectangle2D
import java.io.File

private const val WINDOW_WIDTH = 560
private const val WINDOW_HEIGHT = 470

/** First-run form: choose where the database will be created before migrations run. */
@Composable
fun DatabaseLocationSetupWindow(
    onConfirmed: () -> Unit,
    onExit: () -> Unit,
    viewModel: DatabaseSetupViewModel = remember { DatabaseSetupViewModel() },
) {
    Window(
        onCloseRequest = onExit,
        undecorated = true,
        resizable = false,
        state = WindowState(
            width = WINDOW_WIDTH.dp,
            height = WINDOW_HEIGHT.dp,
            position = WindowPosition.Aligned(Alignment.Center)
        ),
        title = "GranaWiz"
    ) {
        LaunchedEffect(Unit) {
            window.shape = RoundRectangle2D.Double(0.0, 0.0, WINDOW_WIDTH.toDouble(), WINDOW_HEIGHT.toDouble(), 20.0, 20.0)
        }

        MaterialTheme(colors = LightColorScheme) {
            val state by viewModel.state.collectAsState()
            val directoryChooserTitle = stringResource(Res.string.setup_db_dialog_title)
            val fileChooserTitle = stringResource(Res.string.setup_db_file_dialog_title)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colors.surface)
                    .padding(32.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextH3(text = stringResource(Res.string.setup_db_title))
                    TextNormal(text = stringResource(Res.string.setup_db_description), lineHeight = 16.sp)

                    Spacer(Modifier.height(4.dp))

                    OptionRow(
                        selected = state.mode == DatabaseSetupMode.DEFAULT,
                        label = stringResource(Res.string.setup_db_default),
                        onSelect = { viewModel.selectMode(DatabaseSetupMode.DEFAULT) },
                    )
                    if (state.mode == DatabaseSetupMode.DEFAULT)
                        TextSmall(text = state.defaultPath, italic = true, modifier = Modifier.padding(start = 40.dp))

                    OptionRow(
                        selected = state.mode == DatabaseSetupMode.CUSTOM_DIRECTORY,
                        label = stringResource(Res.string.setup_db_custom),
                        onSelect = { viewModel.selectMode(DatabaseSetupMode.CUSTOM_DIRECTORY) },
                    )
                    if (state.mode == DatabaseSetupMode.CUSTOM_DIRECTORY) {
                        PathField(
                            value = state.directory,
                            placeholder = stringResource(Res.string.setup_db_directory_placeholder),
                            hint = stringResource(Res.string.setup_db_custom_hint),
                            onValueChange = viewModel::onDirectoryInput,
                            onBrowse = { chooseDirectory(directoryChooserTitle, state.directory) },
                        )
                    }

                    OptionRow(
                        selected = state.mode == DatabaseSetupMode.EXISTING_FILE,
                        label = stringResource(Res.string.setup_db_existing),
                        onSelect = { viewModel.selectMode(DatabaseSetupMode.EXISTING_FILE) },
                    )
                    if (state.mode == DatabaseSetupMode.EXISTING_FILE) {
                        PathField(
                            value = state.existingFile,
                            placeholder = stringResource(Res.string.setup_db_file_placeholder),
                            hint = stringResource(Res.string.setup_db_existing_hint),
                            onValueChange = viewModel::onExistingFileInput,
                            onBrowse = { FileChoosers.chooseOpenFile(fileChooserTitle, listOf("db"))?.absolutePath },
                        )
                    }

                    state.error?.let { TextSmall(text = databaseLocationErrorMessage(it), color = RedWarning) }
                    if (state.saveFailed)
                        TextSmall(text = stringResource(Res.string.db_location_error_save_failed), color = RedWarning)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    DefaultButton(
                        color = MaterialTheme.colors.secondaryVariant,
                        textPadding = 15.dp,
                        text = stringResource(Res.string.setup_db_exit),
                        onClick = onExit,
                    )
                    DefaultButton(
                        textColor = Color.White,
                        textPadding = 15.dp,
                        text = stringResource(Res.string.setup_db_continue),
                        onClick = { if (viewModel.confirm()) onConfirmed() },
                    )
                }
            }
        }
    }
}

@Composable
private fun PathField(
    value: String,
    placeholder: String,
    hint: String,
    onValueChange: (String) -> Unit,
    onBrowse: () -> String?,
) {
    Column(
        modifier = Modifier.padding(start = 40.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DefaultTextField(
                modifier = Modifier.weight(1f),
                value = value,
                placeholder = placeholder,
                onValueChange = onValueChange,
            )
            DefaultButton(
                color = MaterialTheme.colors.secondaryVariant,
                text = stringResource(Res.string.setup_db_browse),
                onClick = { onBrowse()?.let(onValueChange) },
            )
        }
        TextSmall(text = hint, italic = true)
    }
}

@Composable
private fun OptionRow(selected: Boolean, label: String, onSelect: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colors.secondary)
        )
        TextNormal(text = label, fontSize = 13.sp)
    }
}

private fun chooseDirectory(title: String, current: String): String? =
    FileChoosers.chooseDirectory(title, File(current.trim()).takeIf { current.isNotBlank() })?.absolutePath
