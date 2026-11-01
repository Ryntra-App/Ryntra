package com.ryntra.desktop

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Ryntra",
        state = rememberWindowState(),
    ) {
        MaterialTheme {
            RyntraDesktopApp()
        }
    }
}

@Composable
private fun RyntraDesktopApp() {
    var token by remember { mutableStateOf<String?>(null) }
    var state by remember { mutableStateOf<com.ryntra.shared.app.AppState>(com.ryntra.shared.app.AppState.SignedOut) }
    val controller = remember { com.ryntra.shared.app.AppController() }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            // Try to load a saved token from a local file.
            // TODO: implement Windows DPAPI token store (step 3).
        }
        token?.let(controller::signIn)
        controller.state.collect {
            state = it
        }
    }

    when (val s = state) {
        is com.ryntra.shared.app.AppState.SignedOut -> SignInView(
            onSignIn = { newToken ->
                token = newToken
                controller.signIn(newToken)
            },
        )
        is com.ryntra.shared.app.AppState.Loading -> LoadingView(
            previousDashboard = s.previousDashboard,
        )
        is com.ryntra.shared.app.AppState.Failed -> ErrorView(
            message = s.message,
            previousDashboard = s.previousDashboard,
            onRetry = controller::refresh,
            onSignOut = {
                token = null
                controller.signOut()
            },
        )
        is com.ryntra.shared.app.AppState.Ready -> DashboardView(
            dashboard = s.dashboard,
            onRefresh = controller::refresh,
            onSignOut = {
                token = null
                controller.signOut()
            },
        )
    }
}

@Composable
private fun SignInView(onSignIn: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Ryntra — Modrinth Creator Dashboard", style = MaterialTheme.typography.headlineLarge)
        TextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Access Token") },
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        )
        Button(
            onClick = { onSignIn(text) },
            modifier = Modifier.padding(top = 16.dp),
        ) {
            Text("Sign in")
        }
    }
}

@Composable
private fun LoadingView(previousDashboard: com.ryntra.shared.model.Dashboard?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Loading…", style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
private fun ErrorView(
    message: String?,
    previousDashboard: com.ryntra.shared.model.Dashboard?,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Error", style = MaterialTheme.typography.headlineMedium)
        message?.let { Text(it) }
        Button(onClick = onRetry) {
            Text("Retry")
        }
        TextButton(onClick = onSignOut) {
            Text("Sign out")
        }
    }
}

@Composable
private fun DashboardView(
    dashboard: com.ryntra.shared.model.Dashboard,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
    ) {
        Text("Welcome, ${dashboard.account.username}!", style = MaterialTheme.typography.headlineMedium)
        Text("Projects: ${dashboard.projects.size}")
        Button(onClick = onRefresh) {
            Text("Refresh")
        }
        TextButton(onClick = onSignOut) {
            Text("Sign out")
        }
        TextButton(onClick = { uriHandler.openUri("https://modrinth.com") }) {
            Text("Open Modrinth")
        }
    }
}
