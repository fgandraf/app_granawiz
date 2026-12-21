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
import com.felipegandra.generated.resources.*
import domain.enums.DatabaseRelocation
import org.jetbrains.compose.resources.stringResource
import view.shared.*
import view.theme.RedWarning
import viewModel.SettingsViewModel
import java.io.File

@Composable
fun DatabaseLocationSection(viewModel: SettingsViewModel, onExitRequest: () -> Unit) {
    val state by viewModel.dbState.collectAsState()
    val dialogTitle = stringResource(Res.string.settings_db_dialog_title)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 10.dp)) {
        TextH4(text = "${stringResource(Res.string.settings_db_location)}:")

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DefaultTextField(
                modifier = Modifier.weight(1f),
                value = state.input,
                onValueChange = viewModel::onDatabasePathInput,
            )
            DefaultButton(
                color = MaterialTheme.colors.secondaryVariant,
                text = stringResource(Res.string.settings_db_browse),
                onClick = {
                    chooseDatabaseFile(dialogTitle, state.input)?.let(viewModel::onDatabaseFileSelected)
                },
            )
            DefaultButton(
                confirmed = state.canApply,
                textColor = Color.White,
                text = stringResource(Res.string.settings_db_apply),
                onClick = viewModel::onApplyDatabasePath,
            )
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

    if (state.askRelocation) {
        RelocationDialog(
            onChoose = viewModel::onRelocationChosen,
            onCancel = viewModel::onRelocationCancelled,
        )
    }

    if (state.showRestartDialog) {
        RestartDialog(
            onCloseNow = onExitRequest,
            onLater = viewModel::dismissRestartDialog,
        )
    }
}

private fun chooseDatabaseFile(title: String, current: String): String? {
    val initial = File(current.trim()).takeIf { current.isNotBlank() } ?: File("granawiz.db")
    return FileChoosers.chooseSaveFile(title, initial, "db")?.absolutePath
}

@Composable
private fun RelocationDialog(onChoose: (DatabaseRelocation) -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        modifier = Modifier.width(420.dp),
        shape = RoundedCornerShape(8.dp),
        backgroundColor = MaterialTheme.colors.surface,
        onDismissRequest = onCancel,
        title = { TextMedium(text = stringResource(Res.string.settings_db_relocation_title)) },
        text = {
            TextNormal(text = stringResource(Res.string.settings_db_relocation_message), lineHeight = 16.sp)
        },
        buttons = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DefaultButton(
                    modifier = Modifier.fillMaxWidth(),
                    textColor = Color.White,
                    text = stringResource(Res.string.settings_db_relocation_move),
                    onClick = { onChoose(DatabaseRelocation.MOVE) },
                )
                DefaultButton(
                    modifier = Modifier.fillMaxWidth(),
                    textColor = Color.White,
                    text = stringResource(Res.string.settings_db_relocation_copy),
                    onClick = { onChoose(DatabaseRelocation.COPY) },
                )
                DefaultButton(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colors.secondaryVariant,
                    text = stringResource(Res.string.settings_db_relocation_empty),
                    onClick = { onChoose(DatabaseRelocation.NONE) },
                )
                DefaultButton(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colors.surface,
                    text = stringResource(Res.string.cancel),
                    onClick = onCancel,
                )
            }
        },
    )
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
