package com.takiyudeen.smartpresenceassistant

import android.Manifest.permission.*
import android.content.*
import android.os.*
import android.telecom.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val CallBlue = Color(0xFF3988FF)
private val CallMuted = Color(0xFFB8C4D5)

class CallActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        val dialing = intent.action == Intent.ACTION_DIAL
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = CallBlue)) {
                Surface(Modifier.fillMaxSize(), color = Color.Black) {
                    val call = PresenceInCallService.call.value
                    if (call != null) InCall(call)
                    else if (dialing) Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.Center) {
                        DialPad(intent.data?.schemeSpecificPart ?: "")
                    } else LaunchedEffect(Unit) { finish() }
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
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val number = call.details.handle?.schemeSpecificPart ?: ""
    val name = remember(number) { contactName(c, number) } ?: "Unknown caller"
    val connectedAt = call.details.connectTimeMillis
    val status = when (state) {
        Call.STATE_RINGING -> "Incoming call"
        Call.STATE_DIALING, Call.STATE_CONNECTING -> "Calling…"
        Call.STATE_HOLDING -> "On hold"
        else -> if (connectedAt > 0) android.text.format.DateUtils.formatElapsedTime(((now - connectedAt) / 1000).coerceAtLeast(0)) else "Connecting…"
    }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF124D9B), Color(0xFF071B37), Color.Black)))
        .statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(32.dp))
        Surface(shape = CircleShape, color = Color(0xFF0B345D), modifier = Modifier.size(116.dp)) {
            Box(contentAlignment = Alignment.Center) { Text(name.take(1).uppercase(), color = Color(0xFFB7E6FF), fontSize = 48.sp, fontWeight = FontWeight.Bold) }
        }
        Spacer(Modifier.height(22.dp))
        Text(name, color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(5.dp))
        Text(number.ifBlank { "Private number" }, color = Color(0xFFD0D9E7), fontSize = 17.sp)
        Spacer(Modifier.height(12.dp))
        Text(status, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium)
        Text("Smart Presence · " + CallAssistantStore.activeMode(c), color = CallMuted, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        if (state == Call.STATE_SELECT_PHONE_ACCOUNT) {
            Text("Choose SIM", color = Color.White, fontWeight = FontWeight.Bold)
            val telecom = c.getSystemService(TelecomManager::class.java)
            runCatching { telecom.callCapablePhoneAccounts }.getOrDefault(emptyList()).forEach { sim ->
                OutlinedButton({ call.phoneAccountSelected(sim, false) }) { Text(telecom.getPhoneAccount(sim)?.label?.toString() ?: "SIM") }
            }
            TextButton({ call.disconnect() }) { Text("Cancel") }
        } else if (state == Call.STATE_RINGING) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                CallAction("Decline", Icons.Default.CallEnd, Color(0xFFE53935)) { call.reject(false, null) }
                CallAction("Answer", Icons.Default.Call, Color(0xFF20B76B)) { call.answer(VideoProfile.STATE_AUDIO_ONLY) }
            }
        } else {
            val muted = audio?.isMuted == true
            val route = audio?.route ?: CallAudioState.ROUTE_WIRED_OR_EARPIECE
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                CallAction(if (muted) "Unmute" else "Mute", if (muted) Icons.Default.Mic else Icons.Default.MicOff,
                    if (muted) CallBlue else Color(0xFF24364D)) { service?.setMuted(!muted) }
                CallAction("Keypad", Icons.Default.Dialpad, if (keys) CallBlue else Color(0xFF24364D)) { keys = !keys }
                CallAction("Speaker", Icons.Default.VolumeUp,
                    if (route == CallAudioState.ROUTE_SPEAKER) CallBlue else Color(0xFF24364D)) {
                    service?.setAudioRoute(if (route == CallAudioState.ROUTE_SPEAKER) CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_SPEAKER)
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                if (((audio?.supportedRouteMask ?: 0) and CallAudioState.ROUTE_BLUETOOTH) != 0)
                    CallAction("Bluetooth", Icons.Default.Bluetooth,
                        if (route == CallAudioState.ROUTE_BLUETOOTH) CallBlue else Color(0xFF24364D)) {
                        service?.setAudioRoute(if (route == CallAudioState.ROUTE_BLUETOOTH) CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_BLUETOOTH)
                    }
                if (call.details.can(Call.Details.CAPABILITY_HOLD))
                    CallAction(if (state == Call.STATE_HOLDING) "Resume" else "Hold", Icons.Default.Pause, Color(0xFF24364D)) {
                        if (state == Call.STATE_HOLDING) call.unhold() else call.hold()
                    }
                CallAction("End call", Icons.Default.CallEnd, Color(0xFFD92735)) { call.disconnect() }
            }
            if (keys) {
                Spacer(Modifier.height(12.dp))
                Surface(color = Color(0xFF101923), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(8.dp)) {
                        DialPad(onKey = { key ->
                            call.playDtmfTone(key)
                            Handler(Looper.getMainLooper()).postDelayed({ call.stopDtmfTone() }, 150)
                        })
                    }
                }
            }
        }
        Spacer(Modifier.weight(.7f))
    }
}

@Composable
private fun CallAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(onClick = onClick, shape = CircleShape, color = color, modifier = Modifier.size(62.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(26.dp)) }
        }
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
