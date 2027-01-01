package com.takiyudeen.smartpresenceassistant

import android.Manifest.permission.*
import android.app.role.RoleManager
import android.content.*
import android.net.Uri
import android.os.*
import android.provider.CallLog.Calls
import android.provider.ContactsContract
import android.telecom.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

class CallActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        val dialing = intent.action == Intent.ACTION_DIAL
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF3B8CFF))) {
                Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
                    Column(Modifier.safeDrawingPadding().padding(20.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                        val call = PresenceInCallService.call.value
                        if (call != null) InCall(call)
                        else if (dialing) DialPad(intent.data?.schemeSpecificPart ?: "")
                        else LaunchedEffect(Unit) { finish() }
                    }
                }
            }
        }
    }
}

@Composable
private fun InCall(call: Call) {
    val c = LocalContext.current
    val service = PresenceInCallService.service
    val state = PresenceInCallService.state.value
    val audio = PresenceInCallService.audio.value
    var keys by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val number = call.details.handle?.schemeSpecificPart ?: ""
    val name = remember(number) { contactName(c, number) }
    Text(name ?: "Unknown caller", fontSize = 28.sp)
    Text(number.ifBlank { "Private number" })
    val since = call.details.connectTimeMillis
    Text(when (state) {
        Call.STATE_RINGING -> "Incoming call"
        Call.STATE_DIALING, Call.STATE_CONNECTING -> "Calling…"
        Call.STATE_HOLDING -> "On hold"
        else -> if (since > 0) android.text.format.DateUtils.formatElapsedTime(((now - since) / 1000).coerceAtLeast(0)) else "Call"
    })
    Text("Your mode: " + CallAssistantStore.activeMode(c), color = Color.Gray)
    Spacer(Modifier.height(24.dp))
    if (state == Call.STATE_SELECT_PHONE_ACCOUNT) {
        Text("Choose a SIM")
        val telecom = c.getSystemService(TelecomManager::class.java)
        runCatching { telecom.callCapablePhoneAccounts }.getOrDefault(emptyList()).forEach { sim ->
            Button({ call.phoneAccountSelected(sim, false) }) { Text(telecom.getPhoneAccount(sim)?.label?.toString() ?: "SIM") }
        }
        TextButton({ call.disconnect() }) { Text("Cancel") }
    } else if (state == Call.STATE_RINGING) Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Button({ call.answer(VideoProfile.STATE_AUDIO_ONLY) }) { Text("Answer") }
        Button({ call.reject(false, null) }, colors = ButtonDefaults.buttonColors(containerColor = Color.Red)) { Text("Reject") }
    } else {
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            val muted = audio?.isMuted == true
            val route = audio?.route
            FilterChip(muted, { service?.setMuted(!muted) }, { Text("Mute") })
            fun toggle(r: Int) { service?.setAudioRoute(if (route == r) CallAudioState.ROUTE_WIRED_OR_EARPIECE else r) }
            FilterChip(route == CallAudioState.ROUTE_SPEAKER, { toggle(CallAudioState.ROUTE_SPEAKER) }, { Text("Speaker") })
            if (((audio?.supportedRouteMask ?: 0) and CallAudioState.ROUTE_BLUETOOTH) != 0)
                FilterChip(route == CallAudioState.ROUTE_BLUETOOTH, { toggle(CallAudioState.ROUTE_BLUETOOTH) }, { Text("Bluetooth") })
            if (call.details.can(Call.Details.CAPABILITY_HOLD))
                FilterChip(state == Call.STATE_HOLDING, { if (state == Call.STATE_HOLDING) call.unhold() else call.hold() }, { Text("Hold") })
            FilterChip(keys, { keys = !keys }, { Text("Keypad") })
        }
        if (keys) DialPad(onKey = { call.playDtmfTone(it); Handler(Looper.getMainLooper()).postDelayed({ call.stopDtmfTone() }, 150) })
        Button({ call.disconnect() }, colors = ButtonDefaults.buttonColors(containerColor = Color.Red)) { Text("End call") }
    }
}
