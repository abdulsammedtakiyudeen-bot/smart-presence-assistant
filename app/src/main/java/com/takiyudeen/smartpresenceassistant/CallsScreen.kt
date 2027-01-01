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

data class CallRow(val id: Long, val number: String, val name: String?, val type: Int, val date: Long, val seconds: Long)

fun contactName(c: Context, number: String): String? = runCatching {
    if (number.isBlank()) null else c.contentResolver.query(
        Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
        arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
}.getOrNull()

fun loadCalls(c: Context): List<CallRow> = runCatching {
    val names = HashMap<String, String?>()
    val rows = mutableListOf<CallRow>()
    c.contentResolver.query(Calls.CONTENT_URI, arrayOf(Calls._ID, Calls.NUMBER, Calls.TYPE, Calls.DATE, Calls.DURATION),
        null, null, Calls.DATE + " DESC")?.use {
        while (rows.size < 300 && it.moveToNext()) {
            val n = it.getString(1) ?: ""
            rows.add(CallRow(it.getLong(0), n, names.getOrPut(n) { contactName(c, n) }, it.getInt(2), it.getLong(3), it.getLong(4)))
        }
    }
    rows.toList()
}.getOrDefault(emptyList())

fun placeCall(c: Context, number: String): String {
    val n = number.filter { it.isDigit() || it in "+*#" }
    if (!Regex("[+]?[0-9*#]{3,}").matches(n)) return "Enter a valid number."
    if (c.checkSelfPermission(CALL_PHONE) != 0) return "Allow the phone permission to call."
    return runCatching { c.getSystemService(TelecomManager::class.java).placeCall(Uri.fromParts("tel", n, null), null); "" }
        .getOrElse { "Android could not start the call." }
}

private fun addContact(c: Context, number: String) {
    runCatching { c.startActivity(Intent(ContactsContract.Intents.Insert.ACTION)
        .setType(ContactsContract.RawContacts.CONTENT_TYPE).putExtra(ContactsContract.Intents.Insert.PHONE, number)) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialPad(start: String = "", onKey: ((Char) -> Unit)? = null) {
    val c = LocalContext.current
    var number by remember { mutableStateOf(start) }
    var problem by remember { mutableStateOf("") }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { problem = placeCall(c, number) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(number, fontSize = 30.sp)
        "123456789*0#".chunked(3).forEach { line ->
            Row { line.forEach { key ->
                Box(Modifier.padding(5.dp).size(76.dp, 54.dp).background(Color(0xFF17181C), CircleShape).combinedClickable(
                    onClick = { number += key; onKey?.invoke(key) },
                    onLongClick = { if (key == '0') number += "+" }), Alignment.Center) { Text("$key", color = Color.White, fontSize = 24.sp) }
            } }
        }
        if (onKey == null) Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton({ addContact(c, number) }) { Text("Add contact") }
            Button({ ask.launch(CALL_PHONE) }) { Text("Call") }
            Text("⌫", Modifier.combinedClickable(onClick = { number = number.dropLast(1) }, onLongClick = { number = "" }).padding(20.dp), fontSize = 24.sp)
        }
        if (problem.isNotBlank()) Text(problem)
    }
}

@Composable
fun CallsScreen(modifier: Modifier, showSearch: Boolean = true, externalQuery: String = "", showDialPadButton: Boolean = true) {
    val c = LocalContext.current
    var allowed by remember { mutableStateOf(false) }
    var rows by remember { mutableStateOf(emptyList<CallRow>()) }
    var query by remember(externalQuery) { mutableStateOf(externalQuery) }
    var filter by remember { mutableStateOf(0) }
    var open by remember { mutableStateOf<Long?>(null) }
    var doomed by remember { mutableStateOf<CallRow?>(null) }
    var pad by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf("") }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    LaunchedEffect(Unit) { while (true) {
        val held = Build.VERSION.SDK_INT >= 29 && c.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_DIALER)
        allowed = held && c.checkSelfPermission(READ_CALL_LOG) == 0
        rows = if (allowed) withContext(Dispatchers.IO) { loadCalls(c) } else emptyList()
        delay(3000)
    } }
    Surface(modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
        Column(Modifier.padding(16.dp)) {
            if (Build.VERSION.SDK_INT >= 29) RoleRow("Default phone app", RoleManager.ROLE_DIALER)
            if (!allowed) {
                Text("Make this your phone app, then allow call history and contacts to see your calls.")
                Button({ ask.launch(arrayOf(READ_CALL_LOG, WRITE_CALL_LOG, READ_CONTACTS, CALL_PHONE)) }) { Text("Allow") }
            }
            if (showDialPadButton) TextButton({ pad = !pad }) { Text(if (pad) "Show recent calls" else "Open dial pad") }
            if (pad) DialPad() else {
                if (showSearch) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search names and numbers") })
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                    listOf("All" to 0, "Missed" to Calls.MISSED_TYPE, "Incoming" to Calls.INCOMING_TYPE,
                        "Outgoing" to Calls.OUTGOING_TYPE, "Rejected" to Calls.REJECTED_TYPE).forEach { (label, type) ->
                        FilterChip(filter == type, { filter = type }, { Text(label) })
                    }
                }
                if (problem.isNotBlank()) Text(problem)
                val shown = rows.filter { (filter == 0 || it.type == filter) && (it.number.contains(query) || it.name?.contains(query, true) == true) }
                if (allowed && shown.isEmpty()) Text("No calls to show.")
                LazyColumn { items(shown, key = { it.id }) { r ->
                    val title = r.name ?: r.number.ifBlank { "Private number" }
                    Column(Modifier.fillMaxWidth().clickable { open = if (open == r.id) null else r.id }.padding(vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(44.dp).background(Color(0xFF16305C), CircleShape), Alignment.Center) { Text(title.take(1)) }
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(title)
                                val (mark, tint) = when (r.type) { Calls.OUTGOING_TYPE -> "↗ Outgoing" to Color(0xFF3B8CFF)
                                    Calls.MISSED_TYPE -> "↙ Missed" to Color(0xFFFF5C5C); Calls.REJECTED_TYPE -> "✕ Rejected" to Color.Gray
                                    Calls.BLOCKED_TYPE -> "✕ Blocked" to Color.Gray; else -> "↙ Incoming" to Color(0xFF3CCB7F) }
                                Text(mark + " · " + java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault()).format(java.util.Date(r.date)) +
                                    (if (r.seconds > 0) " · " + android.text.format.DateUtils.formatElapsedTime(r.seconds) else ""), color = tint, fontSize = 12.sp)
                            }
                        }
                        if (open == r.id) Row(Modifier.horizontalScroll(rememberScrollState())) {
                            TextButton({ problem = placeCall(c, r.number) }) { Text("Call") }
                            TextButton({ runCatching { c.startActivity(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", r.number, null))) } }) { Text("Message") }
                            if (r.name == null) TextButton({ addContact(c, r.number) }) { Text("Save") }
                            TextButton({ doomed = r }) { Text("Delete") }
                        }
                    }
                } }
            }
        }
    }
    doomed?.let { r ->
        AlertDialog({ doomed = null }, title = { Text("Delete this call from history?") },
            confirmButton = { TextButton({
                runCatching { c.contentResolver.delete(Calls.CONTENT_URI, Calls._ID + "=?", arrayOf(r.id.toString())) }
                rows = rows - r; doomed = null }) { Text("Delete") } },
            dismissButton = { TextButton({ doomed = null }) { Text("Cancel") } })
    }
}
