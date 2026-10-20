package com.example.smartpark.ui.screens.auth

import android.util.Patterns
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Text("Create an account", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(24.dp))

        OutlinedTextField(
            fullName, { fullName = it },
            label = { Text("Full name") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            username, { username = it },
            label = { Text("Username") },
            isError = username.isNotBlank() && !isUsernameValid,
            supportingText = {
                if (username.isNotBlank() && !isUsernameValid) Text("At least 3 characters")
            },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            email, { email = it },
            label = { Text("Email") },
            isError = email.isNotBlank() && !isEmailValid,
            supportingText = {
                if (email.isNotBlank() && !isEmailValid) Text("Enter a valid email, e.g. name@example.com")
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            password, { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            isError = password.isNotBlank() && !isPasswordValid,
            supportingText = {
                if (password.isNotBlank() && !isPasswordValid) Text("At least 6 characters")
            },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = userType,
                onValueChange = {},
                readOnly = true,
                label = { Text("User type (for special-rate eligibility)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor()
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                USER_TYPES.forEach { type ->
                    DropdownMenuItem(text = { Text(type) }, onClick = { userType = type; expanded = false })
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        if (state is AuthUiState.Error) {
            Text((state as AuthUiState.Error).message, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
        }

        Button(
            onClick = { viewModel.register(username.trim(), password, email.trim(), fullName.trim(), userType) },
            enabled = listOf(username, password, email, fullName).all { it.isNotBlank() } &&
                isUsernameValid && isEmailValid && isPasswordValid &&
                state !is AuthUiState.Loading,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            if (state is AuthUiState.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Text("Register")
            }
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onNavigateToLogin) { Text("Already have an account? Log in") }
    }
}
