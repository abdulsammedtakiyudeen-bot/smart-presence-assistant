package com.takiyudeen.smartpresenceassistant

import android.Manifest.permission.*
import android.app.role.RoleManager
import android.content.*
import android.net.Uri
import android.os.*
import android.provider.CallLog.Calls
import android.provider.ContactsContract
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import kotlinx.coroutines.*

data class CallRow(val id: Long, val number: String, val name: String?, val type: Int, val date: Long, val seconds: Long)

fun contactName(c: Context, number: String): String? = runCatching {
    if (number.isBlank()) null else c.contentResolver.query(
        Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
        arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
}.getOrNull()

private fun contactPhoto(c: Context, number: String): Uri? = runCatching {
    if (number.isBlank() || c.checkSelfPermission(READ_CONTACTS) != 0) return@runCatching null
    c.contentResolver.query(
        Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
        arrayOf(ContactsContract.PhoneLookup.PHOTO_URI), null, null, null
    )?.use { if (it.moveToFirst()) it.getString(0)?.let(Uri::parse) else null }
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

fun placeCall(c: Context, number: String, account: PhoneAccountHandle? = null): String {
    val n = number.filter { it.isDigit() || it in "+*#" }
    if (!Regex("[+]?[0-9*#]{3,}").matches(n)) return "Enter a valid number."
    if (c.checkSelfPermission(CALL_PHONE) != 0) return "Allow the phone permission to call."
    return runCatching {
        val extras = Bundle().apply { if (account != null) putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, account) }
        c.getSystemService(TelecomManager::class.java).placeCall(Uri.fromParts("tel", n, null), extras)
        ""
    }.getOrElse { "Android could not start the call." }
}

private fun addContact(c: Context, number: String) {
    runCatching { c.startActivity(Intent(ContactsContract.Intents.Insert.ACTION)
        .setType(ContactsContract.RawContacts.CONTENT_TYPE).putExtra(ContactsContract.Intents.Insert.PHONE, number)) }
}

data class DialContactMatch(val name: String, val number: String, val contactId: Long)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialPad(start: String = "", onKey: ((Char) -> Unit)? = null) {
    val c = LocalContext.current
    var number by remember { mutableStateOf(start) }
    var problem by remember { mutableStateOf("") }
    var contactsAllowed by remember { mutableStateOf(c.checkSelfPermission(READ_CONTACTS) == 0) }
    var matches by remember { mutableStateOf(emptyList<DialContactMatch>()) }
    var selectedAccount by remember { mutableStateOf<PhoneAccountHandle?>(null) }
    var showSims by remember { mutableStateOf(false) }
    val telecom = remember { c.getSystemService(TelecomManager::class.java) }
    val accounts = remember { runCatching { telecom.callCapablePhoneAccounts }.getOrDefault(emptyList()) }
    val askContacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { contactsAllowed = it }
    val askCall = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) problem = placeCall(c, number, selectedAccount) else problem = "Phone permission is needed to place a call."
    }

    LaunchedEffect(number, contactsAllowed) {
        val digits = number.filter { it.isDigit() }
        matches = if (contactsAllowed && digits.length >= 2) withContext(Dispatchers.IO) {
            runCatching {
                val found = mutableListOf<DialContactMatch>()
                val uri = Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(number))
                c.contentResolver.query(uri,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER,
                        ContactsContract.CommonDataKinds.Phone.CONTACT_ID),
                    null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC")?.use { cursor ->
                    while (cursor.moveToNext() && found.size < 8) {
                        found.add(DialContactMatch(
                            cursor.getString(0) ?: "Unknown contact",
                            cursor.getString(1) ?: "",
                            cursor.getLong(2)
                        ))
                    }
                }
                found.distinctBy { it.number }
            }.getOrDefault(emptyList())
        } else emptyList()
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(number.ifBlank { "Enter a number" }, fontSize = 30.sp, color = Color.White,
            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
        if (matches.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                matches.forEach { match ->
                    Row(Modifier.fillMaxWidth().clickable { number = match.number; matches = emptyList() }
                        .padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).background(Color(0xFF263A58), CircleShape), Alignment.Center) {
                            Text(match.name.take(1).uppercase(), color = Color.White)
                        }
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(match.name, color = Color.White)
                            Text(match.number, color = Color(0xFF9BAAC0), fontSize = 12.sp)
                        }
                        Text("Use", color = Color(0xFF3B8CFF), fontSize = 12.sp)
                    }
                }
            }
        } else if (number.filter { it.isDigit() }.length >= 2 && !contactsAllowed) {
            TextButton(onClick = { askContacts.launch(READ_CONTACTS) }) { Text("Allow contacts to find matching numbers") }
        }
        "123456789*0#".chunked(3).forEach { line ->
            Row { line.forEach { key ->
                Box(Modifier.padding(5.dp).size(76.dp, 54.dp)
                    .background(Color(0xFF17181C), CircleShape).combinedClickable(
                        onClick = { number += key; onKey?.invoke(key); problem = "" },
                        onLongClick = { if (key == '0') number += "+" }), Alignment.Center) {
                    Text("$key", color = Color.White, fontSize = 24.sp)
                }
            } }
        }
        if (onKey == null) {
            if (accounts.size > 1) {
                TextButton(onClick = { showSims = true }) {
                    Icon(Icons.Default.SimCard, null, tint = Color(0xFF3B8CFF))
                    Spacer(Modifier.width(6.dp))
                    Text(selectedAccount?.let { telecom.getPhoneAccount(it)?.label?.toString() } ?: "Choose SIM",
                        color = Color(0xFF3B8CFF))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = { if (number.isNotBlank()) addContact(c, number) }, enabled = number.isNotBlank()) { Text("Add contact") }
                Button(onClick = { askCall.launch(CALL_PHONE) }, enabled = number.isNotBlank()) {
                    Icon(Icons.Default.Call, null); Spacer(Modifier.width(6.dp)); Text("Call")
                }
                Text("⌫", Modifier.combinedClickable(onClick = { number = number.dropLast(1) },
                    onLongClick = { number = "" }).padding(20.dp), color = Color.White, fontSize = 24.sp)
            }
        }
        if (problem.isNotBlank()) Text(problem, color = Color(0xFFFF8A80), modifier = Modifier.padding(8.dp))
    }
    if (showSims) AlertDialog(onDismissRequest = { showSims = false }, title = { Text("Choose SIM") },
        text = { Column { accounts.forEach { account ->
            TextButton(onClick = { selectedAccount = account; showSims = false }, modifier = Modifier.fillMaxWidth()) {
                Text(telecom.getPhoneAccount(account)?.label?.toString() ?: "SIM")
            }
        } } }, confirmButton = { TextButton(onClick = { showSims = false }) { Text("Close") } })
}

@Composable
private fun CallAvatar(row: CallRow, size: Dp = 50.dp) {
    val context = LocalContext.current
    val photo = remember(row.number) { contactPhoto(context, row.number) }
    if (photo != null) {
        AsyncImage(model = photo, contentDescription = "Contact photo",
            modifier = Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    } else {
        val title = row.name?.takeIf { it.isNotBlank() } ?: row.number.ifBlank { "?" }
        Box(Modifier.size(size).background(Color(0xFF123A43), CircleShape), Alignment.Center) {
            Text(title.take(1).uppercase(), color = Color(0xFFB9E6E8), fontSize = 20.sp)
        }
    }
}

@Composable
fun CallsScreen(modifier: Modifier, showSearch: Boolean = true, externalQuery: String = "", showDialPadButton: Boolean = true) {
    val c = LocalContext.current
    var allowed by remember { mutableStateOf(c.checkSelfPermission(READ_CALL_LOG) == 0) }
    var rows by remember { mutableStateOf(emptyList<CallRow>()) }
    var query by remember(externalQuery) { mutableStateOf(externalQuery) }
    var filter by remember { mutableStateOf("All") }
    var open by remember { mutableStateOf<Long?>(null) }
    var doomed by remember { mutableStateOf<CallRow?>(null) }
    var pad by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf("") }
    val telecom = remember { c.getSystemService(TelecomManager::class.java) }
    val accounts = remember { runCatching { telecom.callCapablePhoneAccounts }.getOrDefault(emptyList()) }
    var selectedAccount by remember { mutableStateOf<PhoneAccountHandle?>(null) }
    var chooseSim by remember { mutableStateOf(false) }
    val spamPrefs = remember { c.getSharedPreferences("local_call_labels", Context.MODE_PRIVATE) }
    val spamNumbers = remember { mutableStateListOf<String>().apply {
        addAll(spamPrefs.getStringSet("spam_numbers", emptySet()).orEmpty())
    } }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        allowed = c.checkSelfPermission(READ_CALL_LOG) == 0
        problem = if (allowed) "" else "Call history permission was not granted."
    }
    LaunchedEffect(Unit) {
        while (true) {
            allowed = c.checkSelfPermission(READ_CALL_LOG) == 0
            rows = if (allowed) withContext(Dispatchers.IO) { loadCalls(c) } else emptyList()
            delay(3000)
        }
    }
    val filters = listOf("All", "Missed", "Incoming", "Outgoing", "Rejected", "Not spam")
    val shown = rows.filter { row ->
        val typeMatch = when (filter) {
            "Missed" -> row.type == Calls.MISSED_TYPE
            "Incoming" -> row.type == Calls.INCOMING_TYPE
            "Outgoing" -> row.type == Calls.OUTGOING_TYPE
            "Rejected" -> row.type == Calls.REJECTED_TYPE || row.type == Calls.BLOCKED_TYPE
            "Not spam" -> row.number !in spamNumbers
            else -> true
        }
        typeMatch && (row.number.contains(query, true) || row.name?.contains(query, true) == true)
    }
    Surface(modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
        Column(Modifier.fillMaxSize()) {
            if (Build.VERSION.SDK_INT >= 29) RoleRow("Default phone app", RoleManager.ROLE_DIALER)
            if (!allowed) {
                Surface(color = Color(0xFF17191E), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Show your call history", color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Text("Allow call-history access to display your recent calls on this device.", color = Color(0xFF9BA3B1), fontSize = 12.sp)
                        Button(onClick = { ask.launch(arrayOf(READ_CALL_LOG, READ_CONTACTS, CALL_PHONE)) }, modifier = Modifier.padding(top = 8.dp)) { Text("Allow access") }
                    }
                }
            }
            if (showSearch) {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    singleLine = true, placeholder = { Text("Search calls and contacts") },
                    shape = RoundedCornerShape(28.dp), colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF2878D0), unfocusedBorderColor = Color(0xFFD8DEE8),
                        focusedContainerColor = Color.White, unfocusedContainerColor = Color.White))
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (accounts.isNotEmpty()) {
                    FilterChip(
                        selected = false,
                        onClick = { if (accounts.size > 1) chooseSim = true },
                        label = { Text(selectedAccount?.let { telecom.getPhoneAccount(it)?.label?.toString() } ?: "SIM 1") },
                        leadingIcon = { Icon(Icons.Default.SimCard, null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color(0xFF102A4E), labelColor = Color(0xFF9CC8FF),
                            iconColor = Color(0xFF9CC8FF)
                        )
                    )
                }
                filters.forEach { item ->
                    FilterChip(
                        selected = filter == item,
                        onClick = { filter = item },
                        label = { Text(item, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF163B70),
                            selectedLabelColor = Color(0xFFB9D8FF),
                            containerColor = Color.Black,
                            labelColor = Color(0xFFE0E3E8)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = filter == item,
                            borderColor = Color(0xFF343943),
                            selectedBorderColor = Color(0xFF286BC0)
                        )
                    )
                }
            }
            if (problem.isNotBlank()) Text(problem, Modifier.padding(horizontal = 16.dp), color = Color(0xFFB3261E), fontSize = 12.sp)
            if (pad) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    TextButton(onClick = { pad = false }) { Text("Back to calls", color = Color(0xFF7EB8FF)) }
                    DialPad()
                }
            } else if (allowed && shown.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text(if (query.isNotBlank()) "No matching calls." else "Your recent calls will appear here.",
                        color = Color(0xFF9299A5))
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 118.dp)) {
                    items(shown, key = { it.id }) { row ->
                        val title = row.name?.takeIf { it.isNotBlank() } ?: row.number.ifBlank { "Private number" }
                        val (direction, tint) = when (row.type) {
                            Calls.OUTGOING_TYPE -> "Outgoing" to Color(0xFF2878D0)
                            Calls.MISSED_TYPE -> "Missed" to Color(0xFFD64242)
                            Calls.REJECTED_TYPE, Calls.BLOCKED_TYPE -> "Rejected" to Color(0xFF7D8796)
                            else -> "Incoming" to Color(0xFF20966B)
                        }
                        Column {
                            Row(Modifier.fillMaxWidth().clickable { open = if (open == row.id) null else row.id }
                                .padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                CallAvatar(row)
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(title, color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, fontSize = 16.sp)
                                    Text("$direction · " + java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault()).format(java.util.Date(row.date)) +
                                        if (row.seconds > 0) " · " + android.text.format.DateUtils.formatElapsedTime(row.seconds) else "",
                                        color = tint, fontSize = 12.sp, maxLines = 1)
                                }
                                IconButton(onClick = { problem = placeCall(c, row.number, selectedAccount) }) {
                                    Icon(Icons.Default.Call, contentDescription = "Call back", tint = Color(0xFF9BA3B1))
                                }
                            }
                            if (open == row.id) {
                                Row(Modifier.fillMaxWidth().background(Color(0xFF15191F)).padding(start = 72.dp, end = 12.dp, bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { problem = placeCall(c, row.number, selectedAccount) }) { Text("Call") }
                                    TextButton(onClick = { runCatching { c.startActivity(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", row.number, null))) } }) {
                                        Icon(Icons.Default.Message, null, modifier = Modifier.size(16.dp)); Text("Message")
                                    }
                                    if (row.name == null) TextButton(onClick = { addContact(c, row.number) }) {
                                        Icon(Icons.Default.PersonAdd, null, modifier = Modifier.size(16.dp)); Text("Save")
                                    }
                                    TextButton(onClick = {
                                        val n = row.number
                                        if (n in spamNumbers) spamNumbers.remove(n) else spamNumbers.add(n)
                                        spamPrefs.edit().putStringSet("spam_numbers", spamNumbers.toSet()).apply()
                                    }) {
                                        Icon(Icons.Default.Report, null, modifier = Modifier.size(16.dp))
                                        Text(if (row.number in spamNumbers) "Not spam" else "Mark spam")
                                    }
                                    TextButton(onClick = { doomed = row }) {
                                        Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(16.dp)); Text("Delete")
                                    }
                                }
                            }
                            HorizontalDivider(color = Color(0xFF20242B))
                        }
                    }
                }
            }
            if (showDialPadButton && !pad) {
                FloatingActionButton(onClick = { pad = true },
                    modifier = Modifier.align(Alignment.End).padding(end = 18.dp, bottom = 18.dp),
                    containerColor = Color(0xFF2878D0), contentColor = Color.White) {
                    Text("⌗", fontSize = 25.sp)
                }
            }
        }
    }
    if (chooseSim) {
        AlertDialog(onDismissRequest = { chooseSim = false }, title = { Text("Choose SIM") },
            text = { Column { accounts.forEach { account ->
                TextButton(onClick = { selectedAccount = account; chooseSim = false }, modifier = Modifier.fillMaxWidth()) {
                    Text(telecom.getPhoneAccount(account)?.label?.toString() ?: "SIM")
                }
            } } }, confirmButton = { TextButton(onClick = { chooseSim = false }) { Text("Close") } })
    }
    doomed?.let { row ->
        AlertDialog(onDismissRequest = { doomed = null }, title = { Text("Delete this call from history?") },
            confirmButton = { TextButton(onClick = {
                runCatching { c.contentResolver.delete(Calls.CONTENT_URI, Calls._ID + "=?", arrayOf(row.id.toString())) }
                rows = rows - row; doomed = null
            }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { doomed = null }) { Text("Cancel") } })
    }
}
