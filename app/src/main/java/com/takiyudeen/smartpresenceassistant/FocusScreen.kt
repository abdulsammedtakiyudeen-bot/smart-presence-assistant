package com.takiyudeen.smartpresenceassistant

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*

@Composable
fun FocusFullScreen(seconds: Int, total: Int, task: String?, paused: Boolean, sound: Boolean,
    onSound: (Boolean) -> Unit, onPause: () -> Unit, onResume: () -> Unit, onEnd: () -> Unit, onHide: () -> Unit) {
    Dialog(onHide, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF101827), contentColor = Color.White) {
            Column(Modifier.padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                Text(task ?: "Focus session", fontSize = 22.sp)
                Box(Modifier.padding(32.dp).size(240.dp), Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val line = Stroke(14.dp.toPx())
                        drawArc(Color(0xFF1C293B), 0f, 360f, false, style = line)
                        val done = 1f - seconds.toFloat() / total.coerceAtLeast(1)
                        drawArc(Color(0xFF42D6C4), -90f, 360f * done.coerceIn(0f, 1f), false, style = line)
                    }
                    Text("%02d:%02d".format(seconds / 60, seconds % 60), fontSize = 48.sp)
                }
                Button(if (paused) onResume else onPause) { Text(if (paused) "Resume" else "Pause") }
                OutlinedButton(onEnd) { Text("End session") }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Finish sound  "); Switch(sound, onSound)
                }
                TextButton(onHide) { Text("Hide timer") }
            }
        }
    }
}
