package com.takiyudeen.smartpresenceassistant

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AvailabilitySettings(
    @SerialName("user_id") val userId: String,
    val mode: String = "Available",
    @SerialName("custom_message") val customMessage: String? = null,
    @SerialName("return_at") val returnAt: String? = null
)
object AvailabilityRepository {
    private val client = SupabaseClient.client
    suspend fun loadMyAvailability(): AvailabilitySettings {
        val id = client.auth.currentUserOrNull()?.id ?: error("Please sign in first.")
        return client.from("availability_settings").select { filter { eq("user_id", id) } }.decodeSingle()
    }
    suspend fun saveAvailability(mode: String, customMessage: String? = null, returnAt: String? = null) {
        val id = client.auth.currentUserOrNull()?.id ?: error("Please sign in first.")
        client.from("availability_settings").upsert(
            AvailabilitySettings(id, mode, customMessage, returnAt)
        )
    }
}
