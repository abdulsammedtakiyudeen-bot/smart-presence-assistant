package com.takiyudeen.smartpresenceassistant

import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private class Need(val name: String, val why: String, val ok: Boolean, val permissions: List<String> = emptyList())

@Composable
fun ActivationCard(mode: String) {
    val c = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1500); tick++ } }
    fun has(p: String) = c.checkSelfPermission(p) == 0
    val roles = if (Build.VERSION.SDK_INT >= 29) c.getSystemService(RoleManager::class.java) else null
    val needs = remember(tick) {
        buildList {
            add(Need("Contacts", "so saved callers are handled too", has("android.permission.READ_CONTACTS"), listOf("android.permission.READ_CONTACTS")))
            add(Need("Call screening role", "so Android lets this app silence or reject calls",
                Build.VERSION.SDK_INT >= 29 && roles?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true))
            val sms = listOf("android.permission.SEND_SMS", "android.permission.RECEIVE_SMS")
            add(Need("SMS", "to send your replies (uses SMS credit)", sms.all { has(it) }, sms))
            if (Build.VERSION.SDK_INT >= 33) add(Need("Notifications", "to tell you what was handled",
                has("android.permission.POST_NOTIFICATIONS"), listOf("android.permission.POST_NOTIFICATIONS")))
        }
    }
    val missing = needs.firstOrNull { !it.ok }
    var next by remember { mutableIntStateOf(0) }
    fun returned(granted: Boolean) {
        tick++
        if (granted) next++ else { running = false; problem = "Access was not granted. If Android blocks it, open app info and allow restricted settings." }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> returned(r.values.all { it }) }
    val role = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> returned(r.resultCode == android.app.Activity.RESULT_OK) }
    LaunchedEffect(next, running) {
        if (!running) return@LaunchedEffect
        tick++
        kotlinx.coroutines.delay(1600)
        val step = needs.firstOrNull { it.permissions.isNotEmpty() && !it.permissions.all { p -> has(p) } }
        val roleOk = Build.VERSION.SDK_INT >= 29 && roles?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        when {
            step != null -> ask.launch(step.permissions.toTypedArray())
            !roleOk && Build.VERSION.SDK_INT >= 29 -> role.launch(roles!!.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
            roleOk -> {
                CallAssistantStore.setScreeningEnabled(c, true)
                CallAssistantStore.setWantsAutomaticSms(c, true)
                running = false; tick++
            }
            else -> { running = false; problem = "Call screening needs Android 10 or newer." }
        }
    }
    val enabled = remember(tick) { CallAssistantStore.isScreeningEnabled(c) }
    val state = when {
        missing == null && enabled -> if (mode == "Available") "Ready" else "Active"
        needs.none { it.ok } && !enabled -> "Not configured"
        missing != null -> "Permission required"
        else -> "Setup incomplete"
    }
    Surface(color = Color(0xFF1B2940), contentColor = Color.White, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(6.dp)) {
            Text("Status: $state", style = MaterialTheme.typography.titleLarge)
            needs.forEach { Text((if (it.ok) "✓ " else "✗ ") + it.name + ": " + it.why) }
            if (state != "Active" && state != "Ready")
                Button({ problem = ""; running = true; next++ }, enabled = !running) { Text("Activate") }
            else Text(if (mode == "Available") "Choose a mode to start handling calls." else "Handling calls for $mode mode.")
            if (problem.isNotBlank()) {
                Text(problem)
                TextButton({ c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName))) }) { Text("Open app info") }
            }
        }
    }
}
