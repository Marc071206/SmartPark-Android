package com.example.smartpark.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartpark.data.model.User
import com.example.smartpark.data.repository.AuthRepository
import com.example.smartpark.util.SessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed class AuthUiState {
    object Idle : AuthUiState()
    object Loading : AuthUiState()
    data class LoggedIn(val user: User) : AuthUiState()
    data class Error(val message: String) : AuthUiState()
}

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = AuthRepository()
    private val sessionManager = SessionManager(application)

    private val _state = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val state: StateFlow<AuthUiState> = _state

    // Guards restoreSession() so it only runs once per process, not once
    // per rotation. Backed by the ViewModel (which survives config
    // changes), so a rotate never re-triggers the splash screen or a
    // fresh session lookup — unlike a plain `remember` in the composable.
    private val _sessionChecked = MutableStateFlow(false)
    val sessionChecked: StateFlow<Boolean> = _sessionChecked

    /**
     * Clears a leftover Error (or Idle no-op) when navigating between the Login and
     * Register screens — they share this one ViewModel/state, so without this, a failed
     * login's "User not found" would still be showing when you land on Register, and
     * vice versa. Guarded so it can't stomp on a login/register call already in flight.
     */
    fun resetToIdle() {
        if (_state.value !is AuthUiState.Loading) _state.value = AuthUiState.Idle
    }

    fun login(username: String, password: String) {
        _state.value = AuthUiState.Loading
        viewModelScope.launch {
            repo.login(username, password)
                .onSuccess { user ->
                    sessionManager.saveLoggedInUser(user.id ?: "")
                    _state.value = AuthUiState.LoggedIn(user)
                }
                .onFailure { _state.value = AuthUiState.Error(it.message ?: "Login failed") }
        }
    }

    fun register(username: String, password: String, email: String, fullName: String, userType: String) {
        _state.value = AuthUiState.Loading
        viewModelScope.launch {
            repo.register(username, password, email, fullName, userType)
                .onSuccess { user ->
                    sessionManager.saveLoggedInUser(user.id ?: "")
                    _state.value = AuthUiState.LoggedIn(user)
                }
                .onFailure { _state.value = AuthUiState.Error(it.message ?: "Registration failed") }
        }
    }

    fun logout() {
        viewModelScope.launch {
            sessionManager.logout()
            _state.value = AuthUiState.Idle
        }
    }

    /** Runs restoreSession() once per process (safe to call from every recomposition). */
    fun ensureSessionRestored() {
        if (_sessionChecked.value) return
        viewModelScope.launch {
            restoreSession()
            _sessionChecked.value = true
        }
    }

    /** Called once on app start to silently resume a previous login, if any. */
    suspend fun restoreSession(): User? {
        return try {
            val savedId = sessionManager.userIdFlow.first() ?: return null
            val user = repo.getUserById(savedId) ?: return null
            _state.value = AuthUiState.LoggedIn(user)
            user
        } catch (e: Exception) {
            // Never let a startup hiccup here (network blip, stale saved session
            // pointing at a user that no longer exists) crash the whole app —
            // just fall back to a normal login screen.
            null
        }
    }
}
