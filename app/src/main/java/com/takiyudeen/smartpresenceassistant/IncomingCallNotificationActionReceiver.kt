package com.takiyudeen.smartpresenceassistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telecom.Call

class IncomingCallNotificationActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_PICK = "com.takiyudeen.smartpresenceassistant.action.PICK_INCOMING_CALL"
        const val ACTION_REJECT = "com.takiyudeen.smartpresenceassistant.action.REJECT_INCOMING_CALL"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val currentCall = PresenceInCallService.call.value ?: return
        if (currentCall.state != Call.STATE_RINGING) return

        when (intent.action) {
            ACTION_PICK -> currentCall.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY)
            ACTION_REJECT -> currentCall.reject(false, null)
        }
    }
}
