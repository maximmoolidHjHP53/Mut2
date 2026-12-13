package com.mut2.feature.auth.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.mut2.core.network.MediaUrls
import com.mut2.core.network.StoragePaths
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

private const val AVATAR_BUCKET = "avatars"
private const val MAX_AVATAR_PX = 512
private const val AVATAR_JPEG_QUALITY = 85

@Serializable
data class ProfileDto(
    val id: String,
    val username: String? = null,
    @SerialName("full_name") val fullName: String? = null,
    val bio: String? = null,
    @SerialName("profile_image_url") val profileImageUrl: String? = null,
    @SerialName("birth_date") val birthDate: String? = null,
    @SerialName("profile_setup_completed") val profileSetupCompleted: Boolean = false,
)

@Serializable
private data class IdRow(val id: String)

/** What the profile screen pre-fills from the existing row and the signed-in account. */
data class ProfileSnapshot(
    val email: String?,
    val fullName: String,
    val username: String?,
    val avatarUrl: String?,
    val birthDate: String?,
)

/** Builds @username candidates such as "maxvillaflor_132" from a display name. */
object UsernameSuggester {
    private const val MAX_BASE_LENGTH = 24

    fun candidate(fullName: String, email: String?): String {
        val source = fullName.ifBlank { email?.substringBefore('@').orEmpty() }
        val base = source.lowercase()
            .filter { it in 'a'..'z' || it in '0'..'9' }
            .take(MAX_BASE_LENGTH)
            .ifEmpty { "mut2user" }
        return "${base}_${Random.nextInt(100, 1000)}"
    }
}

@Singleton
class AuthRepository @Inject constructor(
    private val supabase: SupabaseClient,
    @ApplicationContext private val context: Context,
) {
    init {
        AuthSessionTracker.cachedClient = supabase
        com.mut2.core.network.AccountSession.client = supabase
    }
    val sessionStatus: Flow<SessionStatus> = supabase.auth.sessionStatus

    fun currentUserId(): String? = supabase.auth.currentUserOrNull()?.id

    fun currentEmail(): String? = supabase.auth.currentUserOrNull()?.email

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

    /** Reads the existing profile row so the setup screen can pre-fill it. */
    suspend fun loadSnapshot(): ProfileSnapshot? {
        val id = currentUserId() ?: return null
        val row = supabase.from("profiles")
            .select { filter { eq("id", id) } }
            .decodeSingleOrNull<ProfileDto>()
            ?: return null
        return ProfileSnapshot(
            email = currentEmail(),
            fullName = row.fullName.orEmpty(),
            username = row.username,
            avatarUrl = row.profileImageUrl,
            birthDate = row.birthDate,
        )
    }

    /** True when another account already uses this username (case-insensitive). */
    suspend fun isUsernameTaken(username: String): Boolean {
        val me = currentUserId()
        val rows = supabase.from("profiles")
            .select(Columns.list("id")) {
                filter { eq("username_lower", username.lowercase()) }
            }
            .decodeList<IdRow>()
        return rows.any { it.id != me }
    }

    /**
     * Downscales the chosen photo to a square JPEG and uploads it to
     * avatars/{uid}/avatar.jpg, the path the Storage RLS policy allows.
     * Returns the public URL to store in profiles.profile_image_url.
     */
    suspend fun uploadAvatar(uri: Uri): String {
        val uid = currentUserId() ?: error("Not signed in")
        val bytes = withContext(Dispatchers.IO) { encodeAvatar(uri) }
        val path = "$uid/avatar_${System.currentTimeMillis()}.jpg"
        supabase.storage.from(AVATAR_BUCKET).upload(path, bytes) { upsert = true }
        return MediaUrls.publicUrl(path, AVATAR_BUCKET) ?: error("Missing avatar URL")
    }

    /** Decodes at a sample size close to 512px, center-crops to a square, and compresses to JPEG. */
    private fun encodeAvatar(uri: Uri): ByteArray {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val largest = maxOf(bounds.outWidth, bounds.outHeight, 1)
        var sample = 1
        while (largest / (sample * 2) >= MAX_AVATAR_PX) sample *= 2

        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val source = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("Could not read the selected photo")

        val side = minOf(source.width, source.height)
        val square = Bitmap.createBitmap(
            source,
            (source.width - side) / 2,
            (source.height - side) / 2,
            side,
            side,
        )
        val scaled = if (side > MAX_AVATAR_PX) {
            Bitmap.createScaledBitmap(square, MAX_AVATAR_PX, MAX_AVATAR_PX, true)
        } else {
            square
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, AVATAR_JPEG_QUALITY, out)
        return out.toByteArray()
    }

    suspend fun completeProfile(
        username: String,
        fullName: String,
        bio: String,
        birthDate: String,
        avatarUrl: String?,
        acceptedAt: String,
    ) {
        val id = currentUserId() ?: error("Not signed in")
        supabase.from("profiles").update({
            set("username", username)
            set("username_lower", username.lowercase())
            set("full_name", fullName)
            set("bio", bio)
            set("birth_date", birthDate)
            set("accepted_terms_at", acceptedAt)
            if (avatarUrl != null) set("profile_image_url", avatarUrl)
            set("profile_setup_completed", true)
        }) {
            filter { eq("id", id) }
        }
    }

    suspend fun signOut() {
        com.mut2.core.network.AccountSession.logoutCurrent(supabase)
    }
}
