package com.takiyudeen.smartpresenceassistant

import android.app.role.RoleManager
import android.content.*
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import java.io.File

object LocalProfile {
    fun prefs(c: Context): SharedPreferences = c.getSharedPreferences("local_profile", Context.MODE_PRIVATE)
    fun done(c: Context) = prefs(c).getBoolean("done", false)
    fun photo(c: Context) = File(c.filesDir, "profile_photo")
}

@Composable
private fun Page(modifier: Modifier, title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium); content()
        }
    }
}

@Composable
private fun Photo(version: Int) {
    val c = LocalContext.current
    val image = remember(version) { BitmapFactory.decodeFile(LocalProfile.photo(c).path,
        BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap() }
    if (image != null) Image(image, "Profile photo", Modifier.size(96.dp).clip(CircleShape), contentScale = ContentScale.Crop)
}

@Composable
fun ProfileEditor(onDone: () -> Unit) {
    val c = LocalContext.current
    val p = LocalProfile.prefs(c)
    var name by remember { mutableStateOf(p.getString("name", "") ?: "") }
    var phone by remember { mutableStateOf(p.getString("phone", "") ?: "") }
    var second by remember { mutableStateOf(p.getString("second", "") ?: "") }
    var version by remember { mutableIntStateOf(0) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) runCatching {
            c.contentResolver.openInputStream(uri)!!.use { input -> LocalProfile.photo(c).outputStream().use { input.copyTo(it) } }
            version++
        }
    }
    Page(Modifier.statusBarsPadding(), if (LocalProfile.done(c)) "Edit profile" else "Welcome to Smart Presence caller") {
        Text("Your profile stays on this phone. No account needed.")
        Photo(version)
        TextButton({ pick.launch("image/*") }) { Text("Choose photo") }
        OutlinedTextField(name, { name = it }, label = { Text("Display name") })
        OutlinedTextField(phone, { phone = it }, label = { Text("Phone number") })
        OutlinedTextField(second, { second = it }, label = { Text("Second number (optional)") })
        Button({
            p.edit().putString("name", name.trim()).putString("phone", phone.trim())
                .putString("second", second.trim()).putBoolean("done", true).apply()
            onDone()
        }, enabled = name.isNotBlank()) { Text("Save") }
    }
}

@Composable
fun RoleRow(label: String, roleName: String) {
    val c = LocalContext.current
    if (Build.VERSION.SDK_INT < 29) { Text("$label: needs Android 10 or newer"); return }
    val roles = c.getSystemService(RoleManager::class.java)
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1500); tick++ } }
    val held = remember(tick) { roles.isRoleHeld(roleName) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { tick++ }
    if (!held) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(label + "\nNot enabled")
        Button({ ask.launch(roles.createRequestRoleIntent(roleName)) }) { Text("Enable") }
    }
}

@Composable
fun MessagesPage(modifier: Modifier) = Page(modifier, "Messages") {
    Text("The SMS inbox is not built yet, so keep your current messaging app as default.")
    Text("Automatic replies are set up under Caller Assistant.")
}

@Composable
fun YouPage(modifier: Modifier, open: (String) -> Unit) {
    val c = LocalContext.current
    val p = LocalProfile.prefs(c)
    val name = p.getString("name", "")?.trim().orEmpty().ifBlank { "Your profile" }
    val phone = p.getString("phone", "").orEmpty()
    val historyCount = remember { PresenceLocalStore.history(c).size }
    val scheduleCount = remember { PresenceLocalStore.schedules(c).count { it.enabled } }
    var unavailable by remember { mutableStateOf("") }

    Surface(modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = Color.White, fontSize = 22.sp, maxLines = 1)
                TextButton(onClick = { open("Settings") }) { Text("⚙ Settings", color = Color(0xFF8DBBFF)) }
            }
            Surface(color = Color(0xFF111318), shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Photo(0)
                    Text(name, color = Color.White, fontSize = 21.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    if (phone.isNotBlank()) Text(phone, color = Color(0xFF9BAAC0), fontSize = 14.sp)
                    Button(onClick = { open("Edit profile") }, modifier = Modifier.fillMaxWidth(0.82f)) { Text("✎  Edit profile") }
                }
            }
            ProfileActionRow("🏆", "Rewards", "Rewards are not available in Smart Presence yet.") { unavailable = "Rewards are not available yet." }
            ProfileActionRow("🛡", "Manage blocking", "Review supported call-screening and device settings.") { open("Settings") }
            ProfileActionRow("★", "Upgrade to Premium", "Explore Smart Presence Premium.") { open("Premium") }
            ProfileActionRow("◉", "Who viewed your profile", "Profile-view tracking is not available.") { unavailable = "Smart Presence does not currently collect profile-view data." }
            ProfileActionRow("⌕", "Who searched for me", "Search tracking is not available.") { unavailable = "Smart Presence does not currently collect profile-search data." }
            ProfileActionRow("▣", "Contact requests", "No contact-request service is connected.") { unavailable = "Contact requests are not supported yet." }
            Surface(color = Color(0xFF111318), shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Your Smart Presence stats", color = Color.White, fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column { Text("$historyCount", color = Color.White, fontSize = 23.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold); Text("Activity records", color = Color(0xFF9BAAC0), fontSize = 12.sp) }
                        Column { Text("$scheduleCount", color = Color.White, fontSize = 23.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold); Text("Active schedules", color = Color(0xFF9BAAC0), fontSize = 12.sp) }
                    }
                    TextButton(onClick = { open("Activity") }) { Text("View activity history") }
                }
            }
            Text("Smart Presence caller · Nexus Technologies", color = Color(0xFF7F8998), fontSize = 11.sp)
        }
    }
    if (unavailable.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { unavailable = "" },
            confirmButton = { TextButton(onClick = { unavailable = "" }) { Text("OK") } },
            title = { Text("Not available yet") },
            text = { Text(unavailable) }
        )
    }
}

@Composable
private fun ProfileActionRow(icon: String, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = Color(0xFF111318),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 22.sp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                Text(subtitle, color = Color(0xFF9BAAC0), fontSize = 11.sp)
            }
            Text("›", color = Color(0xFF9BAAC0), fontSize = 22.sp)
        }
    }
}
