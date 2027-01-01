package com.takiyudeen.smartpresenceassistant

import android.Manifest.permission.*
import android.app.role.RoleManager
import android.media.MediaRecorder
import android.os.Build
import android.content.*
import android.provider.Telephony
import androidx.compose.ui.graphics.Color
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

@Composable
fun CallExtras() {
    val c = LocalContext.current
    val prefs = AccountScopedPreferences.get(c, "call_voice")
    var tick by remember { mutableStateOf(0) }
    fun has(p: String) = c.checkSelfPermission(p) == 0
    fun dialer() = Build.VERSION.SDK_INT >= 29 &&
        c.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_DIALER)
    val role = rememberLauncherForActivityResult(StartActivityForResult()) {
        prefs.edit().putBoolean("on", dialer()).apply(); tick++ }
    val perms = rememberLauncherForActivityResult(RequestMultiplePermissions()) { tick++ }
    var rec by remember { mutableStateOf<MediaRecorder?>(null) }
    Column {
        key(tick) {
            Text("Saved contacts: " + if (has(READ_CONTACTS)) "covered" else "NOT covered", color = Color.White)
            Text("Reply to texts: " + if (has(RECEIVE_SMS) && has(SEND_SMS) && CallAssistantStore.wantsAutomaticSms(c))
                "ready" else "setup needed", color = Color.White)
            Text("Voice answer: " + if (dialer() && voiceAnswerOn(c) && has(RECORD_AUDIO)) "ready, test it" else "off", color = Color.White)
        }
        Button({ perms.launch(arrayOf(READ_CONTACTS, SEND_SMS, RECEIVE_SMS, RECORD_AUDIO, CALL_PHONE, "android.permission.POST_NOTIFICATIONS")) }) {
            Text("Allow contacts, SMS and audio") }
        Button({
            if (voiceAnswerOn(c)) { prefs.edit().putBoolean("on", false).apply(); tick++ }
            else if (Build.VERSION.SDK_INT >= 29) role.launch(
                c.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_DIALER))
        }) { Text("Turn voice answer on/off") }
        Button({
            val r = rec
            if (r == null) runCatching {
                @Suppress("DEPRECATION") val m = MediaRecorder()
                m.setAudioSource(MediaRecorder.AudioSource.MIC)
                m.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                m.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                m.setOutputFile(PresenceInCallService.voiceFile(c).path)
                m.prepare(); m.start(); rec = m
            } else { runCatching { r.stop() }; r.release(); rec = null }
        }) { Text(if (rec == null) "Record my voice" else "Stop recording") }
    }
}

class SmsReplyReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (CallAssistantStore.activeMode(c) == "Available") return
        val from = Telephony.Sms.Intents.getMessagesFromIntent(i).firstOrNull()?.originatingAddress ?: return
        if (AutoReply.send(c, from)) PresenceLocalStore.addHistory(c, "Automatic SMS requested", "Reply to a text from $from")
    }
}
