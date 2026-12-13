package com.mut2.feature.auth.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mut2.feature.auth.data.AuthRepository
import com.mut2.feature.auth.data.UsernameSuggester
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import javax.inject.Inject

enum class AuthMode { SignIn, SignUp, ForgotPassword }
enum class AuthError { Invalid, Generic }
enum class ProfileError {
    InvalidUsername,
    UsernameTaken,
    FirstNameRequired,
    BirthDateRequired,
    Underage,
    Generic,
}

/** Which screen the app should show before the main graph. */
enum class Gate { Checking, SignedOut, NeedsProfile, Ready }

/** Minimum age to use Mut2. Enforced in the UI and again before any write. */
const val MUT2_MIN_AGE = 18

private val USERNAME_REGEX = Regex("^[A-Za-z0-9._]{3,30}$")
private const val MAX_USERNAME_TRIES = 5

fun isValidUsername(value: String): Boolean = USERNAME_REGEX.matches(value.trim())

/** Whole years between [birthDate] and [today], using java.time.Period. */
fun ageOn(birthDate: LocalDate, today: LocalDate = LocalDate.now()): Int =
    Period.between(birthDate, today).years

data class AuthUiState(
    val mode: AuthMode = AuthMode.SignIn,
    val loading: Boolean = false,
    val error: AuthError? = null,
    val errorMessage: String? = null,
    val resetSent: Boolean = false,
    val confirmEmail: Boolean = false,
)

/** A new @username proposal. [serial] changes on every proposal so the UI applies each one once. */
data class UsernameSuggestion(val value: String, val serial: Int)

data class ProfileUiState(
    val loading: Boolean = false,
    val error: ProfileError? = null,
    val draftLoaded: Boolean = false,
    val suggestion: UsernameSuggestion? = null,
    val firstName: String = "",
    val lastName: String = "",
    val avatarUrl: String? = null,
    val birthDate: String? = null,
)

/** Everything the profile form collects, passed to [AuthViewModel.saveProfile]. */
data class ProfileForm(
    val username: String,
    val firstName: String,
    val lastName: String,
    val bio: String,
    val birthDate: LocalDate?,
    val avatarUri: Uri?,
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

    private var draftName: String = ""
    private var draftEmail: String? = null
    private var suggestionSerial: Int = 0

    init {
        viewModelScope.launch {
            repository.sessionStatus.collect { status ->
                if (status::class.simpleName == "NotAuthenticated" && com.mut2.core.network.AccountSession.inTransition) return@collect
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

    /**
     * Loads the existing profile and proposes a unique @username from the Google
     * display name (or the email prefix). Runs once per screen instance.
     */
    fun loadProfileDraft() {
        if (_profile.value.draftLoaded) return
        viewModelScope.launch {
            val snapshot = try {
                repository.loadSnapshot()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            draftName = snapshot?.fullName.orEmpty()
            draftEmail = snapshot?.email ?: repository.currentEmail()
            val parts = draftName.trim().split(Regex("\\s+"), limit = 2)
            val suggested = snapshot?.username?.takeIf { it.isNotBlank() }
                ?: suggestUniqueUsername(draftName, draftEmail)
            _profile.update {
                it.copy(
                    draftLoaded = true,
                    firstName = parts.getOrNull(0).orEmpty(),
                    lastName = parts.getOrNull(1).orEmpty(),
                    avatarUrl = snapshot?.avatarUrl,
                    birthDate = snapshot?.birthDate,
                    suggestion = UsernameSuggestion(suggested, ++suggestionSerial),
                )
            }
        }
    }

    /** Called by the refresh icon: proposes a new suffix that is not already taken. */
    fun regenerateUsername() {
        viewModelScope.launch {
            val next = suggestUniqueUsername(draftName, draftEmail)
            _profile.update { it.copy(suggestion = UsernameSuggestion(next, ++suggestionSerial)) }
        }
    }

    private suspend fun suggestUniqueUsername(fullName: String, email: String?): String {
        var candidate = UsernameSuggester.candidate(fullName, email)
        for (attempt in 1..MAX_USERNAME_TRIES) {
            if (!isTakenSafely(candidate)) return candidate
            candidate = UsernameSuggester.candidate(fullName, email)
        }
        return candidate
    }

    /** A failed lookup should not block the form, so it counts as "not taken". */
    private suspend fun isTakenSafely(username: String): Boolean = try {
        repository.isUsernameTaken(username)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    private fun validate(form: ProfileForm): ProfileError? {
        val birth = form.birthDate
        return when {
            !isValidUsername(form.username) -> ProfileError.InvalidUsername
            form.firstName.isBlank() -> ProfileError.FirstNameRequired
            birth == null -> ProfileError.BirthDateRequired
            ageOn(birth) < MUT2_MIN_AGE -> ProfileError.Underage
            else -> null
        }
    }

    /**
     * Validates the form, uploads the avatar if one was picked, and saves the profile.
     * Only called after the policy has been accepted on the last step.
     */
    fun saveProfile(form: ProfileForm) {
        validate(form)?.let { error ->
            _profile.update { it.copy(error = error) }
            return
        }
        val birth = form.birthDate ?: return
        viewModelScope.launch {
            _profile.update { it.copy(loading = true, error = null) }
            try {
                val username = form.username.trim()
                if (repository.isUsernameTaken(username)) {
                    _profile.update { it.copy(error = ProfileError.UsernameTaken) }
                    return@launch
                }
                val avatarUrl = form.avatarUri?.let { repository.uploadAvatar(it) }
                val fullName = listOf(form.firstName.trim(), form.lastName.trim())
                    .filter { it.isNotEmpty() }
                    .joinToString(" ")
                repository.completeProfile(
                    username = username,
                    fullName = fullName,
                    bio = form.bio.trim(),
                    birthDate = birth.toString(),
                    avatarUrl = avatarUrl,
                    acceptedAt = Instant.now().toString(),
                )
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
        viewModelScope.launch {
            runCatching { repository.signOut() }
            com.mut2.feature.auth.data.AuthSessionTracker.onSessionChanged("")
            _gate.value = Gate.SignedOut
        }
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
}
