package com.example.smartpark.ui.screens.auth

import android.util.Patterns
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.smartpark.ui.theme.DividerColor
import com.example.smartpark.ui.theme.TextMuted
import com.example.smartpark.ui.viewmodel.AuthUiState
import com.example.smartpark.ui.viewmodel.AuthViewModel

private val USER_TYPES = listOf("resident", "student", "senior", "guest")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    viewModel: AuthViewModel,
    onRegisterSuccess: () -> Unit,
    onNavigateToLogin: () -> Unit
) {
    // rememberSaveable so every field (including the user-type dropdown
    // choice) survives rotation instead of resetting to blank/default.
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var fullName by rememberSaveable { mutableStateOf("") }
    var userType by rememberSaveable { mutableStateOf(USER_TYPES.first()) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val state by viewModel.state.collectAsState()

    // Format restrictions — checked live as the user types, don't block
    // typing itself, only block submission and show an inline hint.
    val isUsernameValid = username.isBlank() || username.length >= 3
    val isEmailValid = email.isBlank() || Patterns.EMAIL_ADDRESS.matcher(email).matches()
    val isPasswordValid = password.isBlank() || password.length >= 6

    LaunchedEffect(state) {
        if (state is AuthUiState.LoggedIn) onRegisterSuccess()
    }

    AuthScaffold(
        title = "Create an account",
        subtitle = "Join SmartPark in under a minute"
    ) {
        AuthTextField(fullName, { fullName = it }, "Full name", Icons.Filled.Badge)
        Spacer(Modifier.height(12.dp))

        AuthTextField(
            username, { username = it }, "Username", Icons.Filled.Person,
            isError = username.isNotBlank() && !isUsernameValid,
            errorText = "At least 3 characters"
        )
        Spacer(Modifier.height(12.dp))

        AuthTextField(
            email, { email = it }, "Email", Icons.Filled.Email,
            keyboardType = KeyboardType.Email,
            isError = email.isNotBlank() && !isEmailValid,
            errorText = "Enter a valid email, e.g. name@example.com"
        )
        Spacer(Modifier.height(12.dp))

        AuthTextField(
            password, { password = it }, "Password", Icons.Filled.Lock,
            isPassword = true,
            isError = password.isNotBlank() && !isPasswordValid,
            errorText = "At least 6 characters"
        )
        Spacer(Modifier.height(12.dp))

        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = userType.replaceFirstChar { it.uppercase() },
                onValueChange = {},
                readOnly = true,
                label = { Text("User type (for special rates)") },
                leadingIcon = { Icon(Icons.Filled.Group, null) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = DividerColor,
                    unfocusedLeadingIconColor = TextMuted
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor()
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                USER_TYPES.forEach { type ->
                    DropdownMenuItem(
                        text = { Text(type.replaceFirstChar { it.uppercase() }) },
                        onClick = { userType = type; expanded = false }
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        if (state is AuthUiState.Error) {
            AuthError((state as AuthUiState.Error).message)
            Spacer(Modifier.height(12.dp))
        }

        AuthButton(
            text = "Create account",
            loading = state is AuthUiState.Loading,
            enabled = listOf(username, password, email, fullName).all { it.isNotBlank() } &&
                isUsernameValid && isEmailValid && isPasswordValid &&
                state !is AuthUiState.Loading
        ) { viewModel.register(username.trim(), password, email.trim(), fullName.trim(), userType) }

        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Already have an account?", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onNavigateToLogin) { Text("Log in") }
        }
    }
}
