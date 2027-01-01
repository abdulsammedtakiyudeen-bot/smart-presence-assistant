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
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(label + "\n" + if (held) "Enabled" else "Not enabled")
        if (!held) Button({ ask.launch(roles.createRequestRoleIntent(roleName)) }) { Text("Enable") }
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
    Page(modifier, p.getString("name", "You") ?: "You") {
        Photo(0)
        Text(p.getString("phone", "") ?: "")
        Button({ open("Edit profile") }) { Text("Edit profile") }
        if (Build.VERSION.SDK_INT >= 29) RoleRow("Caller ID and screening", RoleManager.ROLE_CALL_SCREENING)
        listOf("Settings" to "Settings", "Smart Presence" to "Home", "Tasks" to "Tasks", "Focus and reports" to "Productivity",
            "Schedule" to "Schedule", "Activity" to "Activity").forEach { (label, route) ->
            TextButton({ open(route) }, Modifier.fillMaxWidth()) { Text(label) }
        }
        Text("Smart Presence caller by Nexus Technologies")
    }
}
