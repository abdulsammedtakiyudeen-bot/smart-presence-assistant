package com.takiyudeen.smartpresenceassistant

import android.Manifest.permission.*
import android.content.*
import android.net.Uri
import android.provider.BlockedNumberContract
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

private val Blue = Color(0xFF1E90FF)
private val Soft = Color(0xFFAFC0E8)

private fun Modifier.card() = fillMaxWidth().background(Color(0xFF0D1846), RoundedCornerShape(18.dp))
    .border(1.dp, Color(0xFF27398C), RoundedCornerShape(18.dp))

@Composable
private fun Heading(icon: ImageVector, title: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, null, tint = Blue); Text("  $title", fontWeight = FontWeight.Bold, fontSize = 16.sp)
}

@Composable
private fun RowScope.Action(icon: ImageVector, label: String, fill: Color, onClick: () -> Unit) =
    Column(Modifier.weight(1f).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp).background(fill, CircleShape).border(1.dp, Color(0xFF3B4DB0), CircleShape), Alignment.Center) { Icon(icon, label) }
        Text(label, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
    }

@Composable
fun ContactInfo(p: Person, close: () -> Unit, changed: () -> Unit, edit: (Intent) -> Unit) {
    val c = LocalContext.current
    var message by remember { mutableStateOf("") }
    var displayName by remember(p.id, p.name) { mutableStateOf(p.name) }
    var nameDraft by remember(p.id, p.name) { mutableStateOf(p.name) }
    var editingName by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var modes by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(CallAssistantStore.activeMode(c)) }
    var more by remember { mutableStateOf(false) }
    var showEmail by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    var blockVersion by remember { mutableStateOf(0) }
    val askWrite = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) { pending?.invoke() } else { message = "Permission needed to change contacts." }
        Unit
    }
    val askCall = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { message = placeCall(c, target) }
    fun write(action: () -> Unit) { pending = action; askWrite.launch(WRITE_CONTACTS) }
    fun start(i: Intent, failure: String) { runCatching { c.startActivity(i) }.onFailure { message = failure } }
    val number = p.numbers.firstOrNull()
    val blocked = remember(number, blockVersion) { number != null && runCatching { BlockedNumberContract.isBlocked(c, number) }.getOrDefault(false) }
    val rows by produceState(emptyList<Pair<String, String>>(), p) {
        value = withContext(Dispatchers.IO) { runCatching {
            val out = mutableListOf<Pair<String, String>>()
            c.contentResolver.query(Data.CONTENT_URI, arrayOf(Data.MIMETYPE, Data.DATA1), Data.CONTACT_ID + "=?", arrayOf(p.id.toString()), null)?.use {
                while (it.moveToNext()) { val v = it.getString(1); if (v != null) out.add((it.getString(0) ?: "") to v) }
            }
            out.distinct()
        }.getOrDefault(emptyList()) }
    }
    val history by produceState(emptyList<CallRow>(), p) {
        value = withContext(Dispatchers.IO) { if (c.checkSelfPermission(READ_CALL_LOG) == 0)
            loadCalls(c).filter { r -> p.numbers.any { tail(it) == tail(r.number) } } else emptyList() }
    }
    val sims = remember { runCatching { c.getSystemService(android.telecom.TelecomManager::class.java).callCapablePhoneAccounts.map { it.id } }.getOrDefault(emptyList()) }
    fun copy(text: String) { (c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Contact", text)); message = "Copied." }
    val email = rows.firstOrNull { "email" in it.first }?.second

    fun call() { if (number != null) { target = number; askCall.launch(CALL_PHONE) } else message = "No phone number saved." }
    fun whatsapp() {
        val iso = (c.getSystemService(Context.TELEPHONY_SERVICE) as android.telephony.TelephonyManager).simCountryIso.uppercase()
        val full = number?.let { android.telephony.PhoneNumberUtils.formatNumberToE164(it, iso) ?: it.takeIf { n -> n.startsWith("+") } }
        if (full == null) message = "Add the country code to open WhatsApp."
        else start(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + full.filter { it.isDigit() })).setPackage("com.whatsapp"),
            "WhatsApp is not installed. Install WhatsApp to message or call this contact.")
    }
    fun saveContactName() {
        val updatedName = nameDraft.trim()
        if (updatedName.isBlank()) { message = "Contact name cannot be empty."; return }
        if (p.id < 0) { message = "Save this contact to your phone before editing its name."; return }
        write {
            runCatching {
                var updated = 0
                c.contentResolver.query(RawContacts.CONTENT_URI, arrayOf(RawContacts._ID),
                    RawContacts.CONTACT_ID + "=?", arrayOf(p.id.toString()), null)?.use { raw ->
                    while (raw.moveToNext()) {
                        val rawId = raw.getLong(0)
                        val values = ContentValues().apply {
                            put(StructuredName.GIVEN_NAME, updatedName)
                            put(StructuredName.FAMILY_NAME, "")
                        }
                        updated += c.contentResolver.update(Data.CONTENT_URI, values,
                            Data.RAW_CONTACT_ID + "=? AND " + Data.MIMETYPE + "=?",
                            arrayOf(rawId.toString(), StructuredName.CONTENT_ITEM_TYPE))
                    }
                }
                if (updated > 0) {
                    displayName = updatedName
                    editingName = false
                    message = "Contact name updated."
                    changed()
                } else message = "Android could not update this contact. It may belong to a read-only account."
            }.onFailure { message = "Could not update contact: " + (it.message ?: "unknown error") }
        }
    }
    fun star() = write {
        runCatching { c.contentResolver.update(Uri.withAppendedPath(Contacts.CONTENT_URI, p.id.toString()),
            ContentValues().apply { put(Contacts.STARRED, if (p.starred) 0 else 1) }, null, null) }
        changed()
    }
    fun block() {
        if (number == null) return
        confirm = (if (blocked) "Unblock $number?" else "Block $number? Android will stop its calls and texts.") to {
            runCatching {
                if (blocked) BlockedNumberContract.unblock(c, number) else c.contentResolver.insert(BlockedNumberContract.BlockedNumbers.CONTENT_URI,
                    ContentValues().apply { put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, number) })
            }.onFailure { message = "Make this your default phone app to block numbers." }
            blockVersion++
            Unit
        }
    }
    fun delete() {
        confirm = "Delete this contact? It may also be removed from its synced account." to { write {
            val n = runCatching { c.contentResolver.delete(Contacts.getLookupUri(p.id, p.key), null, null) }.getOrDefault(0)
            if (n > 0) { close(); changed() } else { message = "Android did not delete the contact." }
            Unit
        } }
    }

    Surface(Modifier.fillMaxSize(), color = Color(0xFF050B24), contentColor = Color.White) {
        Box {
            Box(Modifier.fillMaxWidth().height(340.dp).background(Brush.linearGradient(listOf(Color(0xFF3B1C9E), Color(0xFF0B3AA8), Color(0xFF050B24)))))
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(close) { Icon(Icons.Default.ArrowBack, "Back") }
                    Spacer(Modifier.weight(1f))
                    if (p.id >= 0) IconButton({ star() }) { Icon(if (p.starred) Icons.Default.Star else Icons.Default.StarBorder, "Favourite") }
                    Box {
                        IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem({ Text("Share contact") }, { menu = false
                                start(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, p.name + "\n" + p.numbers.joinToString()), "Share contact"), "Could not share.") })
                            DropdownMenuItem({ Text("Copy name") }, { menu = false; copy(p.name) })
                            DropdownMenuItem({ Text("Copy number") }, { menu = false; number?.let { copy(it) } })
                            if (p.id >= 0) DropdownMenuItem({ Text("Delete contact") }, { menu = false; delete() })
                        }
                    }
                }
                Box(Modifier.size(148.dp).border(5.dp, Brush.sweepGradient(listOf(Blue, Color(0xFF17E58B), Blue)), CircleShape).padding(10.dp)) {
                    ContactAvatar(p, 128)
                }
                if (editingName) {
                    OutlinedTextField(value = nameDraft, onValueChange = { nameDraft = it },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Contact name") })
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { nameDraft = displayName; editingName = false }) { Text("Cancel") }
                        Button(onClick = { saveContactName() }) { Text("Save name") }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Text(contactDisplayName(displayName), fontSize = 30.sp, fontWeight = FontWeight.Bold)
                        if (p.id >= 0) IconButton(onClick = { nameDraft = displayName; editingName = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit contact name", tint = Blue)
                        }
                    }
                }
                Text(number ?: "No phone number", fontSize = 18.sp, color = Soft)
                Box(Modifier.card().clickable { modes = true }.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).background(if (mode == "Available") Color(0xFF17E58B) else Color(0xFFFFB020), CircleShape))
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("Your presence • $mode ⌄", fontWeight = FontWeight.Bold)
                            Text("Applies to your calls and texts", fontSize = 12.sp, color = Soft)
                        }
                        Icon(Icons.Default.AutoAwesome, null, tint = Blue)
                    }
                    DropdownMenu(modes, { modes = false }) {
                        listOf("Available", "Class", "Study", "Meeting", "Rest", "Driving", "Custom").forEach { m ->
                            DropdownMenuItem({ Text(m) }, { mode = m; CallAssistantStore.setActiveMode(c, m); modes = false })
                        }
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    Action(Icons.Default.Call, "Call", Blue) { call() }
                    Action(Icons.Default.Chat, "Message", Color(0xFF17246A)) {
                        if (number != null) start(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)), "No messaging app found.") }
                    Column(Modifier.weight(1f).clickable { whatsapp() }, horizontalAlignment = Alignment.CenterHorizontally) {
                        val whatsappIcon = remember {
                            runCatching { c.packageManager.getApplicationIcon("com.whatsapp").toBitmap().asImageBitmap() }.getOrNull()
                        }
                        Box(Modifier.size(56.dp).background(Color(0xFF12924A), CircleShape)
                            .border(1.dp, Color(0xFF3B4DB0), CircleShape), Alignment.Center) {
                            if (whatsappIcon != null) Image(whatsappIcon, contentDescription = "WhatsApp", modifier = Modifier.size(34.dp))
                            else Icon(Icons.Default.Chat, contentDescription = "WhatsApp", tint = Color.White)
                        }
                        Text("WhatsApp", fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                    }
                    Action(Icons.Default.Block, if (blocked) "Unblock" else "Block", Color(0xFF17246A)) { block() }
                }
                if (message.isNotBlank()) Text(message, color = Soft)
                Column(Modifier.card().padding(16.dp), Arrangement.spacedBy(8.dp)) {
                    Heading(Icons.Default.BarChart, "Contact Insights")
                    if (history.size < 3) Text("Not enough call history yet.", color = Soft)
                    else {
                        val time = history.groupingBy { r ->
                            when (java.util.Calendar.getInstance().apply { timeInMillis = r.date }.get(java.util.Calendar.HOUR_OF_DAY)) {
                                in 5..11 -> "in the morning"; in 12..16 -> "in the afternoon"; in 17..21 -> "in the evening"; else -> "at night" }
                        }.eachCount().maxByOrNull { it.value }?.key
                        Text("${history.size} calls • most are $time", color = Soft)
                    }
                }
                Column(Modifier.card().padding(16.dp), Arrangement.spacedBy(8.dp)) {
                    Heading(Icons.Default.Call, "Phone Numbers")
                    p.numbers.distinct().forEach { value ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(value, Modifier.weight(1f).clickable { target = value; askCall.launch(CALL_PHONE) }, fontSize = 18.sp)
                            IconButton({
                                (c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Phone number", value))
                                message = "Number copied."
                            }) { Icon(Icons.Default.ContentCopy, "Copy", tint = Soft) }
                        }
                    }
                }
                Column(Modifier.card().padding(16.dp), Arrangement.spacedBy(10.dp)) {
                    Heading(Icons.Default.History, "Call History")
                    if (history.isEmpty()) Text("No calls with this number yet.", color = Soft)
                    history.take(if (more) 100 else 3).forEach { r ->
                        val kind = when (r.type) { 2 -> "↗ Outgoing"; 3 -> "↙ Missed"; 5, 6 -> "✕ Rejected"; else -> "↙ Incoming" }
                        val sim = sims.indexOf(r.account).let { if (it < 0) "" else " • SIM ${it + 1}" }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(java.text.SimpleDateFormat("d MMM yyyy • h:mm a", java.util.Locale.getDefault()).format(java.util.Date(r.date)))
                                Text("${callDirectionDisplay(kind)}$sim • ${r.number}", color = if (r.type == 3) Color(0xFFFF6B6B) else Soft, fontSize = 12.sp)
                            }
                            if (r.seconds > 0) Text("${r.seconds}s", color = Soft, fontSize = 12.sp)
                        }
                    }
                    if (history.size > 3) TextButton({ more = !more }) { Text(if (more) "Show less" else "View all") }
                }
                val extra = rows.filter { "organization" in it.first || "note" in it.first }
                if (extra.isNotEmpty()) Column(Modifier.card().padding(16.dp), Arrangement.spacedBy(8.dp)) {
                    Heading(Icons.Default.Info, "More Info")
                    extra.forEach { Text(it.second, color = Soft) }
                }
                if (email != null) Column(Modifier.card().clickable {
                    if (showEmail) start(Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", email, null)), "No email app found.") else showEmail = true
                }.padding(16.dp)) {
                    Heading(Icons.Default.Email, "Email Available")
                    Text(if (showEmail) email else "Tap to view email address", color = Soft, fontSize = 13.sp)
                }
            }
        }
    }
    confirm?.let { (text, action) ->
        AlertDialog({ confirm = null }, title = { Text(text, fontSize = 16.sp) },
            confirmButton = { TextButton({ confirm = null; action() }) { Text("Yes") } },
            dismissButton = { TextButton({ confirm = null }) { Text("Cancel") } })
    }
}
