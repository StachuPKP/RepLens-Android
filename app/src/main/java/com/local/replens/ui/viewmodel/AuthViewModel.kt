package com.local.replens.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.replens.data.network.SupabaseModule
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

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

    val state: StateFlow<AuthUiState> = if (!SupabaseModule.isConfigured) {
        kotlinx.coroutines.flow.MutableStateFlow(AuthUiState(loading = false))
    } else {
        SupabaseModule.client.auth.sessionStatus
            .map { status ->
                when (status) {
                    is SessionStatus.Initializing -> AuthUiState(loading = true)
                    is SessionStatus.Authenticated -> {
                        val user = status.session.user
                        AuthUiState(
                            loading = false,
                            userId = user?.id,
                            userEmail = user?.email,
                        )
                    }
                    else -> AuthUiState(loading = false)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = AuthUiState(loading = true),
            )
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
    }
}
