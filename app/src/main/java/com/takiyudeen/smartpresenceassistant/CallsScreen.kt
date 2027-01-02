package com.takiyudeen.smartpresenceassistant

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ButtonDefaults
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

data class CallRow(val id: Long, val number: String, val name: String?, val type: Int, val date: Long, val seconds: Long, val account: String? = null)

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
    c.contentResolver.query(Calls.CONTENT_URI, arrayOf(Calls._ID, Calls.NUMBER, Calls.TYPE, Calls.DATE, Calls.DURATION, Calls.PHONE_ACCOUNT_ID),
        null, null, Calls.DATE + " DESC")?.use {
        while (rows.size < 300 && it.moveToNext()) {
            val n = it.getString(1) ?: ""
            rows.add(CallRow(it.getLong(0), n, names.getOrPut(n) { contactName(c, n) }, it.getInt(2), it.getLong(3), it.getLong(4), it.getString(5)))
        }
    }
    rows.toList()
}.getOrDefault(emptyList())

fun personFor(c: Context, number: String): Person {
    val unsaved = Person(-1, "", number.ifBlank { "Private number" }, "", false, null,
        if (number.isBlank()) emptyList() else listOf(number))
    return runCatching {
        c.contentResolver.query(Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
            arrayOf(ContactsContract.PhoneLookup.CONTACT_ID, ContactsContract.PhoneLookup.LOOKUP_KEY, ContactsContract.PhoneLookup.DISPLAY_NAME,
                ContactsContract.PhoneLookup.STARRED, ContactsContract.PhoneLookup.PHOTO_URI), null, null, null)?.use {
            if (it.moveToFirst()) Person(it.getLong(0), it.getString(1) ?: "", it.getString(2) ?: number, "", it.getInt(3) == 1,
                it.getString(4), listOf(number)) else null
        } ?: unsaved
    }.getOrDefault(unsaved)
}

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

    val letters = mapOf('2' to "ABC", '3' to "DEF", '4' to "GHI", '5' to "JKL", '6' to "MNO",
        '7' to "PQRS", '8' to "TUV", '9' to "WXYZ", '0' to "+")
    val inCall = onKey != null
    val keypad: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            "123456789*0#".chunked(3).forEach { line ->
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) { line.forEach { key ->
                    Column(Modifier.weight(1f).height(if (inCall) 46.dp else 58.dp)
                        .background(Color(0xFF05070B), RoundedCornerShape(14.dp)).combinedClickable(
                            onClick = { number += key; onKey?.invoke(key); problem = "" },
                            onLongClick = { if (key == '0') number += "+" }),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$key", color = Color.White, fontSize = 22.sp)
                        if (!inCall) Text(letters[key] ?: " ", color = Color(0xFF9BAAC0), fontSize = 9.sp)
                    }
                } }
            }
        }
    }
    if (inCall) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (number.isNotEmpty()) Text(number, color = Color.White, fontSize = 20.sp, maxLines = 1)
            keypad()
        }
    } else Column(Modifier.fillMaxSize()) {
        // suggestions take only the space above the keys and scroll inside it
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            matches.forEach { match ->
                Row(Modifier.fillMaxWidth().clickable { number = match.number; matches = emptyList() }
                    .padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).background(Color(0xFF263A58), CircleShape), Alignment.Center) {
                        Text(match.name.take(1).uppercase(), color = Color.White)
                    }
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(contactDisplayName(match.name), color = Color.White)
                        Text(match.number, color = Color(0xFF9BAAC0), fontSize = 12.sp)
                    }
                }
            }
            if (matches.isEmpty() && number.filter { it.isDigit() }.length >= 2 && !contactsAllowed)
                TextButton(onClick = { askContacts.launch(READ_CONTACTS) }) { Text("Allow contacts to find matching numbers") }
        }
        Column(Modifier.fillMaxWidth().background(Color(0xFF1B1E24), RoundedCornerShape(18.dp)).padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { addContact(c, number) }, enabled = number.isNotBlank()) { Text("Add") }
                BasicTextField(
                    value = number,
                    onValueChange = { value -> number = value.filter { it.isDigit() || it in "+*#" } },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = Color.White,
                        fontSize = 26.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    ),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.Center) {
                            if (number.isBlank()) Text("Enter or paste number", color = Color(0xFF8F9BAD), fontSize = 13.sp)
                            innerTextField()
                        }
                    }
                )
                TextButton(onClick = {
                    val clipboard = c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val copied = clipboard.primaryClip?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)?.coerceToText(c)?.toString().orEmpty()
                    val pasted = copied.filter { it.isDigit() || it in "+*#" }
                    if (pasted.isNotBlank()) {
                        number = pasted
                        problem = ""
                    } else {
                        problem = "No phone number found on the clipboard."
                    }
                }) { Text("Paste", fontSize = 11.sp) }
                Text("⌫", Modifier.combinedClickable(onClick = { number = number.dropLast(1) },
                    onLongClick = { number = "" }).padding(8.dp), color = Color.White, fontSize = 24.sp)
            }
            keypad()
            if (problem.isNotBlank()) Text(problem, color = Color(0xFFFF8A80), modifier = Modifier.padding(4.dp))
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                val sims = if (accounts.size > 1) accounts else listOf(null)
                sims.forEachIndexed { index, account ->
                    val name = account?.let { telecom.getPhoneAccount(it)?.label?.toString() }
                    Button(onClick = { selectedAccount = account; askCall.launch(CALL_PHONE) }, enabled = number.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF178A47), contentColor = Color.White),
                        modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Call, null); Spacer(Modifier.width(6.dp))
                        Text(if (account == null) "Call" else "${index + 1} ${name ?: "SIM"}", maxLines = 1)
                    }
                }
            }
        }
    }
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

@OptIn(ExperimentalFoundationApi::class)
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
    var card by remember { mutableStateOf<Person?>(null) }
    var reportTarget by remember { mutableStateOf<CallRow?>(null) }
    var reportCategory by remember { mutableStateOf("spam") }
    var reportDetails by remember { mutableStateOf("") }
    var reportBusy by remember { mutableStateOf(false) }
    var reportMessage by remember { mutableStateOf("") }
    val reportScope = rememberCoroutineScope()
    val editor = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { card = null }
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
        typeMatch && (selectedAccount == null || row.account == selectedAccount?.id) && (row.number.contains(query, true) || row.name?.contains(query, true) == true)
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
                if (accounts.size > 1) Box {
                    val current = accounts.indexOf(selectedAccount)
                    FilterChip(selected = current >= 0, onClick = { chooseSim = true },
                        label = { Text(if (current < 0) "All SIMs" else "SIM ${current + 1}") },
                        leadingIcon = { Icon(Icons.Default.SimCard, null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(containerColor = Color(0xFF102A4E), labelColor = Color(0xFF9CC8FF),
                            iconColor = Color(0xFF9CC8FF), selectedContainerColor = Color(0xFF163B70), selectedLabelColor = Color.White))
                    androidx.compose.material3.DropdownMenu(chooseSim, { chooseSim = false }) {
                        (listOf<PhoneAccountHandle?>(null) + accounts).forEachIndexed { index, account ->
                            val text = if (account == null) "All SIMs" else "SIM $index - " + (telecom.getPhoneAccount(account)?.label?.toString() ?: "")
                            androidx.compose.material3.DropdownMenuItem({ Text(if (account == selectedAccount) "$text  ✓" else text) },
                                { selectedAccount = account; chooseSim = false })
                        }
                    }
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
                            Row(Modifier.fillMaxWidth().combinedClickable(onClick = { card = personFor(c, row.number) },
                                onLongClick = { open = if (open == row.id) null else row.id })
                                .padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                CallAvatar(row)
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(contactDisplayName(title), color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, fontSize = 16.sp)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(callDirectionDisplay(direction), color = tint, fontSize = 12.sp, maxLines = 1)
                                        val simIndex = accounts.indexOfFirst { it.id == row.account }
                                        if (simIndex >= 0 && simIndex < 2) Text("SIM ${simIndex + 1}", color = Color(0xFF9CC8FF), fontSize = 11.sp, maxLines = 1)
                                        Text("· " + java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault()).format(java.util.Date(row.date)) +
                                            if (row.seconds > 0) " · " + android.text.format.DateUtils.formatElapsedTime(row.seconds) else "",
                                            color = tint, fontSize = 12.sp, maxLines = 1)
                                    }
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
                                        reportTarget = row
                                        reportCategory = "spam"
                                        reportDetails = ""
                                        reportMessage = ""
                                    }) {
                                        Icon(Icons.Default.Report, null, modifier = Modifier.size(16.dp))
                                        Text("Report spam")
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
    card?.let { person ->
        androidx.compose.ui.window.Dialog({ card = null }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            ContactInfo(person, { card = null }, { card = null }, { runCatching { editor.launch(it) } })
        }
    }
    reportTarget?.let { row ->
        AlertDialog(
            onDismissRequest = { if (!reportBusy) reportTarget = null },
            title = { Text("Report this number") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(row.number, color = Color(0xFF2878D0))
                    Text("Reports are reviewed before a number is labelled as spam.")
                    listOf("Spam" to "spam", "Telemarketing" to "telemarketing", "Suspected scam" to "scam_suspected", "Harassment" to "harassment", "Other" to "other").forEach { item ->
                        Row(Modifier.fillMaxWidth().clickable { reportCategory = item.second }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = reportCategory == item.second, onClick = { reportCategory = item.second })
                            Text(item.first)
                        }
                    }
                    OutlinedTextField(reportDetails, { if (it.length <= 500) reportDetails = it },
                        label = { Text("Additional details (optional)") }, minLines = 2, maxLines = 3)
                    if (reportMessage.isNotBlank()) Text(reportMessage, color = Color(0xFFB3261E))
                }
            },
            confirmButton = {
                TextButton(enabled = !reportBusy, onClick = {
                    val e164 = runCatching {
                        val util = com.google.i18n.phonenumbers.PhoneNumberUtil.getInstance()
                        val parsed = util.parse(row.number, "GH")
                        if (!util.isValidNumber(parsed)) error("Invalid number")
                        util.format(parsed, com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat.E164)
                    }.getOrNull()
                    if (e164 == null) reportMessage = "Could not validate this number. Include its country code."
                    else {
                        reportBusy = true
                        reportScope.launch {
                            try {
                                withContext(Dispatchers.IO) { AuthRepository.submitCallerSpamReport(e164, reportCategory, reportDetails) }
                                reportTarget = null
                            } catch (e: Exception) {
                                reportMessage = if (e.message.orEmpty().contains("duplicate", true) || e.message.orEmpty().contains("unique", true))
                                    "You have already reported this number." else e.message?.take(160) ?: "Could not submit the report."
                            } finally { reportBusy = false }
                        }
                    }
                }) { Text(if (reportBusy) "Submitting…" else "Submit report") }
            },
            dismissButton = { TextButton(enabled = !reportBusy, onClick = { reportTarget = null }) { Text("Cancel") } }
        )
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
