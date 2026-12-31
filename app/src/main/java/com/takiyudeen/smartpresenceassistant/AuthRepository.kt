
package com.takiyudeen.smartpresenceassistant

import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class UserProfile(
    val id: String,
    @SerialName("display_name")
    val displayName: String? = null,
    @SerialName("phone_number")
    val phoneNumber: String? = null,
    val profession: String? = null,
    val bio: String? = null,
    @SerialName("avatar_url")
    val avatarUrl: String? = null
)

object AuthRepository {

    private val auth = SupabaseClient.client.auth

    suspend fun signUp(
        name: String,
        email: String,
        password: String
    ) {
        auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
            data = buildJsonObject {
                put("display_name", name.trim())
            }
        }
    }

    suspend fun signIn(
        email: String,
        password: String
    ) {
        auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    suspend fun forgotPassword(email: String) {
        auth.resetPasswordForEmail(email.trim())
    }

    suspend fun resendVerification(email: String) {
        auth.resendEmail(
            type = OtpType.Email.SIGNUP,
            email = email.trim()
        )
    }

    suspend fun changePassword(newPassword: String) {
        auth.updateUser {
            password = newPassword
        }
    }

    suspend fun loadMyProfile(): UserProfile {
        val userId = auth.currentUserOrNull()?.id
            ?: throw IllegalStateException(
                "Please sign in to view your profile."
            )

        return SupabaseClient.client
            .from("profiles")
            .select {
                filter {
                    eq("id", userId)
                }
            }
            .decodeSingle<UserProfile>()
    }

    suspend fun updateMyProfile(
        displayName: String,
        phoneNumber: String,
        profession: String,
        bio: String
    ) {
        val userId = auth.currentUserOrNull()?.id
            ?: throw IllegalStateException(
                "Please sign in to update your profile."
            )

        SupabaseClient.client
            .from("profiles")
            .update({
                set("display_name", displayName.trim())
                set(
                    "phone_number",
                    phoneNumber.trim().ifBlank { null }
                )
                set(
                    "profession",
                    profession.trim().ifBlank { null }
                )
                set("bio", bio.trim().ifBlank { null })
            }) {
                filter {
                    eq("id", userId)
                }
            }
    }

    suspend fun signOut() {
        auth.signOut()
    }

    fun isLoggedIn(): Boolean {
        return auth.currentSessionOrNull() != null
    }
}
