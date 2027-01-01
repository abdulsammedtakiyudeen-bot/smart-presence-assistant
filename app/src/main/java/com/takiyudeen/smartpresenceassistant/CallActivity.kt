package com.takiyudeen.smartpresenceassistant

import android.net.Uri
import android.os.Bundle
import android.telecom.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp

class CallActivity : ComponentActivity() {
    @Suppress("DEPRECATION")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (android.os.Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        setContent {
            MaterialTheme { Surface(Modifier.fillMaxSize()) {
                Column(Modifier.padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    val call = PresenceInCallService.call.value
                    if (call == null) {
                        var n by remember { mutableStateOf(intent.data?.schemeSpecificPart ?: "") }
                        OutlinedTextField(n, { n = it }, label = { Text("Number") })
                        Button({ runCatching { getSystemService(TelecomManager::class.java)
                            .placeCall(Uri.fromParts("tel", n, null), null) } }) { Text("Call") }
                    } else {
                        Text(call.details.handle?.schemeSpecificPart ?: "Unknown")
                        if (PresenceInCallService.state.value == Call.STATE_RINGING)
                            Button({ call.answer(VideoProfile.STATE_AUDIO_ONLY) }) { Text("Answer") }
                        Button({ PresenceInCallService.service?.setAudioRoute(CallAudioState.ROUTE_SPEAKER) }) { Text("Speaker") }
                        Button({ call.disconnect() }) { Text("End / Decline") }
                    }
                }
            } }
        }
    }
}
