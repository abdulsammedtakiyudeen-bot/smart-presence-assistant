package com.takiyudeen.smartpresenceassistant

import android.telecom.Call
import android.telecom.CallScreeningService

class SmartPresenceCallScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        val allowCall = CallResponse.Builder().build()

        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(callDetails, allowCall)
            return
        }

        if (!CallAssistantStore.isScreeningEnabled(this) ||
            CallAssistantStore.activeMode(this).equals("Available", ignoreCase = true)
        ) {
            respondToCall(callDetails, allowCall)
            return
        }

        val reject = CallAssistantStore.screeningAction(this) == "REJECT"
        val response = CallResponse.Builder()
            .setDisallowCall(reject)
            .setRejectCall(reject)
            .setSilenceCall(!reject)
            .build()

        // Respond promptly: Android requires a screening response within its deadline.
        respondToCall(callDetails, response)

        val caller = callDetails.handle?.schemeSpecificPart
            ?.takeIf { it.isNotBlank() } ?: "Unknown caller"
        val mode = CallAssistantStore.activeMode(this)
        val action = if (reject) "Rejected" else "Silenced"

        PresenceLocalStore.addHistory(
            this,
            "Incoming call screened",
            "$caller · $mode · $action. Call completion is not confirmed by call screening."
        )

        runCatching {
            PresenceNotifications.show(
                this,
                "Incoming call $action",
                "$caller · Presence: $mode"
            )
        }
    }
}
