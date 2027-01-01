package com.takiyudeen.smartpresenceassistant

import android.Manifest.permission.*
import android.content.*
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.BlockedNumberContract
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

data class Person(val id: Long, val key: String, val name: String, val alt: String, val starred: Boolean, val photo: String?, val numbers: List<String>)

private fun loadPeople(c: Context): List<Person> = runCatching {
    val numbers = HashMap<Long, MutableList<String>>()
    c.contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.CONTACT_ID, Phone.NUMBER), null, null, null)?.use {
        while (it.moveToNext()) numbers.getOrPut(it.getLong(0)) { mutableListOf() }.add(it.getString(1) ?: "")
    }
    val people = mutableListOf<Person>()
    c.contentResolver.query(Contacts.CONTENT_URI, arrayOf(Contacts._ID, Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME_PRIMARY,
        Contacts.DISPLAY_NAME_ALTERNATIVE, Contacts.STARRED, Contacts.PHOTO_THUMBNAIL_URI), null, null, null)?.use {
        while (it.moveToNext()) people.add(Person(it.getLong(0), it.getString(1) ?: "", it.getString(2) ?: "Unnamed",
            it.getString(3) ?: "", it.getInt(4) == 1, it.getString(5), numbers[it.getLong(0)] ?: emptyList()))
    }
    people.toList()
}.getOrDefault(emptyList())

private fun tail(n: String) = n.filter { it.isDigit() }.takeLast(9)

@Composable
private fun ContactAvatar(p: Person, size: Int) {
    val c = LocalContext.current
    val image by produceState<ImageBitmap?>(null, p.photo) {
        value = withContext(Dispatchers.IO) { runCatching {
            p.photo?.let { url -> c.contentResolver.openInputStream(Uri.parse(url))?.use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }
        }.getOrNull() }
    }
    val shot = image
    if (shot != null) Image(shot, null, Modifier.size(size.dp).clip(CircleShape), contentScale = ContentScale.Crop)
    else Box(Modifier.size(size.dp).background(Color(0xFF16305C), CircleShape), Alignment.Center) { Text(p.name.take(1)) }
}

@Composable
fun CallsHub(modifier: Modifier) {
    var page by remember { mutableStateOf(0) }
    var search by remember { mutableStateOf("") }
    var showDialPad by remember { mutableStateOf(false) }
    BackHandler(enabled = showDialPad) { showDialPad = false }
    BackHandler(enabled = page != 0 && !showDialPad) { page = 0 }
    Column(modifier.fillMaxSize().background(Color.Black)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.weight(1f).height(58.dp),
                singleLine = true,
                placeholder = { Text("Search numbers, names", color = Color(0xFF9299A5), maxLines = 1) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = Color(0xFFB9C3D1)) },
                shape = RoundedCornerShape(17.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedContainerColor = Color(0xFF17191E), unfocusedContainerColor = Color(0xFF17191E),
                    focusedBorderColor = Color(0xFF343A45), unfocusedBorderColor = Color(0xFF282D36),
                    cursorColor = Color(0xFF2585FF)
                )
            )
            Surface(
                onClick = { page = 1; showDialPad = false },
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF087FE8)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Person, contentDescription = "Open contacts", tint = Color.White, modifier = Modifier.size(25.dp))
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                showDialPad -> Column(
                    Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    TextButton(onClick = { showDialPad = false }) {
                        Text("Back to calls", color = Color(0xFF2585FF))
                    }
                    DialPad()
                }
                page == 0 -> CallsScreen(
                    Modifier.fillMaxSize().padding(bottom = 88.dp),
                    showSearch = false,
                    externalQuery = search,
                    showDialPadButton = false
                )
                else -> ContactsScreen(
                    Modifier.fillMaxSize().padding(bottom = 8.dp),
                    page == 2,
                    externalQuery = search
                )
            }
            if (page == 0 && !showDialPad) {
                Row(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = Color(0xFF202228),
                        shape = RoundedCornerShape(24.dp),
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            Modifier.padding(horizontal = 7.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            CallsShortcut(Icons.Default.History, "Recent", page == 0) { page = 0 }
                            CallsShortcut(Icons.Default.Person, "Contacts", false) { page = 1 }
                            CallsShortcut(Icons.Default.Favorite, "Favourites", false) { page = 2 }
                        }
                    }
                    FloatingActionButton(
                        onClick = { showDialPad = true },
                        modifier = Modifier.size(58.dp),
                        containerColor = Color(0xFF087BFA),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(Icons.Default.Dialpad, contentDescription = "Open dial pad", modifier = Modifier.size(27.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CallsShortcut(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.width(68.dp).clip(RoundedCornerShape(15.dp)).background(if (selected) Color(0xFF30343D) else Color.Transparent).clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) Color(0xFF8EA0B8) else Color(0xFF9298A4), modifier = Modifier.size(22.dp))
    }
}

@Composable
fun ContactsScreen(modifier: Modifier, favourites: Boolean, externalQuery: String = "") {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    var granted by remember { mutableStateOf(c.checkSelfPermission(READ_CONTACTS) == 0) }
    var version by remember { mutableStateOf(0) }
    var people by remember { mutableStateOf<List<Person>?>(null) }
    var localQuery by remember { mutableStateOf("") }
    var byLast by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<Long?>(null) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    val editor = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { version++ }
    fun open(i: Intent) { runCatching { editor.launch(i.putExtra("finishActivityOnSaveCompleted", true)) } }
    LaunchedEffect(granted, version) { if (granted) people = withContext(Dispatchers.IO) { loadPeople(c) } }
    Surface(modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
        val person = people?.firstOrNull { it.id == chosen }
        if (person != null) {
            BackHandler { chosen = null }
            ContactDetails(person, { chosen = null }, { version++ }, { open(it) })
        } else Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(if (favourites) "Favourites" else "Contacts", fontSize = 24.sp)
                TextButton({ open(Intent(Intent.ACTION_INSERT, Contacts.CONTENT_URI)) }) { Text("+ Add") }
            }
            if (!granted) {
                Text("Allow contacts to list and search them. They stay on this phone.")
                Button({ ask.launch(READ_CONTACTS) }) { Text("Allow contacts") }
            } else {
                OutlinedTextField(
                    value = localQuery,
                    onValueChange = { localQuery = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(64.dp),
                    singleLine = true,
                    placeholder = { Text("Search name or number", color = Color(0xFF9AA3B2), fontSize = 18.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = Color(0xFFB5C0D0)) },
                    shape = RoundedCornerShape(7.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedContainerColor = Color.Black, unfocusedContainerColor = Color.Black,
                        focusedBorderColor = Color(0xFF777D88), unfocusedBorderColor = Color(0xFF454A54),
                        cursorColor = Color(0xFF2585FF)
                    )
                )
                TextButton({ byLast = !byLast }) { Text(if (byLast) "Sorted by last name" else "Sorted by first name", color = Color(0xFF2585FF)) }
                val localDigits = localQuery.filter { it.isDigit() }
                val globalDigits = externalQuery.filter { it.isDigit() }
                fun label(p: Person) = if (byLast) p.alt.ifBlank { p.name } else p.name
                val shown = people.orEmpty().filter { p ->
                    val localMatch = localQuery.isBlank() || p.name.contains(localQuery, true) || p.alt.contains(localQuery, true) ||
                        (localDigits.isNotEmpty() && p.numbers.any { n -> n.filter { it.isDigit() }.contains(localDigits) })
                    val globalMatch = externalQuery.isBlank() || p.name.contains(externalQuery, true) || p.alt.contains(externalQuery, true) ||
                        (globalDigits.isNotEmpty() && p.numbers.any { n -> n.filter { it.isDigit() }.contains(globalDigits) })
                    (!favourites || p.starred) && localMatch && globalMatch
                }.sortedBy { label(it).lowercase() }
                val entries = mutableListOf<Any>()
                shown.groupBy { p -> (label(p).firstOrNull() ?: '#').uppercaseChar().let { if (it.isLetter()) it else '#' } }
                    .forEach { (letter, group) -> entries.add(letter); entries.addAll(group) }
                if (people == null) Text("Loading…") else if (shown.isEmpty()) Text(if (localQuery.isNotEmpty() || externalQuery.isNotEmpty()) "No results." else "Nothing here yet.")
                Row {
                    LazyColumn(Modifier.weight(1f), list) { items(entries) { e ->
                        if (e is Person) Row(Modifier.fillMaxWidth().clickable { chosen = e.id }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            ContactAvatar(e, 44)
                            Column(Modifier.padding(start = 12.dp)) { Text(label(e)); Text(e.numbers.firstOrNull() ?: "", color = Color.Gray, fontSize = 12.sp) }
                        } else Text(e.toString(), color = Color.Gray, fontSize = 20.sp)
                    } }
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        entries.filterIsInstance<Char>().forEach { letter ->
                            Text("$letter", Modifier.clickable { scope.launch { list.scrollToItem(entries.indexOf(letter)) } }.padding(horizontal = 6.dp), color = Color(0xFF3B8CFF), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactDetails(p: Person, close: () -> Unit, changed: () -> Unit, edit: (Intent) -> Unit) {
    val c = LocalContext.current
    var showMore by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    var blockVersion by remember { mutableStateOf(0) }
    val askWrite = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) { pending?.invoke() } else { message = "Permission needed to change contacts." }
        Unit }
    val askCall = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { message = placeCall(c, target) }
    fun write(action: () -> Unit) { pending = action; askWrite.launch(WRITE_CONTACTS) }
    val rows by produceState(emptyList<Pair<String, String>>(), p) {
        value = withContext(Dispatchers.IO) { runCatching {
            val out = mutableListOf<Pair<String, String>>()
            c.contentResolver.query(Data.CONTENT_URI, arrayOf(Data.MIMETYPE, Data.DATA1, Data.DATA2, Data.DATA3),
                Data.CONTACT_ID + "=?", arrayOf(p.id.toString()), null)?.use {
                while (it.moveToNext()) {
                    val kind = it.getString(0) ?: ""
                    val text = it.getString(1) ?: continue
                    if (kind == Phone.CONTENT_ITEM_TYPE) out.add(Phone.getTypeLabel(c.resources, it.getInt(2), it.getString(3)).toString() to text)
                    else if ("email" in kind) out.add("Email" to text)
                    else if ("organization" in kind) out.add("Organisation" to text)
                    else if ("note" in kind) out.add("Note" to text)
                }
            }
            out.distinct()
        }.getOrDefault(emptyList()) }
    }
    val history = remember(p) { if (c.checkSelfPermission(READ_CALL_LOG) == 0)
        loadCalls(c).filter { r -> p.numbers.any { tail(it) == tail(r.number) } }.take(10) else emptyList() }
    val whatsapp = remember { runCatching { c.packageManager.getPackageInfo("com.whatsapp", 0) }.isSuccess }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).background(Color(0xFF070B14)).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TextButton(onClick = close, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)) {
            Text("‹  Back to contacts", color = Color(0xFF7EB8FF))
        }
        Column(Modifier.fillMaxWidth().background(
            Brush.verticalGradient(listOf(Color(0xFF14294A), Color(0xFF101827))),
            RoundedCornerShape(26.dp)).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ContactAvatar(p, 104)
            Text(p.name, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text(p.numbers.firstOrNull() ?: "No phone number", color = Color(0xFFB6C5D9), fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { write {
                    runCatching { c.contentResolver.update(Uri.withAppendedPath(Contacts.CONTENT_URI, p.id.toString()),
                        ContentValues().apply { put(Contacts.STARRED, if (p.starred) 0 else 1) }, null, null) }
                    changed()
                } }) { Text(if (p.starred) "★ Favourite" else "☆ Add favourite", color = Color(0xFF9CCBFF)) }
                TextButton(onClick = { edit(Intent(Intent.ACTION_EDIT).setDataAndType(
                    Contacts.getLookupUri(p.id, p.key), Contacts.CONTENT_ITEM_TYPE)) }) { Text("Edit", color = Color.White) }
                Box {
                    TextButton(onClick = { showMore = true }) { Text("More ⋮", color = Color.White) }
                    DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                        DropdownMenuItem(text = { Text("Copy number") }, onClick = {
                            showMore = false
                            val clipboard = c.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Phone number", p.numbers.firstOrNull().orEmpty()))
                            message = "Number copied."
                        })
                        DropdownMenuItem(text = { Text("Share contact") }, onClick = {
                            showMore = false
                            runCatching { c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, listOf(p.name, p.numbers.joinToString()).filter { it.isNotBlank() }.joinToString("\n"))
                            }, "Share contact")) }.onFailure { message = "Could not share this contact." }
                        })
                    }
                }
            }
            if (p.numbers.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Button(onClick = { target = p.numbers.first(); askCall.launch(CALL_PHONE) }, modifier = Modifier.weight(1f)) {
                    Text("Call")
                }
                OutlinedButton(onClick = { runCatching { c.startActivity(Intent(Intent.ACTION_SENDTO,
                    Uri.fromParts("smsto", p.numbers.first(), null))) } }, modifier = Modifier.weight(1f)) {
                    Text("Message")
                }
                if (whatsapp && p.numbers.first().startsWith("+")) {
                    OutlinedButton(onClick = {
                        val digits = p.numbers.first().filter { it.isDigit() }
                        runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits"))
                            .setPackage("com.whatsapp")) }.onFailure { message = "WhatsApp could not open this chat." }
                    }, modifier = Modifier.weight(1f)) { Text("WhatsApp") }
                }
            }
        }
        if (p.numbers.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().background(Color(0xFF111A29), RoundedCornerShape(18.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("PHONE NUMBERS", color = Color(0xFF7EB8FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                p.numbers.distinct().forEach { value ->
                    val blocked = remember(value, blockVersion) {
                        runCatching { BlockedNumberContract.isBlocked(c, value) }.getOrDefault(false)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(value, color = Color.White, fontSize = 16.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { target = value; askCall.launch(CALL_PHONE) }) { Text("Call") }
                            TextButton(onClick = { runCatching { c.startActivity(Intent(Intent.ACTION_SENDTO,
                                Uri.fromParts("smsto", value, null))) } }) { Text("SMS") }
                            if (whatsapp && value.startsWith("+")) TextButton(onClick = {
                                runCatching { c.startActivity(Intent(Intent.ACTION_VIEW,
                                    Uri.parse("https://wa.me/" + value.filter { it.isDigit() })).setPackage("com.whatsapp")) }
                            }) { Text("WhatsApp") }
                            TextButton(onClick = {
                                confirm = (if (blocked) "Unblock $value?" else "Block $value on this phone? Android will stop its calls and texts.") to {
                                    runCatching {
                                        if (blocked) BlockedNumberContract.unblock(c, value) else
                                            c.contentResolver.insert(BlockedNumberContract.BlockedNumbers.CONTENT_URI,
                                                ContentValues().apply { put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, value) })
                                    }.onFailure { message = "Make this your default phone app to block numbers." }
                                    blockVersion++
                                }
                            }) { Text(if (blocked) "Unblock" else "Block", color = if (blocked) Color(0xFF7EB8FF) else Color(0xFFFF9B9B)) }
                        }
                    }
                }
            }
        }
        if (rows.any { it.first !in listOf("Mobile", "Home", "Work", "Other") }) {
            Column(Modifier.fillMaxWidth().background(Color(0xFF111A29), RoundedCornerShape(18.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CONTACT INFORMATION", color = Color(0xFF7EB8FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                rows.filter { it.first !in listOf("Mobile", "Home", "Work", "Other") }.forEach { (label, value) ->
                    Text(label, color = Color(0xFF8EA0B8), fontSize = 11.sp)
                    Text(value, color = Color.White, fontSize = 14.sp)
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(Color(0xFF111A29), RoundedCornerShape(18.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("RECENT CALLS", color = Color(0xFF7EB8FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (history.isEmpty()) Text("No recent call history is available for this contact.", color = Color(0xFF9BAAC0), fontSize = 13.sp)
            else history.forEach { r ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val callType = when (r.type) {
                        android.provider.CallLog.Calls.INCOMING_TYPE -> "Incoming"
                        android.provider.CallLog.Calls.OUTGOING_TYPE -> "Outgoing"
                        android.provider.CallLog.Calls.MISSED_TYPE -> "Missed"
                        android.provider.CallLog.Calls.REJECTED_TYPE -> "Rejected"
                        android.provider.CallLog.Calls.BLOCKED_TYPE -> "Blocked"
                        else -> "Call"
                    }
                    Text("$callType · " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(r.date)),
                        color = Color.White, fontSize = 13.sp)
                    Text(if (r.seconds > 0) "Duration · " + android.text.format.DateUtils.formatElapsedTime(r.seconds) else "No connected duration",
                        color = Color(0xFF9BAAC0), fontSize = 12.sp)
                }
            }
        }
        OutlinedButton(onClick = {
            confirm = "Delete this contact? It may also be removed from its synced account." to { write {
                val n = runCatching { c.contentResolver.delete(Contacts.getLookupUri(p.id, p.key), null, null) }.getOrDefault(0)
                if (n > 0) { close(); changed() } else { message = "Android did not delete the contact." }
                Unit
            } }
        }, modifier = Modifier.fillMaxWidth()) { Text("Delete contact", color = Color(0xFFFF9B9B)) }
        if (message.isNotBlank()) Text(message, color = Color(0xFF9CCBFF), fontSize = 12.sp)
    }
    confirm?.let { (text, action) ->
        AlertDialog({ confirm = null }, title = { Text(text, fontSize = 16.sp) },
            confirmButton = { TextButton({ confirm = null; action() }) { Text("Yes") } },
            dismissButton = { TextButton({ confirm = null }) { Text("Cancel") } })
    }
}
