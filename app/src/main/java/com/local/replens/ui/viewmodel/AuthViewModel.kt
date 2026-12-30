package com.local.replens.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.replens.data.network.SupabaseModule
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val loading: Boolean = true,
    val userId: String? = null,
    val userEmail: String? = null,
) {
    val isSignedIn: Boolean get() = !userId.isNullOrBlank()
}

data class AuthActionResult(
    val error: String? = null,
    val needsConfirmation: Boolean = false,
)

class AuthViewModel : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState(loading = SupabaseModule.isConfigured))

    /**
     * Auth state exposed to the UI.
     *
     * Transient statuses emitted by supabase-kt when the app returns from background
     * (`Initializing` while the session is reloaded, `RefreshFailure` when the token refresh
     * fails e.g. because the network is not up yet) must NOT be treated as a sign-out —
     * otherwise the whole navigation tree is torn down and unsaved screens (template editor,
     * forms) lose their state. Only an explicit `NotAuthenticated` clears the user.
     */
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    init {
        if (SupabaseModule.isConfigured) {
            viewModelScope.launch {
                SupabaseModule.client.auth.sessionStatus.collect { status ->
                    _state.update { prev -> reduce(prev, status) }
                }
            }
        }
    }

    private fun reduce(prev: AuthUiState, status: SessionStatus): AuthUiState = when (status) {
        is SessionStatus.Authenticated -> {
            val user = status.session.user
            AuthUiState(
                loading = false,
                userId = user?.id ?: prev.userId,
                userEmail = user?.email ?: prev.userEmail,
            )
        }
        is SessionStatus.NotAuthenticated -> AuthUiState(loading = false)
        is SessionStatus.Initializing -> if (prev.isSignedIn) prev else prev.copy(loading = true)
        else -> prev.copy(loading = false) // RefreshFailure: keep the known user, retry happens in background
    }

    suspend fun signIn(email: String, password: String): AuthActionResult {
        return try {
            SupabaseModule.client.auth.signInWith(Email) {
                this.email = email.trim()
                this.password = password
            }
            AuthActionResult(error = null)
        } catch (e: Exception) {
            AuthActionResult(error = SupabaseModule.describeError(e))
        }
    }

    suspend fun signUp(email: String, password: String): AuthActionResult {
        return try {
            SupabaseModule.client.auth.signUpWith(Email) {
                this.email = email.trim()
                this.password = password
            }
            val hasActiveSession = SupabaseModule.client.auth.currentSessionOrNull() != null
            AuthActionResult(
                error = null,
                needsConfirmation = !hasActiveSession,
            )
        } catch (e: Exception) {
            AuthActionResult(error = SupabaseModule.describeError(e))
        }
    }

    suspend fun signOut() {
        runCatching { SupabaseModule.client.auth.signOut() }
        _state.value = AuthUiState(loading = false)
    }
}
