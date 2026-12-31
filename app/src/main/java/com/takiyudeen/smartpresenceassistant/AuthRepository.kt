
package com.takiyudeen.smartpresenceassistant

import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.OtpType
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import io.github.jan.supabase.auth.auth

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

    suspend fun signOut() {
        auth.signOut()
    }

    fun isLoggedIn(): Boolean {
        return auth.currentSessionOrNull() != null
    }
}
