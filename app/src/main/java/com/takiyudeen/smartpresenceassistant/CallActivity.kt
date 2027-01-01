package com.takiyudeen.smartpresenceassistant

import android.content.Intent
import android.net.Uri
import android.os.*
import android.provider.ContactsContract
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

private val CallBlue = Color(0xFF3988FF)
private val CallMuted = Color(0xFFB8C4D5)
private val CallTile = Color(0xFF17264A)

class CallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

private fun callerPhotoUri(context: android.content.Context, number: String): Uri? = runCatching {
    if (number.isBlank() || context.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return@runCatching null
    context.contentResolver.query(
        Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
        arrayOf(ContactsContract.PhoneLookup.PHOTO_URI), null, null, null
    )?.use { if (it.moveToFirst()) it.getString(0)?.let(Uri::parse) else null }
}.getOrNull()

@Composable
private fun InCall(call: Call) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val service = PresenceInCallService.service
    val state = PresenceInCallService.state.value
    val audio = PresenceInCallService.audio.value
    var keys by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val number = call.details.handle?.schemeSpecificPart ?: ""
    val name = remember(number) { contactName(context, number) } ?: "Unknown caller"
    val photo = remember(number) { callerPhotoUri(context, number) }
    val connectedAt = call.details.connectTimeMillis
    val status = when (state) {
        Call.STATE_RINGING -> "Incoming call"
        Call.STATE_DIALING -> "Calling…"
        Call.STATE_CONNECTING -> "Connecting…"
        Call.STATE_HOLDING -> "On hold"
        Call.STATE_ACTIVE -> if (connectedAt > 0) android.text.format.DateUtils.formatElapsedTime(((now - connectedAt) / 1000).coerceAtLeast(0)) else "Connected"
        else -> "Call"
    }
    val presence = CallAssistantStore.activeMode(context)
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF07143D), Color(0xFF15104B), Color(0xFF07152F))))
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { (context as? ComponentActivity)?.finish() }) { Icon(Icons.Default.ArrowBack, "Back", tint = Color.White) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Smart Presence", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Caller", color = CallMuted, fontSize = 11.sp)
            }
            IconButton(onClick = { keys = !keys }) { Icon(Icons.Default.MoreVert, "More", tint = Color.White) }
        }
        Spacer(Modifier.height(18.dp))
        Box(contentAlignment = Alignment.Center) {
            Surface(shape = CircleShape, color = Color(0xFF254B9B), modifier = Modifier.size(126.dp)) {}
            if (photo != null) AsyncImage(model = photo, contentDescription = "Caller photo",
                modifier = Modifier.size(108.dp).clip(CircleShape))
            else Box(Modifier.size(108.dp).clip(CircleShape).background(Color(0xFF16446D)), contentAlignment = Alignment.Center) {
                Text(name.take(1).uppercase(), color = Color(0xFFBFEAFF), fontSize = 46.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(name, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(number.ifBlank { "Private number" }, color = CallMuted, fontSize = 16.sp)
        Spacer(Modifier.height(14.dp))
        Surface(color = Color(0x442C4A91), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).background(if (presence == "Available") Color(0xFF42D69A) else Color(0xFFFFC45C), CircleShape))
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text("Your presence · $presence", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(if (presence == "Available") "You're available for calls" else "Your selected mode is active",
                        color = CallMuted, fontSize = 11.sp)
                }
                Icon(Icons.Default.AutoAwesome, null, tint = Color(0xFF72D9F4))
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(status, color = Color.White, fontSize = if (state == Call.STATE_ACTIVE) 25.sp else 18.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.weight(1f))
        if (state == Call.STATE_SELECT_PHONE_ACCOUNT) {
            Text("Choose SIM", color = Color.White, fontWeight = FontWeight.Bold)
            val telecom = context.getSystemService(TelecomManager::class.java)
            runCatching { telecom.callCapablePhoneAccounts }.getOrDefault(emptyList()).forEach { sim ->
                OutlinedButton({ call.phoneAccountSelected(sim, false) }) {
                    Text(telecom.getPhoneAccount(sim)?.label?.toString() ?: "SIM")
                }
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
                    if (muted) CallBlue else CallTile) { service?.setMuted(!muted) }
                CallAction("Keypad", Icons.Default.Dialpad, if (keys) CallBlue else CallTile) { keys = !keys }
                CallAction("Speaker", Icons.Default.VolumeUp,
                    if (route == CallAudioState.ROUTE_SPEAKER) CallBlue else CallTile) {
                    service?.setAudioRoute(if (route == CallAudioState.ROUTE_SPEAKER) CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_SPEAKER)
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                CallAction("Add call", Icons.Default.PersonAdd, CallTile) {
                    if (call.details.can(Call.Details.CAPABILITY_HOLD)) call.hold()
                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                CallAction("End", Icons.Default.CallEnd, Color(0xFFE52335)) { call.disconnect() }
                if (((audio?.supportedRouteMask ?: 0) and CallAudioState.ROUTE_BLUETOOTH) != 0) {
                    CallAction("Bluetooth", Icons.Default.Bluetooth,
                        if (route == CallAudioState.ROUTE_BLUETOOTH) CallBlue else CallTile) {
                        service?.setAudioRoute(if (route == CallAudioState.ROUTE_BLUETOOTH) CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_BLUETOOTH)
                    }
                } else Spacer(Modifier.size(76.dp))
            }
            if (call.details.can(Call.Details.CAPABILITY_HOLD)) {
                TextButton(onClick = { if (state == Call.STATE_HOLDING) call.unhold() else call.hold() }) {
                    Text(if (state == Call.STATE_HOLDING) "Resume call" else "Hold call", color = CallMuted)
                }
            }
            if (keys) {
                Surface(color = Color(0xFF111B39), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(8.dp)) {
                        DialPad(onKey = { key ->
                            call.playDtmfTone(key)
                            Handler(Looper.getMainLooper()).postDelayed({ call.stopDtmfTone() }, 150)
                        })
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun CallAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Surface(onClick = onClick, shape = CircleShape, color = color, modifier = Modifier.size(64.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(27.dp))
            }
        }
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
