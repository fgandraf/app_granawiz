import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.AlertDialog
import androidx.compose.material.Button
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.*
import com.felipegandra.generated.resources.*
import infrastructure.config.DatabaseConfig
import infrastructure.config.DatabaseLocationException
import infrastructure.config.DatabaseNotFoundException
import org.jetbrains.compose.resources.stringResource
import org.sqlite.SQLiteErrorCode
import org.sqlite.SQLiteException
import view.modules.firstRun.DatabaseLocationSetupWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.flywaydb.core.api.exception.FlywayValidateException
import view.modules.MainContent
import view.modules.Screen
import view.modules.sidebar.Sidebar
import view.modules.splash.SplashWindow
import view.shared.CustomTitleBar
import view.theme.DarkColorScheme
import view.theme.LightColorScheme
import viewModel.SidebarViewModel
import viewModel.UserPreferences
import viewModel.shared.AppEvents
import viewModel.shared.UiEvent
import java.awt.Toolkit
import java.awt.geom.RoundRectangle2D
import java.util.*
import kotlin.time.Duration.Companion.milliseconds


private sealed interface BootState {
    data object NeedsSetup : BootState
    data object Loading : BootState
    data object Ready : BootState
    data class IncompatibleDatabase(val path: String) : BootState
    data class LocationError(val path: String) : BootState
    data class DatabaseMissing(val path: String) : BootState
}

/** SQLite failures that mean the configured file/folder cannot be used (not a database, cannot open, no permission). */
private fun isDatabaseLocationFailure(error: Throwable): Boolean =
    generateSequence(error) { it.cause }.any { cause ->
        cause is DatabaseLocationException ||
            (cause is SQLiteException && cause.resultCode in setOf(
                SQLiteErrorCode.SQLITE_NOTADB,
                SQLiteErrorCode.SQLITE_CANTOPEN,
                SQLiteErrorCode.SQLITE_PERM,
                SQLiteErrorCode.SQLITE_READONLY,
            ))
    }

fun main() {
    System.setProperty("sun.awt.wmclass", "GranaWiz")
    if (System.getProperty("os.name").lowercase().contains("linux")) {
        // Inside this process, sub-pixel (LCD) text rendering fails on Linux: Swing draws no text and GTK reports
        // "drawing failure ... error occurred in libfreetype". The desktop asks for LCD text (rgba=rgb), so Java2D/Swing
        // (including the GTK look-and-feel Compose installs) is switched to grayscale antialiasing.
        // Must be set before application{} initializes the toolkit.
        System.setProperty("awt.useSystemAAFontSettings", "on")
    }
    application {

    var bootState by remember {
        mutableStateOf<BootState>(if (AppConfig.needsFirstRunSetup()) BootState.NeedsSetup else BootState.Loading)
    }

    LaunchedEffect(bootState) {
        if (bootState != BootState.Loading) return@LaunchedEffect
        val result = withContext(Dispatchers.IO) {
            try {
                AppConfig.prepareDatabaseLocation()
                DatabaseConfig.runMigrations()
                AppConfig.markDatabaseReady()
                UserPreferences.loadFromDatabase()
                BootState.Ready
            } catch (e: DatabaseNotFoundException) {
                BootState.DatabaseMissing(e.path)
            } catch (_: FlywayValidateException) {
                BootState.IncompatibleDatabase(AppConfig.dbAbsolutePath)
            } catch (e: Exception) {
                if (isDatabaseLocationFailure(e)) BootState.LocationError(AppConfig.dbAbsolutePath) else throw e
            }
        }
        if (result == BootState.Ready) {
            Locale.setDefault(Locale.forLanguageTag(UserPreferences.language))
            delay(1000.milliseconds)
        }
        bootState = result
    }

    when (val state = bootState) {
        BootState.NeedsSetup -> {
            DatabaseLocationSetupWindow(
                onConfirmed = { bootState = BootState.Loading },
                onExit = ::exitApplication,
            )
            return@application
        }
        BootState.Loading -> {
            SplashWindow()
            return@application
        }
        is BootState.LocationError -> {
            StartupErrorWindow(
                title = stringResource(Res.string.startup_db_location_error_title),
                message = stringResource(Res.string.startup_db_location_error_message),
                path = state.path,
                primaryLabel = stringResource(Res.string.startup_db_use_default),
                onPrimary = {
                    AppConfig.resetToDefaultLocation()
                    bootState = BootState.Loading
                },
                closeLabel = stringResource(Res.string.startup_db_close),
                onClose = ::exitApplication,
            )
            return@application
        }
        is BootState.DatabaseMissing -> {
            StartupErrorWindow(
                title = stringResource(Res.string.startup_db_missing_title),
                message = stringResource(Res.string.startup_db_missing_message),
                path = state.path,
                primaryLabel = stringResource(Res.string.startup_db_choose_other),
                onPrimary = { bootState = BootState.NeedsSetup },
                secondaryLabel = stringResource(Res.string.startup_db_create_empty),
                onSecondary = {
                    AppConfig.allowCreatingDatabase()
                    bootState = BootState.Loading
                },
                closeLabel = stringResource(Res.string.startup_db_close),
                onClose = ::exitApplication,
            )
            return@application
        }
        is BootState.IncompatibleDatabase -> {
            StartupErrorWindow(
                title = "Erro ao inicializar o banco de dados",
                message = "O banco de dados está incompatível com esta versão do GranaWiz.\n" +
                    "Para corrigir, exclua o arquivo abaixo e reinicie o aplicativo:",
                path = state.path,
                closeLabel = "Fechar",
                onClose = ::exitApplication,
            )
            return@application
        }
        BootState.Ready -> Unit
    }

    run {
        val screenSize = Toolkit.getDefaultToolkit().screenSize
        val windowsWidth = (screenSize.width * 0.80).toInt().dp
        val windowsHeight = (screenSize.height * 0.80).toInt().dp

        val windowState = WindowState(
            width = windowsWidth,
            height = windowsHeight,
            position = WindowPosition.Aligned(Alignment.Center)
        )

        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "GranaWiz",
            undecorated = true
        ) {

            LaunchedEffect(windowState.size, windowState.placement) {
                if (windowState.placement == WindowPlacement.Maximized) {
                    window.shape = null
                } else {
                    val w = windowState.size.width.value.toDouble()
                    val h = windowState.size.height.value.toDouble()
                    window.shape = RoundRectangle2D.Double(0.0, 0.0, w, h, 25.0, 25.0)
                }
            }

            var showSettings by remember { mutableStateOf(false) }

            key(UserPreferences.language) {
                val isLightTheme = UserPreferences.isLightTheme
                val currentColorScheme = if (isLightTheme) LightColorScheme else DarkColorScheme

                MaterialTheme(colors = currentColorScheme) {

                    var currentScreen by remember { mutableStateOf<Screen>(Screen.Dashboard) }
                    val sidebarViewModel = remember { SidebarViewModel() }

                    var appError by remember { mutableStateOf<String?>(null) }
                    LaunchedEffect(Unit) {
                        AppEvents.events.collect { event ->
                            if (event is UiEvent.Error) appError = event.message
                        }
                    }
                    if (appError != null) {
                        AlertDialog(
                            onDismissRequest = { appError = null },
                            title = { Text("Erro") },
                            text = { Text(appError!!) },
                            confirmButton = {
                                TextButton(onClick = { appError = null }) { Text("OK") }
                            }
                        )
                    }

                    Column(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))) {
                        CustomTitleBar(
                            windowState = windowState,
                            onCloseRequest = ::exitApplication
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .weight(1f)
                                .background(MaterialTheme.colors.background)
                        ) {
                            Sidebar(viewModel = sidebarViewModel, currentScreen = currentScreen, showSettings = showSettings, onSettingsChange = { showSettings = it }, onExitRequest = ::exitApplication) { screen -> currentScreen = screen }
                            MainContent(currentScreen, onScreenChange = { currentScreen = it }, onSidebarReload = sidebarViewModel::reload)
                            //Row(modifier = Modifier.fillMaxHeight().width(5.dp)) {  }
                        }
                    }

                }
            }
        }
    }
    }
}

@Composable
private fun StartupErrorWindow(
    title: String,
    message: String,
    path: String,
    closeLabel: String,
    onClose: () -> Unit,
    primaryLabel: String? = null,
    onPrimary: () -> Unit = {},
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
) {
    Window(
        onCloseRequest = onClose,
        undecorated = true,
        alwaysOnTop = true,
        resizable = false,
        state = WindowState(
            width = 600.dp,
            height = 300.dp,
            position = WindowPosition.Aligned(Alignment.Center)
        ),
        title = "GranaWiz"
    ) {
        LaunchedEffect(Unit) {
            window.shape = RoundRectangle2D.Double(0.0, 0.0, 600.0, 300.0, 20.0, 20.0)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1E1E2E))
                .padding(32.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = title,
                    color = Color(0xFFFF6B6B),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = message,
                    color = Color.White,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = path,
                    color = Color(0xFFFFD700),
                    fontSize = 12.sp
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                if (secondaryLabel != null) {
                    TextButton(onClick = onSecondary) {
                        Text(secondaryLabel, color = Color(0xFFAAAAAA))
                    }
                }
                if (primaryLabel != null) {
                    TextButton(onClick = onPrimary) {
                        Text(primaryLabel, color = Color.White)
                    }
                }
                Button(onClick = onClose) {
                    Text(closeLabel)
                }
            }
        }
    }
}