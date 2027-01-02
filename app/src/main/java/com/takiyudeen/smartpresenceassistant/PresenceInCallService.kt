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
            if (c == call.value) {
                state.value = s
                showScreen(c)
            }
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
        if (cause?.code == DisconnectCause.MISSED &&
            c.details.callDirection == Call.Details.DIRECTION_INCOMING
        ) {
            showMissedCall(c)
        }
        if (calls.isEmpty()) getSystemService(NotificationManager::class.java).cancel(71)
    }

    private fun showMissedCall(missed: Call) {
        val number = missed.details.handle?.schemeSpecificPart.orEmpty()
        val (callerName, callerPhoto) = lookupIncomingCaller(number)
        val time = java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault())
            .format(java.util.Date())
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("missed_calls", "Missed calls", NotificationManager.IMPORTANCE_HIGH)
                .apply { lockscreenVisibility = Notification.VISIBILITY_PRIVATE }
        )

        val messageIntent = PendingIntent.getBroadcast(
            this, 7201,
            Intent(this, IncomingCallNotificationActionReceiver::class.java)
                .setAction(IncomingCallNotificationActionReceiver.ACTION_MESSAGE)
                .putExtra(IncomingCallNotificationActionReceiver.EXTRA_NUMBER, number),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val callbackIntent = PendingIntent.getBroadcast(
            this, 7202,
            Intent(this, IncomingCallNotificationActionReceiver::class.java)
                .setAction(IncomingCallNotificationActionReceiver.ACTION_CALLBACK)
                .putExtra(IncomingCallNotificationActionReceiver.EXTRA_NUMBER, number),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val details = if (number.isBlank()) "Today, $time" else "$number · Today, $time"
        val builder = Notification.Builder(this, "missed_calls")
            .setSmallIcon(android.R.drawable.sym_call_missed)
            .setContentTitle("$callerName · Missed call")
            .setContentText(details)
            .setStyle(
                Notification.BigTextStyle()
                    .setBigContentTitle("$callerName · Missed call")
                    .bigText(details)
            )
            .setCategory(Notification.CATEGORY_MISSED_CALL)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setOngoing(false)
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_menu_send, "Message", messageIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.sym_action_call, "Call Back", callbackIntent
                ).build()
            )
        if (callerPhoto != null) builder.setLargeIcon(callerPhoto)
        manager.notify(72, builder.build())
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
        val activeCall = call.value ?: return
        showScreen(activeCall)
    }

    private fun showScreen(c: Call) {
        val number = c.details.handle?.schemeSpecificPart.orEmpty()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("calls", "Calls", NotificationManager.IMPORTANCE_HIGH)
                .apply { setSound(null, null); lockscreenVisibility = Notification.VISIBILITY_PUBLIC }
        )

        val openCall = PendingIntent.getActivity(
            this, 0,
            Intent(this, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val incoming = c.details.callDirection == Call.Details.DIRECTION_INCOMING
        val caller = lookupIncomingCaller(number)
        val callerName = caller.first
        val callerPhoto = caller.second

        val builder = Notification.Builder(this, "calls")
            .setSmallIcon(
                if (incoming) android.R.drawable.sym_call_incoming
                else android.R.drawable.sym_action_call
            )
            .setCategory(Notification.CATEGORY_CALL)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openCall)

        if (incoming) {
            val pickIntent = PendingIntent.getBroadcast(
                this, 7101,
                Intent(this, IncomingCallNotificationActionReceiver::class.java)
                    .setAction(IncomingCallNotificationActionReceiver.ACTION_PICK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val rejectIntent = PendingIntent.getBroadcast(
                this, 7102,
                Intent(this, IncomingCallNotificationActionReceiver::class.java)
                    .setAction(IncomingCallNotificationActionReceiver.ACTION_REJECT),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder
                .setContentTitle(callerName)
                .setContentText(if (number.isBlank()) "Incoming call" else "$number · Incoming call")
                .setTicker("Incoming call from $callerName")
                .setFullScreenIntent(openCall, true)
                .addAction(
                    Notification.Action.Builder(
                        android.R.drawable.sym_action_call, "Pick", pickIntent
                    ).build()
                )
                .addAction(
                    Notification.Action.Builder(
                        android.R.drawable.sym_call_missed, "Reject", rejectIntent
                    ).build()
                )
        } else {
            val displayName = callerName.takeIf { it != "Unknown caller" }
            val title = displayName?.let { "Calling $it" } ?: "Calling"
            builder
                .setContentTitle(title)
                .setContentText(number.ifBlank { "Outgoing call" })
                .setTicker(if (number.isBlank()) "Calling" else "Calling $number")
                .setFullScreenIntent(null, false)
        }

        if (callerPhoto != null) builder.setLargeIcon(callerPhoto)
        manager.notify(71, builder.build())
    }

    private fun lookupIncomingCaller(number: String): Pair<String, android.graphics.Bitmap?> {
        if (number.isBlank() ||
            checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return "Unknown caller" to null

        return runCatching {
            val lookupUri = android.net.Uri.withAppendedPath(
                android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                android.net.Uri.encode(number)
            )
            contentResolver.query(
                lookupUri,
                arrayOf(
                    android.provider.ContactsContract.PhoneLookup.DISPLAY_NAME,
                    android.provider.ContactsContract.PhoneLookup.PHOTO_URI
                ),
                null, null, null
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use "Unknown caller" to null
                val name = cursor.getString(0)?.takeIf { it.isNotBlank() } ?: "Unknown caller"
                val photoUri = cursor.getString(1)
                val photo = photoUri?.let { uri ->
                    contentResolver.openInputStream(android.net.Uri.parse(uri))?.use {
                        android.graphics.BitmapFactory.decodeStream(it)
                    }
                }
                name to photo
            } ?: ("Unknown caller" to null)
        }.getOrElse { "Unknown caller" to null }
    }
}

fun voiceAnswerOn(c: android.content.Context) =
    AccountScopedPreferences.get(c, "call_voice").getBoolean("on", false)
