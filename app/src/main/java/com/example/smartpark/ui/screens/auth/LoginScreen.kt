package com.example.smartpark.ui.screens.auth

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.smartpark.ui.theme.TextMuted
import com.example.smartpark.ui.viewmodel.AuthUiState
import com.example.smartpark.ui.viewmodel.AuthViewModel

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onLoginSuccess: () -> Unit,
    onNavigateToRegister: () -> Unit
) {
    // rememberSaveable (not remember) so what the user has typed survives
    // rotation instead of being wiped back to blank fields.
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state) {
        if (state is AuthUiState.LoggedIn) onLoginSuccess()
    }

    AuthScaffold(
        title = "Welcome back",
        subtitle = "Log in to find and reserve parking · SDG 11"
    ) {
        Text("Log in", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))

        AuthTextField(username, { username = it }, "Username", Icons.Filled.Person)
        Spacer(Modifier.height(12.dp))
        AuthTextField(password, { password = it }, "Password", Icons.Filled.Lock, isPassword = true)
        Spacer(Modifier.height(20.dp))

        if (state is AuthUiState.Error) {
            AuthError((state as AuthUiState.Error).message)
            Spacer(Modifier.height(12.dp))
        }

        // Login has no email field to format-check — username/password just
        // need to be non-empty. Trimming avoids a stray leading/trailing space
        // silently causing "user not found".
        AuthButton(
            text = "Log in",
            loading = state is AuthUiState.Loading,
            enabled = username.isNotBlank() && password.isNotBlank() && state !is AuthUiState.Loading
        ) { viewModel.login(username.trim(), password) }

        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Don't have an account?", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onNavigateToRegister) { Text("Register") }
        }
    }
}
