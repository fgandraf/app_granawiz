package view.shared

import androidx.compose.runtime.Composable
import com.felipegandra.generated.resources.*
import domain.enums.DatabaseLocationError
import org.jetbrains.compose.resources.stringResource

@Composable
fun databaseLocationErrorMessage(error: DatabaseLocationError): String = stringResource(
    when (error) {
        DatabaseLocationError.EMPTY -> Res.string.db_location_error_empty
        DatabaseLocationError.INVALID_EXTENSION -> Res.string.db_location_error_extension
        DatabaseLocationError.NOT_A_DIRECTORY -> Res.string.db_location_error_not_directory
        DatabaseLocationError.NOT_WRITABLE -> Res.string.db_location_error_not_writable
        DatabaseLocationError.SAME_PATH -> Res.string.db_location_error_same_path
        DatabaseLocationError.NOT_SQLITE_FILE -> Res.string.db_location_error_not_sqlite
        DatabaseLocationError.FILE_NOT_FOUND -> Res.string.db_location_error_not_found
    }
)
