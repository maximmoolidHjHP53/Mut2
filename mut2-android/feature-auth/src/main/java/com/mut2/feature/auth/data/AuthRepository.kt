package com.mut2.feature.auth.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class ProfileDto(
    val id: String,
    val username: String? = null,
    @SerialName("full_name") val fullName: String = "",
    val bio: String = "",
    @SerialName("profile_setup_completed") val profileSetupCompleted: Boolean = false,
)

@Singleton
class AuthRepository @Inject constructor(
    private val supabase: SupabaseClient,
) {
    val sessionStatus: Flow<SessionStatus> = supabase.auth.sessionStatus

    fun currentUserId(): String? = supabase.auth.currentUserOrNull()?.id

    suspend fun signIn(email: String, password: String) {
        supabase.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
    }

    /** Returns true when the account needs email confirmation before a session exists. */
    suspend fun signUp(email: String, password: String): Boolean {
        supabase.auth.signUpWith(Email) {
            this.email = email
            this.password = password
        }
        return supabase.auth.currentSessionOrNull() == null
    }

    suspend fun sendPasswordReset(email: String) {
        supabase.auth.resetPasswordForEmail(email)
    }

    suspend fun signInWithGoogle(token: String) {
        supabase.auth.signInWith(IDToken) {
            this.idToken = token
            provider = Google
        }
    }

    /** True when the profile is missing or profile_setup_completed is false. */
    suspend fun needsProfileSetup(): Boolean {
        val id = currentUserId() ?: return false
        val row = supabase.from("profiles")
            .select { filter { eq("id", id) } }
            .decodeSingleOrNull<ProfileDto>()
        return row == null || !row.profileSetupCompleted
    }

    suspend fun completeProfile(username: String, fullName: String, bio: String) {
        val id = currentUserId() ?: error("Not signed in")
        supabase.from("profiles").update({
            set("username", username)
            set("username_lower", username.lowercase())
            set("full_name", fullName)
            set("bio", bio)
            set("profile_setup_completed", true)
        }) {
            filter { eq("id", id) }
        }
    }

    suspend fun signOut() {
        supabase.auth.signOut()
    }
}
