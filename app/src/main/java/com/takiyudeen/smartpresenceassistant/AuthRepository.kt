package com.takiyudeen.smartpresenceassistant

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
        val id = auth.currentUserOrNull()?.id ?: error("Please sign in first.")
        val path = "$id/avatar.jpg"
        SupabaseClient.client.storage.from("avatars").upload(path, bytes) { upsert = true }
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
