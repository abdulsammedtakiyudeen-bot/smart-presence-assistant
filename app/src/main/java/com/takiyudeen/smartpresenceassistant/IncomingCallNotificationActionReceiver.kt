package com.takiyudeen.smartpresenceassistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telecom.Call

class IncomingCallNotificationActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_PICK = "com.takiyudeen.smartpresenceassistant.action.PICK_INCOMING_CALL"
        const val ACTION_REJECT = "com.takiyudeen.smartpresenceassistant.action.REJECT_INCOMING_CALL"
        const val ACTION_MESSAGE = "com.takiyudeen.smartpresenceassistant.action.MESSAGE_MISSED_CALL"
        const val ACTION_CALLBACK = "com.takiyudeen.smartpresenceassistant.action.CALLBACK_MISSED_CALL"
        const val EXTRA_NUMBER = "extra_missed_call_number"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val missedNumber = intent.getStringExtra(EXTRA_NUMBER).orEmpty()
        when (intent.action) {
            ACTION_MESSAGE -> {
                if (missedNumber.isNotBlank()) {
                    val sms = Intent(Intent.ACTION_SENDTO, android.net.Uri.fromParts("smsto", missedNumber, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(sms)
                }
                return
            }
            ACTION_CALLBACK -> {
                if (missedNumber.isNotBlank()) {
                    val dial = Intent(Intent.ACTION_DIAL, android.net.Uri.fromParts("tel", missedNumber, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(dial)
                }
                return
            }
        }
        val currentCall = PresenceInCallService.call.value ?: return
        if (currentCall.state != Call.STATE_RINGING) return

        when (intent.action) {
            ACTION_PICK -> currentCall.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY)
            ACTION_REJECT -> currentCall.reject(false, null)
        }
    }
}
