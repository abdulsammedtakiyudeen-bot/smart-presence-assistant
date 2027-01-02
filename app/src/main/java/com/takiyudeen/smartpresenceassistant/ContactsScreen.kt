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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Report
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


// Use the device's normal Unicode font. Mathematical alphabet characters are not
// supported consistently by Android fonts and can render as missing-glyph symbols.
fun contactDisplayName(value: String): String = value

fun callDirectionDisplay(value: String): String = value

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

fun tail(n: String) = n.filter { it.isDigit() }.takeLast(9)

@Composable
fun ContactAvatar(p: Person, size: Int) {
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
    var showSpamReport by remember { mutableStateOf(false) }
    BackHandler(enabled = showDialPad) { showDialPad = false }
    BackHandler(enabled = page != 0 && !showDialPad) { page = 0 }

    // Dial Pad is a separate full-screen destination. The homepage navigation is
    // intentionally not composed while this destination is open.
    if (showDialPad) {
        Column(modifier.fillMaxSize().background(Color.Black)) {
            Row(
                Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showDialPad = false }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back to calls", tint = Color.White)
                }
                Text("Dial Pad", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            DialPad()
        }
    } else {
        Column(modifier.fillMaxSize().background(Color.Black)) {
            if (page == 0) {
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
                        onClick = { showSpamReport = true },
                        modifier = Modifier.size(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF087FE8)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Report, contentDescription = "Report spam", tint = Color.White, modifier = Modifier.size(25.dp))
                        }
                    }
                }
            }
            if (showSpamReport) SpamReportDialog(onDismiss = { showSpamReport = false })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (page == 0) {
                    CallsScreen(
                        Modifier.fillMaxSize().padding(bottom = 88.dp),
                        showSearch = false,
                        externalQuery = search,
                        showDialPadButton = false
                    )
                } else {
                    ContactsScreen(Modifier.fillMaxSize().padding(bottom = 8.dp), page == 2)
                }
                if (page == 0) {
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
                                CallsShortcut(Icons.Default.History, "Recent", true) { page = 0 }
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
            androidx.compose.ui.window.Dialog({ chosen = null }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
                ContactInfo(person, { chosen = null }, { version++ }, { open(it) })
            }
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
                            Column(Modifier.padding(start = 12.dp)) { Text(contactDisplayName(label(e))); Text(e.numbers.firstOrNull() ?: "", color = Color.Gray, fontSize = 12.sp) }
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
private fun SpamReportDialog(onDismiss: () -> Unit) {
    var phone by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("spam") }
    var details by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Report spam number") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(phone, { phone = it }, label = { Text("Phone number with country code") }, singleLine = true)
            listOf("spam", "telemarketing", "scam_suspected", "harassment", "other").forEach { option ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = category == option, onClick = { category = option })
                    Text(option.replace('_', ' ').replaceFirstChar { it.uppercase() })
                }
            }
            OutlinedTextField(details, { if (it.length <= 500) details = it }, label = { Text("Details (optional)") })
            if (result.isNotBlank()) Text(result)
        } },
        confirmButton = { TextButton(enabled = !busy && phone.isNotBlank(), onClick = {
            busy = true
            scope.launch {
                runCatching { AuthRepository.submitCallerSpamReport(phone.trim(), category, details.trim()) }
                    .onSuccess { result = "Report submitted for review."; busy = false }
                    .onFailure { result = it.message ?: "Could not submit report."; busy = false }
            }
        }) { Text(if (busy) "Submitting…" else "Submit report") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } })
}
