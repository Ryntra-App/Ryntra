package com.ryntra.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import com.ryntra.mobile.R
import com.ryntra.mobile.RyntraViewModel
import com.ryntra.mobile.platform.DesktopInputDispatcher
import com.ryntra.mobile.preferences.RyntraFiles
import com.ryntra.mobile.strings.stringFor
import dev.nucleusframework.application.DecoratedWindow
import dev.nucleusframework.application.NucleusApplicationScope
import dev.nucleusframework.application.aotTraining
import dev.nucleusframework.application.nucleusApplication
import dev.nucleusframework.tray.Tray
import org.jetbrains.compose.resources.painterResource
import ryntra.desktopapp.generated.resources.Res
import ryntra.desktopapp.generated.resources.ryntra_glyph
import java.io.File
import java.net.URI
import kotlin.time.Duration.Companion.seconds

fun main(args: Array<String>) {
    // A plain second launch just asks the running Ryntra (maybe hidden in the tray) to
    // show itself. Launches with a link go on to Nucleus, which hands the link over.
    if (args.isEmpty() && SingleInstanceWake.wakeRunningInstance()) return
    WindowsTimerResolution.request()
    installDesktopImageLoader()
    runRyntra(args)
}

private fun runRyntra(args: Array<String>) = nucleusApplication(args) {
    // Single-instance enforcement is on by default: a second launch (e.g. the
    // browser handing back the OAuth callback) forwards its URI here and exits.
    onDeepLink { uri: URI ->
        DesktopDeepLinks.deliver(uri.toString())
    }

    // The packaging build runs the app once to record an AOT cache. That run must end on
    // its own; this closes it after the dashboard has had time to load, and does nothing
    // in a normal launch.
    aotTraining(AOT_TRAINING_DURATION)

    // The MSI does not register the URL scheme, so the running app refreshes
    // the per-user registration itself before the user reaches the login flow.
    RyntraProtocol.registerForPackagedApp()

    // The view model outlives the window: hiding the window to the tray keeps the
    // session, the cached dashboard and the notification checks running.
    val viewModel = remember { RyntraViewModel() }
    DisposableEffect(Unit) {
        onDispose { viewModel.close() }
    }
    val preferences by viewModel.preferences.collectAsState()
    var isWindowVisible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        SingleInstanceWake.listen { isWindowVisible = true }
    }

    RyntraTray(
        onOpen = { isWindowVisible = true },
        onQuit = ::exitApplication,
    )

    val input = remember { DesktopInputDispatcher() }
    DecoratedWindow(
        onCloseRequest = {
            if (preferences.closeToTray) {
                isWindowVisible = false
                // Marked only once Windows has taken the toast, so a build that cannot post
                // one (not installed yet) does not use up the one-time hint.
                if (!preferences.hasShownTrayHint) {
                    val isShown = DesktopToasts.show(
                        title = stringFor(R.string.tray_hint_title),
                        message = stringFor(R.string.tray_hint_body),
                        onActivated = { isWindowVisible = true },
                    )
                    if (isShown) viewModel.markTrayHintShown()
                }
            } else {
                exitApplication()
            }
        },
        visible = isWindowVisible,
        title = "Ryntra",
        // Without an icon the taskbar and Alt+Tab fall back to a generic one.
        icon = painterResource(Res.drawable.ryntra_glyph),
        state = rememberWindowState(
            size = DpSize(1280.dp, 840.dp),
            position = WindowPosition(Alignment.Center),
        ),
        minimumSize = DpSize(640.dp, 480.dp),
        onPreviewKeyEvent = input::onKeyEvent,
    ) {
        // A window shown again from the tray comes back in front, not behind others.
        LaunchedEffect(isWindowVisible) {
            if (isWindowVisible) {
                nucleusWindow.setMinimized(false)
                nucleusWindow.toFront()
            }
        }
        RyntraDesktopWindow(viewModel, input)
    }
}

/**
 * The tray icon: a click opens the window, the menu opens it or quits.
 *
 * The icon is handed over as ready-made files. The composable icon variants render
 * through an off-screen Compose scene that schedules work on AWT, which Nucleus does not
 * run: on Linux that loaded AWT's X11 libraries and crashed where libXtst was missing.
 */
@Composable
private fun NucleusApplicationScope.RyntraTray(onOpen: () -> Unit, onQuit: () -> Unit) {
    val icons = remember { TrayIconFiles.extract() } ?: return
    Tray(
        // The tray parses these as URIs: a bare Windows path (C:\...) is not one.
        iconPath = icons.png.toURI().toString(),
        windowsIconPath = icons.ico.toURI().toString(),
        tooltip = "Ryntra",
        primaryAction = onOpen,
    ) {
        Item(stringFor(R.string.tray_open), onClick = onOpen)
        Divider()
        Item(stringFor(R.string.tray_quit), onClick = onQuit)
    }
}

/** Copies the tray icons out of the app's resources, where the native tray can read them. */
private object TrayIconFiles {
    data class Icons(val png: File, val ico: File)

    fun extract(): Icons? = runCatching {
        val directory = File(RyntraFiles.cacheDirectory, "tray").apply { mkdirs() }
        Icons(png = copy("ryntra.png", directory), ico = copy("ryntra.ico", directory))
    }.onFailure { System.err.println("Ryntra could not prepare the tray icon: ${it.message}") }
        .getOrNull()

    private fun copy(name: String, directory: File): File {
        val target = File(directory, name)
        val stream = checkNotNull(TrayIconFiles::class.java.getResourceAsStream("/tray/$name")) { "missing /tray/$name" }
        stream.use { input -> target.outputStream().use(input::copyTo) }
        return target
    }
}

private val AOT_TRAINING_DURATION = 45.seconds
