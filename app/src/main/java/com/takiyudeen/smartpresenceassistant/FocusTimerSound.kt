package com.takiyudeen.smartpresenceassistant

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * Short, system-generated cues for the focus timer.
 * No audio files, network access, or microphone permissions are required.
 */
object FocusTimerSound {
    fun playTick() {
        play(ToneGenerator.TONE_PROP_BEEP, 75, 20)
    }

    fun playCompletion() {
        play(ToneGenerator.TONE_PROP_ACK, 420, 35)
    }

    private fun play(tone: Int, durationMs: Int, volume: Int) {
        runCatching {
            val generator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, volume)
            if (generator.startTone(tone, durationMs)) {
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                    { runCatching { generator.release() } },
                    durationMs.toLong() + 100L
                )
            } else {
                generator.release()
            }
        }
    }
}
