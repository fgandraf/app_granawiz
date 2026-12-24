package view.modules.settings.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.AlertDialog
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Light
import com.adamglin.phosphoricons.light.Check
import com.adamglin.phosphoricons.light.Download
import com.felipegandra.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import view.shared.*
import view.theme.RedWarning
import viewModel.SettingsViewModel
import java.io.File

@Composable
fun DatabaseLocationSection(viewModel: SettingsViewModel, onExitRequest: () -> Unit) {
    val state by viewModel.dbState.collectAsState()
    val dialogTitle = stringResource(Res.string.settings_db_dialog_title)

    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
        // Same label/content proportion as SettingsItem, so this row lines up with the ones above.
        Box(Modifier.weight(0.5f).height(30.dp), contentAlignment = Alignment.CenterStart) {
            TextH4(text = "${stringResource(Res.string.settings_db_location)}:")
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DefaultTextField(
                    modifier = Modifier.weight(1f),
                    boxSize = 30.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    value = state.input,
                    onValueChange = viewModel::onDatabasePathInput,
                )
                TooltipBox(label = stringResource(Res.string.settings_db_browse)) {
                    ClickableIcon(
                        icon = PhosphorIcons.Light.Download,
                        iconSize = 20.dp,
                        boxSize = 28.dp,
                        onClick = {
                            chooseDatabaseFile(dialogTitle, state.input)?.let(viewModel::onDatabaseFileSelected)
                        },
                    )
                }
                TooltipBox(label = stringResource(Res.string.settings_db_apply)) {
                    ClickableIcon(
                        icon = PhosphorIcons.Light.Check,
                        iconSize = 20.dp,
                        boxSize = 28.dp,
                        enabled = state.canApply,
                        disabledColor = Color.Gray.copy(alpha = 0.4f),
                        onClick = viewModel::onApplyDatabasePath,
                    )
                }
            }

            when {
                state.error != null -> TextSmall(text = databaseLocationErrorMessage(state.error!!), color = RedWarning)
                state.saveFailed -> TextSmall(text = stringResource(Res.string.db_location_error_save_failed), color = RedWarning)
                state.pendingPath != null -> TextSmall(
                    text = stringResource(Res.string.settings_db_pending, state.pendingPath!!),
                    italic = true,
                )
            }
        }
    }

    if (state.showRestartDialog) {
        RestartDialog(
            onCloseNow = onExitRequest,
            onLater = viewModel::dismissRestartDialog,
        )
    }
}

private fun chooseDatabaseFile(title: String, current: String): String? {
    val initialDir = File(current.trim()).takeIf { current.isNotBlank() }?.parentFile
    return FileChoosers.chooseOpenFile(title, listOf("db"), initialDirectory = initialDir)?.absolutePath
}

@Composable
private fun RestartDialog(onCloseNow: () -> Unit, onLater: () -> Unit) {
    AlertDialog(
        modifier = Modifier.width(400.dp),
        shape = RoundedCornerShape(8.dp),
        backgroundColor = MaterialTheme.colors.surface,
        onDismissRequest = onLater,
        title = { TextMedium(text = stringResource(Res.string.settings_db_restart_title)) },
        text = { TextNormal(text = stringResource(Res.string.settings_db_restart_message), lineHeight = 16.sp) },
        dismissButton = {
            DefaultButton(
                color = MaterialTheme.colors.secondaryVariant,
                textPadding = 15.dp,
                text = stringResource(Res.string.settings_db_restart_later),
                onClick = onLater,
            )
        },
        confirmButton = {
            DefaultButton(
                modifier = Modifier.padding(start = 5.dp),
                textColor = Color.White,
                textPadding = 15.dp,
                text = stringResource(Res.string.settings_db_restart_close_now),
                onClick = onCloseNow,
            )
        },
    )
}
