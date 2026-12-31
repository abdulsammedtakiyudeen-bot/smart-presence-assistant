package com.takiyudeen.smartpresenceassistant

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import io.github.jan.supabase.auth.handleDeeplinks
import java.util.Calendar

private val Navy = Color(0xFF101A2C)
private val Panel = Color(0xFF1B2940)
private val Mint = Color(0xFF55D6B0)
private val Muted = Color(0xFF9BAAC0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SupabaseClient.client.handleDeeplinks(intent)
        setContent {
            var loggedIn by remember { mutableStateOf(AuthRepository.isLoggedIn()) }
            var recovery by remember { mutableStateOf(intent.data?.getQueryParameter("type") == "recovery" || intent.data?.fragment?.contains("type=recovery") == true) }
            MaterialTheme(colorScheme = darkColorScheme(primary = Mint, background = Navy, surface = Panel, onSurface = Color.White)) {
                when {
                    recovery -> ResetPasswordScreen { recovery = false; loggedIn = true }
                    loggedIn -> PresenceApp { kotlinx.coroutines.MainScope().launch { AuthRepository.signOut(); loggedIn = false } }
                    else -> AuthScreen { loggedIn = true }
                }
            }
        }
    }
}

@Composable
private fun AuthScreen(onAuthenticated: () -> Unit) {
    var page by remember { mutableStateOf("login") }
    var name by remember { mutableStateOf("") }; var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }; var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }; var resend by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(Navy).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("SMART PRESENCE", color = Mint, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("Your time, respected.", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(22.dp))
        if (page == "signup") OutlinedTextField(name, { name = it }, label = { Text("Full name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(email, { email = it }, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth())
        if (page != "forgot") OutlinedTextField(password, { password = it }, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message, color = Mint, modifier = Modifier.padding(vertical = 10.dp))
        Button(onClick = {
            scope.launch {
                busy = true; message = ""
                try {
                    when(page) {
                        "signup" -> { AuthRepository.signUp(name, email, password); resend = true; page = "login"; password = ""; message = "Account created. Check your email to verify it." }
                        "forgot" -> { AuthRepository.forgotPassword(email); message = "If the account exists, recovery instructions have been sent." }
                        else -> { AuthRepository.signIn(email, password); onAuthenticated() }
                    }
                } catch(e: Exception) { message = e.message ?: "Something went wrong." } finally { busy = false }
            }
        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if(busy) "Please wait…" else when(page) { "signup" -> "Create account"; "forgot" -> "Send recovery email"; else -> "Log in" }) }
        if (resend && page == "login") TextButton(onClick = { scope.launch { runCatching { AuthRepository.resendVerification(email) }.onSuccess { message = "Verification email requested." }.onFailure { message = it.message ?: "Unable to resend." } } }) { Text("Resend verification email") }
        TextButton(onClick = { page = if(page == "login") "signup" else "login"; message = "" }) { Text(if(page == "login") "Create a new account" else "Back to login") }
        if(page == "login") TextButton(onClick = { page = "forgot"; message = "" }) { Text("Forgot password?") }
        Spacer(Modifier.height(24.dp)); Text("Powered by Nexus Technologies", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun ResetPasswordScreen(onDone: () -> Unit) {
    var p by remember { mutableStateOf("") }; var q by remember { mutableStateOf("") }; var msg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(Navy).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("Reset password", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(p, { p = it }, label = { Text("New password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(q, { q = it }, label = { Text("Confirm password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        Text(msg, color = Mint)
        Button(onClick = { if(p.length < 8 || p != q) msg = "Use at least 8 characters and make both passwords match." else scope.launch { runCatching { AuthRepository.changePassword(p) }.onSuccess { onDone() }.onFailure { msg = it.message ?: "Unable to update password." } } }, modifier = Modifier.fillMaxWidth()) { Text("Update password") }
    }
}

@Composable
private fun PresenceApp(onSignOut: () -> Unit) {
    var tab by remember { mutableStateOf("Home") }
    var mode by remember { mutableStateOf("Available") }; var custom by remember { mutableStateOf("") }
    var returnAt by remember { mutableStateOf<String?>(null) }; var error by remember { mutableStateOf("") }
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { runCatching { AvailabilityRepository.loadMyAvailability() }.onSuccess { mode = it.mode; custom = it.customMessage.orEmpty(); returnAt = it.returnAt }.onFailure { error = it.message ?: "Could not load your presence." } }
    Scaffold(containerColor = Navy, bottomBar = {
        NavigationBar(containerColor = Panel) {
            listOf("Home" to Icons.Default.Home, "Schedule" to Icons.Default.CalendarMonth, "Activity" to Icons.Default.History, "Settings" to Icons.Default.Settings).forEach { (label, icon) ->
                NavigationBarItem(selected = tab == label, onClick = { tab = label }, icon = { Icon(icon, null) }, label = { Text(label) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = Mint, selectedTextColor = Mint, indicatorColor = Navy, unselectedIconColor = Muted, unselectedTextColor = Muted))
            }
        }
    }) { pad ->
        when(tab) {
            "Home" -> HomeScreen(Modifier.padding(pad), mode, { new -> mode = new; scope.launch { runCatching { AvailabilityRepository.saveAvailability(new, custom, returnAt) }.onFailure { error = it.message ?: "Save failed" }; PresenceLocalStore.addHistory(context, "Presence changed", "Changed to $new") } }, custom, { custom = it }, returnAt, { returnAt = it }, error, { scope.launch { runCatching { AvailabilityRepository.saveAvailability(mode, custom, returnAt) }.onSuccess { error = "Saved successfully." }.onFailure { error = it.message ?: "Save failed." } } }, onSignOut)
            "Schedule" -> ScheduleScreen(Modifier.padding(pad))
            "Activity" -> ActivityScreen(Modifier.padding(pad))
            else -> SettingsScreen(Modifier.padding(pad), onSignOut)
        }
    }
}

@Composable
private fun HomeScreen(mod: Modifier, mode: String, onMode: (String)->Unit, custom: String, onCustom: (String)->Unit, returnAt: String?, onReturn: (String)->Unit, error: String, onSave: ()->Unit, onSignOut: ()->Unit) {
    val context = LocalContext.current
    val modes = listOf("Available", "Class", "Study", "Meeting", "Rest", "Custom")
    LazyColumn(mod.padding(horizontal = 18.dp), contentPadding = PaddingValues(vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("SMART PRESENCE", color = Mint, fontWeight = FontWeight.Bold, letterSpacing = 2.sp); Text("Your time, respected.", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold) }; TextButton(onClick = onSignOut) { Text("Sign out", color = Mint) } } }
        item { CardBox { Text("CURRENT PRESENCE", color = Muted, fontSize = 11.sp); Text(mode, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold); Text(if(mode == "Available") "You're open to calls and messages." else "Your selected presence is active.", color = Muted) } }
        item { Text("Choose your mode", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { modes.chunked(2).forEach { pair -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { pair.forEach { m -> Surface(Modifier.weight(1f).clickable { onMode(m) }, color = if(mode == m) Mint else Panel, shape = RoundedCornerShape(14.dp)) { Text(m, color = if(mode == m) Navy else Color.White, modifier = Modifier.padding(17.dp), fontWeight = FontWeight.SemiBold) } }; if(pair.size == 1) Spacer(Modifier.weight(1f)) } } } }
        item { Text("Custom message", color = Color.White, fontWeight = FontWeight.Bold); OutlinedTextField(custom, onCustom, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Add a message people can see") }, minLines = 2) }
        item { Text("Automatic return", color = Color.White, fontWeight = FontWeight.Bold); Text(returnAt ?: "No return time set", color = Muted); Button(onClick = { val c = Calendar.getInstance(); DatePickerDialog(context, { _, y, mo, d -> c.set(y,mo,d); TimePickerDialog(context,{ _, h, mi -> c.set(Calendar.HOUR_OF_DAY,h); c.set(Calendar.MINUTE,mi); onReturn(c.time.toInstant().toString()) },c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE),false).show() },c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show() }, modifier = Modifier.fillMaxWidth()) { Text("Choose return date and time") } }
        item { Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text("Save presence settings") }; if(error.isNotBlank()) Text(error, color = Mint) }
        item { CardBox { Text("Automatic reply preview", color = Mint, fontWeight = FontWeight.Bold); Text(custom.ifBlank { if(mode == "Available") "I'm available now. Feel free to reach out." else "I'm currently $mode. I'll get back to you when I'm available." }, color = Color.White) } }
        item { Text("Call and message automation depends on Android permissions, selected system roles and supported platform capabilities.", color = Muted, fontSize = 12.sp) }
    }
}

@Composable
private fun ScheduleScreen(mod: Modifier) {
    val context = LocalContext.current
    var schedules by remember { mutableStateOf(PresenceLocalStore.schedules(context)) }
    var title by remember { mutableStateOf("My schedule") }; var mode by remember { mutableStateOf("Study") }
    var start by remember { mutableStateOf("09:00") }; var end by remember { mutableStateOf("11:00") }
    var days by remember { mutableStateOf(setOf(2,3,4,5,6)) }; var note by remember { mutableStateOf("") }
    val dayNames = listOf("Sun","Mon","Tue","Wed","Thu","Fri","Sat")
    Column(mod.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Schedules", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("Create repeating local schedules. They are stored on this device.", color = Muted)
        OutlinedTextField(title, { title = it }, label = { Text("Schedule name") }, modifier = Modifier.fillMaxWidth())
        var expanded by remember { mutableStateOf(false) }
        Box { OutlinedButton(onClick = { expanded = true }) { Text("Presence: $mode") }; DropdownMenu(expanded, { expanded = false }) { listOf("Class","Study","Meeting","Rest","Available").forEach { DropdownMenuItem(text = { Text(it) }, onClick = { mode = it; expanded = false }) } } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { val c=Calendar.getInstance(); TimePickerDialog(context,{ _,h,m -> start="%02d:%02d".format(h,m) },c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE),true).show() }, modifier = Modifier.weight(1f)) { Text("Start $start") }
            OutlinedButton(onClick = { val c=Calendar.getInstance(); TimePickerDialog(context,{ _,h,m -> end="%02d:%02d".format(h,m) },c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE),true).show() }, modifier = Modifier.weight(1f)) { Text("End $end") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { dayNames.forEachIndexed { i,d -> FilterChip(selected = (i+1) in days, onClick = { days = if((i+1) in days) days - (i+1) else days + (i+1) }, label = { Text(d) }) } }
        Button(onClick = {
            fun parse(s:String)=s.split(":").let { it[0].toInt() to it[1].toInt() }
            val (sh,sm)=parse(start); val (eh,em)=parse(end)
            if(days.isEmpty() || (sh*60+sm)==(eh*60+em)) note = "Choose at least one day and a valid time range."
            else { schedules = schedules + PresenceSchedule(System.currentTimeMillis(), title.ifBlank { "My schedule" }, mode, days, sh, sm, eh, em, true); PresenceLocalStore.saveSchedules(context,schedules); ScheduleAlarmManager.armNext(context); note = "Schedule saved on this device."; PresenceLocalStore.addHistory(context,"Schedule created","$title · $mode") }
        }, modifier = Modifier.fillMaxWidth()) { Text("Add schedule") }
        if(note.isNotBlank()) Text(note, color = Mint)
        HorizontalDivider(color = Muted)
        schedules.forEach { s -> CardBox { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(s.title, color = Color.White, fontWeight = FontWeight.Bold); Text("${s.mode} · ${s.days.sorted().joinToString { dayNames[it-1] }} · %02d:%02d–%02d:%02d".format(s.startHour,s.startMinute,s.endHour,s.endMinute), color = Muted) }; TextButton(onClick = { schedules = schedules.filterNot { it.id == s.id }; PresenceLocalStore.saveSchedules(context,schedules); note = "Schedule removed." }) { Text("Remove", color = Mint) } } } }
    }
}

@Composable
private fun ActivityScreen(mod: Modifier) {
    val context = LocalContext.current
    var rows by remember { mutableStateOf(PresenceLocalStore.history(context)) }
    Column(mod.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Activity history", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("Recent changes recorded on this device.", color = Muted)
        if(rows.isEmpty()) Text("No activity recorded yet.", color = Muted)
        rows.forEach { e -> CardBox { Text(e.title, color = Color.White, fontWeight = FontWeight.Bold); Text(e.detail, color = Muted); Text(e.time, color = Mint, fontSize = 11.sp) } }
        OutlinedButton(onClick = { context.getSharedPreferences("presence_local_store",0).edit().remove("history").apply(); rows = emptyList() }) { Text("Clear history") }
    }
}

@Composable
private fun SettingsScreen(mod: Modifier, onSignOut: ()->Unit) {
    val context = LocalContext.current
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var name by remember { mutableStateOf("") }; var phone by remember { mutableStateOf("") }; var profession by remember { mutableStateOf("") }; var bio by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { runCatching { AuthRepository.loadMyProfile() }.onSuccess { profile=it; name=it.displayName.orEmpty(); phone=it.phoneNumber.orEmpty(); profession=it.profession.orEmpty(); bio=it.bio.orEmpty() }.onFailure { msg=it.message ?: "Profile unavailable" } }
    LazyColumn(mod.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom=22.dp)) {
        item { Text("Settings", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
        item { CardBox { Text("My profile", color = Mint, fontWeight = FontWeight.Bold); OutlinedTextField(name,{name=it},label={Text("Display name")},modifier=Modifier.fillMaxWidth()); OutlinedTextField(phone,{phone=it},label={Text("Phone number")},modifier=Modifier.fillMaxWidth()); OutlinedTextField(profession,{profession=it},label={Text("Profession")},modifier=Modifier.fillMaxWidth()); OutlinedTextField(bio,{bio=it},label={Text("About me")},modifier=Modifier.fillMaxWidth(),minLines=2); Button(enabled=!busy,onClick={scope.launch { busy=true; runCatching { AuthRepository.updateMyProfile(name,phone,profession,bio) }.onSuccess { msg="Profile saved." }.onFailure { msg=it.message ?: "Save failed" }; busy=false }}) { Text(if(busy) "Saving…" else "Save profile") }; Text(msg,color=Mint) } }
        item { CardBox { Text("Permissions & Android settings", color=Mint, fontWeight=FontWeight.Bold); Text("Notifications",color=Color.White); Text("Allow notifications so the app can inform you when scheduled presence changes.",color=Muted); Button(onClick={ context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName)) }) { Text("Open notification settings") }; Text("Exact alarms",color=Color.White); Text("Some Android versions require you to allow alarms in system settings.",color=Muted); Button(onClick={ if(android.os.Build.VERSION.SDK_INT>=31) context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:"+context.packageName))) }) { Text("Open alarm permission settings") } } }
        item { CardBox { Text("Premium",color=Mint,fontWeight=FontWeight.Bold); Text("$1.50/month or $18/year · 3-day trial for eligible new accounts",color=Color.White); Text("Purchases are not enabled in this build. A secure server-side checkout and verified entitlement flow must be connected before accepting payments.",color=Muted) } }
        item { CardBox { Text("Call and message features",color=Mint,fontWeight=FontWeight.Bold); Text("Android controls call screening and default messaging roles. This build does not silently reject calls, send SMS, or bypass system permissions.",color=Muted) } }
        item { CardBox { Text("About Smart Presence Assistant",color=Mint,fontWeight=FontWeight.Bold); Text("A calmer way to communicate your availability.",color=Color.White); Text("Created by Nexus Technologies.",color=Muted); Text("Version 1.1.0",color=Muted) } }
        item { OutlinedButton(onClick=onSignOut,modifier=Modifier.fillMaxWidth()) { Text("Sign out") } }
    }
}

@Composable
private fun CardBox(content: @Composable ColumnScope.()->Unit) {
    Surface(color=Panel, shape=RoundedCornerShape(18.dp), modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp), content=content)
    }
}
