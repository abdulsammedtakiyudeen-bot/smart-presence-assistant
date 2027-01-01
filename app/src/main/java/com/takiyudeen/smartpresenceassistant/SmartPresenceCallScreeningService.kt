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

        if (isException(this, callDetails.handle?.schemeSpecificPart) ||
            !CallAssistantStore.isScreeningEnabled(this) ||
            CallAssistantStore.activeMode(this).equals("Available", ignoreCase = true)
        ) {
            respondToCall(callDetails, allowCall)
            return
        }

        val selectedAction = CallAssistantStore.screeningAction(this)
        val reject = selectedAction == "REJECT" && !voiceAnswerOn(this)
        val allow = selectedAction == "ANSWER" || voiceAnswerOn(this)
        val response = if (allow) {
            // CallScreeningService cannot answer a call. ANSWER is deliberately
            // pass-through here: let the phone ring normally without rejecting or silencing it.
            allowCall
        } else {
            CallResponse.Builder()
                .setDisallowCall(reject)
                .setRejectCall(reject)
                .setSilenceCall(!reject)
                .build()
        }

        // Respond promptly: Android requires a screening response within its deadline.
        respondToCall(callDetails, response)

        val callerNumber = callDetails.handle?.schemeSpecificPart
            ?.takeIf { it.isNotBlank() }
        val caller = callerNumber ?: "Unknown caller"
        val mode = CallAssistantStore.activeMode(this)
        val action = when {
            allow -> "Allowed to ring"
            reject -> "Rejected"
            else -> "Silenced"
        }

        PresenceLocalStore.addHistory(
            this,
            "Incoming call screened",
            "$caller · $mode · $action. Call completion is not confirmed by call screening."
        )

        // Only send an automatic reply when this app explicitly rejected the call.
        // A silenced call may still be answered, so sending an SMS then could be misleading.
        if (reject && callerNumber != null && AutoReply.send(this, callerNumber)) {
            PresenceLocalStore.addHistory(
                this,
                "Automatic SMS requested",
                "Android accepted the SMS send request for $caller. Delivery is not confirmed."
            )
        }

        runCatching {
            PresenceNotifications.show(
                this,
                "Incoming call $action",
                "$caller · Presence: $mode"
            )
        }
    }
}
