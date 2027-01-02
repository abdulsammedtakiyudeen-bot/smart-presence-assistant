package com.takiyudeen.smartpresenceassistant

import android.content.Intent
import android.net.Uri
import android.os.*
import android.provider.ContactsContract
import android.telecom.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.*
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
    var keypadOpen by remember { mutableStateOf(false) }
    var enteredDigits by remember { mutableStateOf("") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }

    val number = call.details.handle?.schemeSpecificPart ?: ""
    val name = remember(number) { contactName(context, number) } ?: "Unknown caller"
    val photo = remember(number) { callerPhotoUri(context, number) }
    val connectedAt = call.details.connectTimeMillis
    val duration = if (connectedAt > 0) android.text.format.DateUtils.formatElapsedTime(
        ((now - connectedAt) / 1000).coerceAtLeast(0)
    ) else "Connecting"
    val status = when (state) {
        Call.STATE_RINGING -> "Incoming call"
        Call.STATE_DIALING -> "Calling…"
        Call.STATE_CONNECTING -> "Connecting…"
        Call.STATE_HOLDING -> "On hold"
        Call.STATE_ACTIVE -> "Active call"
        else -> "Call"
    }
    val presence = CallAssistantStore.activeMode(context)
    val route = audio?.route ?: CallAudioState.ROUTE_WIRED_OR_EARPIECE
    val muted = audio?.isMuted == true
    val canHold = call.details.can(Call.Details.CAPABILITY_HOLD)
    val hasBluetooth = ((audio?.supportedRouteMask ?: 0) and CallAudioState.ROUTE_BLUETOOTH) != 0
    val background = Brush.verticalGradient(
        listOf(Color(0xFF050B1C), Color(0xFF101B3D), Color(0xFF17133D), Color(0xFF050B1C))
    )

    Column(
        Modifier.fillMaxSize().background(background).statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (keypadOpen) keypadOpen = false else (context as? ComponentActivity)?.finish() }) {
                Icon(if (keypadOpen) Icons.Default.Close else Icons.Default.ArrowBack,
                    if (keypadOpen) "Close keypad" else "Back", tint = Color.White)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("SMART PRESENCE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(if (keypadOpen) "IN-CALL KEYPAD" else "ACTIVE CALL", color = Color(0xFF8FA9D7), fontSize = 10.sp)
            }
            Spacer(Modifier.size(48.dp))
        }

        if (!keypadOpen) {
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(4.dp))
                Box(contentAlignment = Alignment.Center) {
                    Surface(shape = CircleShape, color = Color(0xFF214B91), modifier = Modifier.size(94.dp)) {}
                    if (photo != null) AsyncImage(model = photo, contentDescription = "Caller photo",
                        modifier = Modifier.size(84.dp).clip(CircleShape))
                    else Box(Modifier.size(84.dp).clip(CircleShape).background(Color(0xFF173B68)),
                        contentAlignment = Alignment.Center) {
                        Text(name.take(1).uppercase(), color = Color(0xFFBDEBFF), fontSize = 34.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(7.dp))
                Text(name, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(number.ifBlank { "Private number" }, color = CallMuted, fontSize = 14.sp)
                Text("$status  ·  $duration", color = Color(0xFF8EDBFF), fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp))

                // Animated visual waveform. This is decorative, not a live call-audio meter.
                val pulse = rememberInfiniteTransition(label = "call_wave")
                val phase by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing),
                    RepeatMode.Reverse), label = "wave_phase")
                val bars = listOf(12, 22, 34, 18, 42, 26, 15, 38, 24, 44, 18, 31, 14, 36, 20, 12, 29, 17, 38, 14, 24)
                Row(
                    Modifier.fillMaxWidth().height(43.dp).padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                ) {
                    bars.forEachIndexed { index, h ->
                        val factor = 0.55f + 0.45f * kotlin.math.abs(kotlin.math.sin((index * 0.7f + phase * 3.14f).toDouble())).toFloat()
                        Box(Modifier.padding(horizontal = 2.dp).width(4.dp).height((h * factor * 0.8f).dp)
                            .clip(RoundedCornerShape(5.dp)).background(if (index % 3 == 0) Color(0xFF9A8BFF) else Color(0xFF38BFFF)))
                    }
                }

                Surface(color = Color(0x33232F59), shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    Row(Modifier.padding(horizontal = 13.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, null, tint = Color(0xFF9A8BFF))
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Your presence · $presence", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Call recording", color = CallMuted, fontSize = 11.sp)
                        }
                        Text("Unavailable on this call", color = Color(0xFFFFD27A), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(15.dp))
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
                        CallAction("Decline", Icons.Default.CallEnd, Color(0xFFE53945)) { call.reject(false, null) }
                        CallAction("Answer", Icons.Default.Call, Color(0xFF168BFF)) { call.answer(VideoProfile.STATE_AUDIO_ONLY) }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        CallAction(if (muted) "Unmute" else "Mute",
                            if (muted) Icons.Default.Mic else Icons.Default.MicOff,
                            if (muted) CallBlue else CallTile) { service?.setMuted(!muted) }
                        CallAction("Keypad", Icons.Default.Dialpad, CallTile) {
                            enteredDigits = ""
                            keypadOpen = true
                        }
                        CallAction(if (route == CallAudioState.ROUTE_SPEAKER) "Speaker on" else "Speaker",
                            Icons.Default.VolumeUp, if (route == CallAudioState.ROUTE_SPEAKER) CallBlue else CallTile) {
                            service?.setAudioRoute(if (route == CallAudioState.ROUTE_SPEAKER)
                                CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_SPEAKER)
                        }
                        if (hasBluetooth) {
                            CallAction("Bluetooth", Icons.Default.Bluetooth,
                                if (route == CallAudioState.ROUTE_BLUETOOTH) CallBlue else CallTile) {
                                service?.setAudioRoute(if (route == CallAudioState.ROUTE_BLUETOOTH)
                                    CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_BLUETOOTH)
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        if (canHold) {
                            CallAction(if (state == Call.STATE_HOLDING) "Resume" else "Hold",
                                if (state == Call.STATE_HOLDING) Icons.Default.PlayArrow else Icons.Default.Pause,
                                if (state == Call.STATE_HOLDING) CallBlue else CallTile) {
                                if (state == Call.STATE_HOLDING) call.unhold() else call.hold()
                            }
                        }
                        CallAction("Message", Icons.Default.Message, CallTile) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)))
                            }
                        }
                        if (canHold) {
                            CallAction("Add call", Icons.Default.AddCall, CallTile) {
                                runCatching {
                                    call.hold()
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", "", null)))
                                }
                            }
                        }
                        CallAction("End call", Icons.Default.CallEnd, Color(0xFFE52335)) { call.disconnect() }
                    }
                    if (canHold) {
                        Text("Add call opens your phone dialer; merging calls depends on your carrier and phone.",
                            color = Color(0xFF8296B9), fontSize = 9.sp,
                            modifier = Modifier.padding(top = 7.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        } else {
            Column(
                Modifier.fillMaxWidth().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("$number  ·  $duration", color = Color(0xFF8EDBFF), fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Surface(color = Color(0xFF101C3B), shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(enteredDigits.ifBlank { "Enter numbers" }, Modifier.weight(1f),
                            color = Color.White, fontSize = 19.sp, maxLines = 1)
                        IconButton(onClick = { enteredDigits = enteredDigits.dropLast(1) },
                            modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Backspace, "Delete last digit", tint = Color(0xFF9BCFFF))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                val keypadRows = listOf("123", "456", "789", "*0#")
                keypadRows.forEach { row ->
                    Row(Modifier.widthIn(max = 280.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { digit ->
                            Surface(onClick = {
                                enteredDigits += digit
                                call.playDtmfTone(digit)
                                Handler(Looper.getMainLooper()).postDelayed({ call.stopDtmfTone() }, 120)
                            }, color = Color(0xFF172A50), shape = CircleShape,
                                modifier = Modifier.weight(1f).height(43.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(digit.toString(), color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = { keypadOpen = false }, modifier = Modifier.fillMaxWidth().height(42.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF168BFF)),
                    shape = RoundedCornerShape(13.dp)) {
                    Icon(Icons.Default.Check, null)
                    Spacer(Modifier.width(7.dp))
                    Text("Done", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(5.dp))
            }
        }
    }
}

@Composable
private fun CallAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(onClick = onClick, shape = CircleShape, color = color, modifier = Modifier.size(56.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(25.dp))
            }
        }
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}
