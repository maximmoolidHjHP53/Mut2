package com.mut2.feature.auth.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mut2.feature.auth.data.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AuthMode { SignIn, SignUp, ForgotPassword }
enum class AuthError { Invalid, Generic }
enum class ProfileError { InvalidUsername, UsernameTaken, Generic }

/** Which screen the app should show before the main graph. */
enum class Gate { Checking, SignedOut, NeedsProfile, Ready }

data class AuthUiState(
    val mode: AuthMode = AuthMode.SignIn,
    val loading: Boolean = false,
    val error: AuthError? = null,
    val errorMessage: String? = null,
    val resetSent: Boolean = false,
    val confirmEmail: Boolean = false,
)

data class ProfileUiState(
    val loading: Boolean = false,
    val error: ProfileError? = null,
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val repository: AuthRepository,
) : ViewModel() {

    private val _auth = MutableStateFlow(AuthUiState())
    val auth: StateFlow<AuthUiState> = _auth.asStateFlow()

    private val _profile = MutableStateFlow(ProfileUiState())
    val profile: StateFlow<ProfileUiState> = _profile.asStateFlow()

    private val _gate = MutableStateFlow(Gate.Checking)
    val gate: StateFlow<Gate> = _gate.asStateFlow()

    init {
        viewModelScope.launch {
            repository.sessionStatus.collect { status ->
                when (status) {
                    is SessionStatus.Authenticated -> _gate.value = resolveAuthenticatedGate()
                    is SessionStatus.NotAuthenticated -> _gate.value = Gate.SignedOut
                    else -> Unit
                }
            }
        }
    }

    private suspend fun resolveAuthenticatedGate(): Gate = try {
        if (repository.needsProfileSetup()) Gate.NeedsProfile else Gate.Ready
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // If the profile check fails, ask for the profile rather than skip the gate.
        Gate.NeedsProfile
    }

    fun setMode(mode: AuthMode) {
        _auth.update { it.copy(mode = mode, error = null, errorMessage = null, resetSent = false, confirmEmail = false) }
    }

    fun showAuthError(message: String) {
        _auth.update { it.copy(error = AuthError.Generic, errorMessage = message) }
    }

    fun submit(email: String, password: String) {
        val cleanEmail = email.trim()
        val mode = _auth.value.mode
        val valid = cleanEmail.contains("@") &&
            (mode == AuthMode.ForgotPassword || password.length >= 6)
        if (!valid) {
            _auth.update { it.copy(error = AuthError.Invalid) }
            return
        }
        launchAuth {
            when (mode) {
                AuthMode.SignIn -> repository.signIn(cleanEmail, password)
                AuthMode.SignUp -> {
                    val needsConfirm = repository.signUp(cleanEmail, password)
                    _auth.update { it.copy(confirmEmail = needsConfirm) }
                }
                AuthMode.ForgotPassword -> {
                    repository.sendPasswordReset(cleanEmail)
                    _auth.update { it.copy(resetSent = true) }
                }
            }
        }
    }

    fun signInWithGoogle(idToken: String) {
        launchAuth { repository.signInWithGoogle(idToken) }
    }

    fun saveProfile(username: String, fullName: String, bio: String) {
        val cleanUsername = username.trim()
        if (!USERNAME_REGEX.matches(cleanUsername)) {
            _profile.update { it.copy(error = ProfileError.InvalidUsername) }
            return
        }
        viewModelScope.launch {
            _profile.update { it.copy(loading = true, error = null) }
            try {
                repository.completeProfile(cleanUsername, fullName.trim(), bio.trim())
                _gate.value = Gate.Ready
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val taken = e.message?.contains("duplicate", ignoreCase = true) == true
                _profile.update {
                    it.copy(error = if (taken) ProfileError.UsernameTaken else ProfileError.Generic)
                }
            } finally {
                _profile.update { it.copy(loading = false) }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch { repository.signOut() }
    }

    private fun launchAuth(block: suspend () -> Unit) {
        viewModelScope.launch {
            _auth.update { it.copy(loading = true, error = null, errorMessage = null) }
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _auth.update { it.copy(error = AuthError.Generic, errorMessage = e.message) }
            } finally {
                _auth.update { it.copy(loading = false) }
            }
        }
    }

    private companion object {
        val USERNAME_REGEX = Regex("^[A-Za-z0-9._]{3,30}$")
    }
}
