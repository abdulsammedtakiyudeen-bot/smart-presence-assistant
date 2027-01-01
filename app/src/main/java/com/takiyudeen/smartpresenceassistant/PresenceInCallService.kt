package com.takiyudeen.smartpresenceassistant

import android.app.*
import android.content.Intent
import android.media.*
import android.os.*
import android.speech.tts.TextToSpeech
import android.telecom.*
import androidx.compose.runtime.mutableStateOf
import java.io.File

class PresenceInCallService : InCallService() {
    companion object {
        val call = mutableStateOf<Call?>(null)
        val state = mutableStateOf(0)
        val audio = mutableStateOf<CallAudioState?>(null)
        var service: PresenceInCallService? = null
        fun voiceFile(c: android.content.Context) = File(c.filesDir, "announcement.m4a")
    }
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var auto = false

    private val callback = object : Call.Callback() {
        override fun onStateChanged(c: Call, s: Int) {
            if (c == call.value) state.value = s
            if (s == Call.STATE_ACTIVE && auto) {
                auto = false
                @Suppress("DEPRECATION") setAudioRoute(CallAudioState.ROUTE_SPEAKER)
                handler.postDelayed({ play(c) }, 1500)
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onCallAudioStateChanged(s: CallAudioState) { super.onCallAudioStateChanged(s); audio.value = s }

    @Suppress("DEPRECATION")
    override fun onCallAdded(c: Call) {
        service = this; call.value = c; state.value = c.state
        c.registerCallback(callback)
        audio.value = callAudioState
        showScreen()
        if (c.state != Call.STATE_RINGING) startActivity(Intent(this, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        if (c.state == Call.STATE_RINGING && CallAssistantStore.activeMode(this) != "Available" &&
            CallAssistantStore.isScreeningEnabled(this) && voiceAnswerOn(this) && !isException(this, c.details.handle?.schemeSpecificPart)) {
            handler.postDelayed({
                if (c.state == Call.STATE_RINGING) { auto = true; c.answer(VideoProfile.STATE_AUDIO_ONLY) }
            }, 5000)
        }
    }

    @Suppress("DEPRECATION")
    override fun onCallRemoved(c: Call) {
        c.unregisterCallback(callback)
        val cause = c.details.disconnectCause
        if (cause?.code == DisconnectCause.ERROR) android.widget.Toast.makeText(this, cause.label ?: "Call failed", android.widget.Toast.LENGTH_LONG).show()
        handler.removeCallbacksAndMessages(null)
        player?.release(); player = null; tts?.shutdown(); tts = null; auto = false
        call.value = calls.firstOrNull(); state.value = call.value?.state ?: 0
        if (calls.isEmpty()) getSystemService(NotificationManager::class.java).cancel(71)
    }

    private fun play(c: Call) {
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        val file = voiceFile(this)
        if (file.exists()) {
            player = MediaPlayer().apply {
                setAudioAttributes(attrs); setDataSource(file.path); prepare()
                setOnCompletionListener { c.disconnect() }; start()
            }
        } else { // ready-made phone voice
            val text = CallAssistantStore.followUpMessage(this).ifBlank { "I can't answer now. I'll call you back." }
            tts = TextToSpeech(this) { status ->
                if (status != TextToSpeech.SUCCESS) return@TextToSpeech
                tts?.setAudioAttributes(attrs)
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "a")
                handler.postDelayed({ c.disconnect() }, 3000L + text.length * 90L)
            }
        }
    }

    private fun showScreen() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("calls", "Calls", NotificationManager.IMPORTANCE_HIGH)
            .apply { setSound(null, null) })
        val pi = PendingIntent.getActivity(this, 0,
            Intent(this, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        nm.notify(71, Notification.Builder(this, "calls").setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle("Call").setCategory(Notification.CATEGORY_CALL).setOngoing(true)
            .setContentIntent(pi).setFullScreenIntent(pi, true).build())
    }
}

fun voiceAnswerOn(c: android.content.Context) =
    AccountScopedPreferences.get(c, "call_voice").getBoolean("on", false)
