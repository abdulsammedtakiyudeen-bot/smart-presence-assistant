package com.takiyudeen.smartpresenceassistant

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class UserProfile(
    val id: String,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("phone_number") val phoneNumber: String? = null,
    val profession: String? = null,
    val bio: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null
)

object AuthRepository {
    private val auth = SupabaseClient.client.auth
    suspend fun signUp(name: String, email: String, password: String) {
        auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
            data = buildJsonObject { put("display_name", name.trim()) }
        }
    }
    suspend fun signIn(email: String, password: String) {
        auth.signInWith(Email) { this.email = email.trim(); this.password = password }
    }
    suspend fun forgotPassword(email: String) { auth.resetPasswordForEmail(email.trim()) }
    suspend fun resendVerification(email: String) {
        auth.resendEmail(type = OtpType.Email.SIGNUP, email = email.trim())
    }
    suspend fun changePassword(newPassword: String) { auth.updateUser { password = newPassword } }
    suspend fun loadMyProfile(): UserProfile {
        val id = auth.currentUserOrNull()?.id ?: error("Please sign in first.")
        return SupabaseClient.client.from("profiles").select { filter { eq("id", id) } }.decodeSingle()
    }
    suspend fun uploadMyAvatar(bytes: ByteArray): UserProfile {
        require(bytes.isNotEmpty()) { "The selected image is empty." }
        require(bytes.size <= 5 * 1024 * 1024) { "Choose a profile photo smaller than 5 MB." }

        // The storage path ends in .jpg, so normalize PNG/WebP/other picked images
        // to real JPEG bytes before uploading. This keeps the file extension and
        // the encoded image format consistent.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "This image format could not be opened. Please choose another photo."
        }
        var sampleSize = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > 1280) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: error("Could not process the selected profile photo.")
        val jpegBytes = try {
            ByteArrayOutputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output)) {
                    "Could not prepare the profile photo."
                }
                output.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
        require(jpegBytes.size <= 5 * 1024 * 1024) {
            "The processed profile photo is too large. Please choose a smaller image."
        }

        val id = auth.currentUserOrNull()?.id ?: error("Please sign in first.")
        val path = "$id/avatar.jpg"
        SupabaseClient.client.storage.from("avatars").upload(path, jpegBytes) { upsert = true }
        val url = SupabaseClient.client.storage.from("avatars").publicUrl(path) + "?v=" + System.currentTimeMillis()
        SupabaseClient.client.from("profiles").update({ set("avatar_url", url) }) { filter { eq("id", id) } }
        return loadMyProfile()
    }
    suspend fun updateMyProfile(displayName: String, phoneNumber: String, profession: String, bio: String) {
        val id = auth.currentUserOrNull()?.id ?: error("Please sign in first.")
        SupabaseClient.client.from("profiles").update({
            set("display_name", displayName.trim())
            set("phone_number", phoneNumber.trim().ifBlank { null })
            set("profession", profession.trim().ifBlank { null })
            set("bio", bio.trim().ifBlank { null })
        }) { filter { eq("id", id) } }
    }
    suspend fun signOut() { auth.signOut() }
    fun currentUserId(): String? = auth.currentUserOrNull()?.id
    fun isLoggedIn(): Boolean = auth.currentSessionOrNull() != null
}
