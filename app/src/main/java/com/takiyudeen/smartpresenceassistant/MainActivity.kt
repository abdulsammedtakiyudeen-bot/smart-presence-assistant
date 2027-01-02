package com.takiyudeen.smartpresenceassistant

import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.app.role.RoleManager
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.clip
import coil.compose.AsyncImage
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

private val Navy = Color(0xFF000000)
private val Panel = Color(0xFF17181C)
private val Mint = Color(0xFF3B8CFF)
private val Muted = Color(0xFF9BAAC0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SupabaseClient.client.handleDeeplinks(intent)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 4102)
        }
        setContent {
            var setup by remember { mutableStateOf(!LocalProfile.done(this)) }
            MaterialTheme(colorScheme = darkColorScheme(primary = Mint, background = Navy, surface = Panel, onSurface = Color.White)) {
                if (setup) ProfileEditor { setup = false }
                else PresenceApp(initialTab = when {
                    intent.getBooleanExtra(EXTRA_OPEN_ACTIVITY_REPORT, false) -> "Activity"
                    intent.getBooleanExtra(EXTRA_OPEN_TASKS, false) -> "Tasks"
                    else -> "Calls"
                }) {}
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_ACTIVITY_REPORT = "open_activity_report"
        const val EXTRA_OPEN_TASKS = "open_tasks"
    }
}


@Composable
private fun PresenceApp(initialTab: String = "Home", onSignOut: () -> Unit) {
    var tab by remember { mutableStateOf(initialTab) }
    var taskToFocus by remember { mutableStateOf<SmartTask?>(null) }
    var mode by remember { mutableStateOf("Available") }; var custom by remember { mutableStateOf("") }
    var returnAt by remember { mutableStateOf<String?>(null) }; var error by remember { mutableStateOf("") }
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(1500); mode = CallAssistantStore.activeMode(context) }
    Scaffold(containerColor = Navy, bottomBar = {
        NavigationBar(containerColor = Color(0xFF17191E), tonalElevation = 0.dp) {
            listOf("Calls" to Icons.Default.Call, "Messages" to Icons.Default.Email, "Caller Assistant" to Icons.Default.Security, "Premium" to Icons.Default.Star, "You" to Icons.Default.Person).forEach { (label, icon) ->
                NavigationBarItem(selected = tab == label, onClick = { tab = label },
                    icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp)) },
                    label = { Text(if (label == "Caller Assistant") "Assistant" else label, fontSize = (11f / androidx.compose.ui.platform.LocalDensity.current.fontScale).sp, maxLines = 1, softWrap = false) },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = Color(0xFF2585FF), selectedTextColor = Color(0xFF2585FF), indicatorColor = Color(0xFF102A4E), unselectedIconColor = Muted, unselectedTextColor = Muted))
            }
        }
    }) { pad ->
        val setMode: (String) -> Unit = { new -> mode = new; CallAssistantStore.setActiveMode(context, new); scope.launch { runCatching { AvailabilityRepository.saveAvailability(new, custom, returnAt); AvailabilityReturnManager.schedule(context, returnAt) }.onFailure { error = it.message ?: "Save failed" }; PresenceLocalStore.addHistory(context, "Presence changed", "Changed to $new") } }
 androidx.activity.compose.BackHandler(tab != "Calls") { tab = "Calls" }
 when(tab) {
            "Home" -> HomeScreen(Modifier.padding(pad), mode, setMode, custom, { custom = it }, returnAt, { returnAt = it }, error, { scope.launch { runCatching { AvailabilityRepository.saveAvailability(mode, custom, returnAt); AvailabilityReturnManager.schedule(context, returnAt) }.onSuccess { error = "Saved successfully." }.onFailure { error = it.message ?: "Save failed." } } }, onSignOut, taskToFocus, { taskToFocus = null }, onOpenPremium = { tab = "Premium" }, onOpen = { tab = it })
            "Productivity" -> ProductivityPage(Modifier.padding(pad), mode, setMode, taskToFocus, { taskToFocus = null }, { tab = "Premium" })
            "Caller Assistant" -> CallsPage(Modifier.padding(pad), mode, setMode)
            "Calls" -> CallsHub(Modifier.padding(pad))
            "Messages" -> MessagesPage(Modifier.padding(pad))
            "You" -> YouPage(Modifier.padding(pad)) { tab = it }
            "Edit profile" -> ProfileEditor { tab = "You" }
            "Tasks" -> SmartTaskManagerScreen(Modifier.padding(pad), isPremium = false, onOpenPremium = { tab = "Premium" }, onStartFocus = { task -> taskToFocus = task; tab = "Productivity" })
            "Schedule" -> ScheduleScreen(Modifier.padding(pad))
            "Activity" -> ActivityScreen(Modifier.padding(pad))
            "Profile" -> ProfileScreen(Modifier.padding(pad), onOpenSettings = { tab = "Settings" }, onOpenPremium = { tab = "Premium" }, onSignOut = onSignOut)
            "Premium" -> PremiumMembershipScreen(Modifier.padding(pad), onBack = { tab = "Profile" })
            else -> SettingsScreen(Modifier.padding(pad), onSignOut, onBack = { tab = "You" }, onOpenPremium = { tab = "Premium" }, onOpenProfile = { tab = "Edit profile" }, onOpenAssistant = { tab = "Caller Assistant" })
        }
    }
}

@Composable
private fun HomeScreen(mod: Modifier, mode: String, onMode: (String)->Unit, custom: String, onCustom: (String)->Unit, returnAt: String?, onReturn: (String)->Unit, error: String, onSave: ()->Unit, onSignOut: ()->Unit, taskToFocus: SmartTask?, onTaskFocusStarted: () -> Unit, onOpenPremium: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    LaunchedEffect(Unit) { runCatching { AuthRepository.loadMyProfile() }.onSuccess { profile = it } }
    val greetingName = profile?.displayName?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "there"
    val modes = listOf("Available", "Class", "Study", "Meeting", "Rest", "Driving", "Custom")
    var returnSeconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(returnAt) {
        while (!returnAt.isNullOrBlank()) {
            val target = runCatching { java.time.Instant.parse(returnAt).toEpochMilli() }.getOrNull() ?: 0L
            returnSeconds = ((target - System.currentTimeMillis()).coerceAtLeast(0L) + 999L) / 1000L
            if (returnSeconds <= 0L) break
            kotlinx.coroutines.delay(1000)
        }
    }
    LazyColumn(mod.padding(horizontal = 18.dp), contentPadding = PaddingValues(vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { if (!profile?.avatarUrl.isNullOrBlank()) { AsyncImage(model = profile?.avatarUrl, contentDescription = "Profile photo", modifier = Modifier.size(54.dp).clip(RoundedCornerShape(27.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop) } else { Surface(modifier = Modifier.size(54.dp), shape = RoundedCornerShape(27.dp), color = Panel, border = BorderStroke(1.dp, Mint.copy(alpha = 0.5f))) { Box(contentAlignment = Alignment.Center) { Text(greetingName.take(1).uppercase(), color = Mint, fontSize = 22.sp, fontWeight = FontWeight.Bold) } } }; Column(Modifier.weight(1f)) { Text("Hi $greetingName,", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold); Text("Your time, respected.", color = Muted, fontSize = 13.sp) }; Icon(Icons.Default.VerifiedUser, contentDescription = "Smart Presence Assistant", tint = Mint) } }
        item {
            val open = SmartTaskStore.load(context).count { !it.completed }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(Triple("Daily Productivity Intelligence", "Focus timer and reports", "Productivity"),
                    Triple("Smart Task Manager", "$open tasks to do", "Tasks"),
                    Triple("Call & Message Assistant", "Current mode: $mode", "Caller Assistant")).forEach { (title, sub, page) ->
                    Surface({ onOpen(page) }, Modifier.fillMaxWidth(), color = Panel, shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(18.dp)) { Text(title, color = Mint, fontWeight = FontWeight.Bold); Text(sub, color = Color.White) }
                    }
                }
            }
        }
        item { CardBox { Text("CURRENT PRESENCE", color = Muted, fontSize = 11.sp); Text(mode, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold); Text(if(mode == "Available") "You're open to calls and messages." else "Your selected presence is active.", color = Muted) } }
        item { Text("Choose your mode", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { modes.chunked(2).forEach { pair -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { pair.forEach { m -> Surface(Modifier.weight(1f).clickable { onMode(m) }, color = if(mode == m) Mint else Panel, shape = RoundedCornerShape(14.dp)) { Text(m, color = if(mode == m) Navy else Color.White, modifier = Modifier.padding(17.dp), fontWeight = FontWeight.SemiBold) } }; if(pair.size == 1) Spacer(Modifier.weight(1f)) } } } }
        item { Text("Custom message", color = Color.White, fontWeight = FontWeight.Bold); OutlinedTextField(custom, onCustom, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Add a message people can see") }, minLines = 2) }
        item { Text("Automatic return", color = Color.White, fontWeight = FontWeight.Bold); Text(returnAt ?: "No return time set", color = Muted); if (!returnAt.isNullOrBlank()) Text(if (returnSeconds > 0L) "Returns to Available in %02d:%02d:%02d".format(returnSeconds / 3600L, (returnSeconds % 3600L) / 60L, returnSeconds % 60L) else "Return time reached. Save or refresh your presence.", color = Mint, fontWeight = FontWeight.SemiBold); Button(onClick = { val c = Calendar.getInstance(); DatePickerDialog(context, { _, y, mo, d -> c.set(y,mo,d); TimePickerDialog(context,{ _, h, mi -> c.set(Calendar.HOUR_OF_DAY,h); c.set(Calendar.MINUTE,mi); onReturn(c.time.toInstant().toString()) },c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE),false).show() },c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show() }, modifier = Modifier.fillMaxWidth()) { Text("Choose return date and time") } }
        item { Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text("Save presence settings") }; if(error.isNotBlank()) Text(error, color = Mint) }
        item { CardBox { Text("Automatic reply preview", color = Mint, fontWeight = FontWeight.Bold); Text(custom.ifBlank { if(mode == "Available") "I'm available now. Feel free to reach out." else "I'm currently $mode. I'll get back to you when I'm available." }, color = Color.White) } }
        item { Text("Call and message automation depends on Android permissions, selected system roles and supported platform capabilities.", color = Muted, fontSize = 12.sp) }
    }
}

@Composable
private fun DailyProductivitySection(mode: String, onMode: (String) -> Unit, taskToFocus: SmartTask?, onTaskFocusStarted: () -> Unit, isPremium: Boolean, onOpenPremium: () -> Unit) {
    val context = LocalContext.current
    val reminderEnabled = remember { mutableStateOf(DailyProductivityManager.reminderEnabled(context)) }
    var reminderHour by remember { mutableIntStateOf(DailyProductivityManager.reminderHour(context)) }
    var reminderMinute by remember { mutableIntStateOf(DailyProductivityManager.reminderMinute(context)) }
    var checkedIn by remember { mutableStateOf(DailyProductivityManager.hasCheckedInToday(context)) }
    var minutes by remember { mutableIntStateOf(DailyProductivityManager.focusMinutes(context)) }
    var previousMode by remember { mutableStateOf(DailyProductivityManager.previousMode(context)) }
    var focusMode by remember { mutableStateOf(DailyProductivityManager.focusMode(context)) }
    var endAt by remember { mutableLongStateOf(DailyProductivityManager.focusEndAt(context)) }
    var secondsLeft by remember { mutableIntStateOf(
        if (endAt > System.currentTimeMillis()) ((endAt - System.currentTimeMillis() + 999L) / 1000L).toInt() else minutes * 60
    ) }
    var status by remember { mutableStateOf("") }
    var soundEnabled by remember { mutableStateOf(DailyProductivityManager.focusSoundEnabled(context)) }
    var associatedTask by remember { mutableStateOf(DailyProductivityManager.focusTaskTitle(context)) }
    val running = endAt > System.currentTimeMillis()
    val pauseStore = remember { AccountScopedPreferences.get(context, "focus_pause") }
    var pausedLeft by remember { mutableIntStateOf(pauseStore.getInt("left", 0)) }
    var timerHidden by remember { mutableStateOf(false) }
    val paused = pausedLeft > 0 && !running
    fun clearPause() { pauseStore.edit().clear().apply(); pausedLeft = 0 }
    fun endSession() {
        val back = if (paused) pauseStore.getString("previous", "Available") ?: "Available" else previousMode
        DailyProductivityManager.stopFocus(context); clearPause()
        endAt = 0L; secondsLeft = minutes * 60; associatedTask = null; onMode(back)
        status = "Stopped. Previous presence restored."
        PresenceLocalStore.addHistory(context, "Focus session interrupted", "Previous presence restored")
    }
    if ((running || paused) && !timerHidden) FocusFullScreen(
        if (paused) pausedLeft else secondsLeft,
        (if (paused) pauseStore.getInt("minutes", minutes) else minutes) * 60,
        associatedTask ?: pauseStore.getString("task", null), paused, soundEnabled,
        onSound = { soundEnabled = it; DailyProductivityManager.setFocusSoundEnabled(context, it) },
        onPause = {
            pausedLeft = secondsLeft
            pauseStore.edit().putInt("left", secondsLeft).putInt("minutes", minutes)
                .putString("previous", previousMode).putString("mode", focusMode)
                .putString("task", associatedTask).apply()
            DailyProductivityManager.stopFocus(context); endAt = 0L
        },
        onResume = {
            minutes = pauseStore.getInt("minutes", minutes)
            previousMode = pauseStore.getString("previous", "Available") ?: "Available"
            focusMode = pauseStore.getString("mode", focusMode) ?: focusMode
            associatedTask = pauseStore.getString("task", null)
            secondsLeft = pausedLeft
            DailyProductivityManager.startFocus(context, minutes, focusMode, previousMode,
                taskTitle = associatedTask, seconds = pausedLeft, resumed = true)
            endAt = DailyProductivityManager.focusEndAt(context); clearPause()
        },
        onEnd = { endSession() }, onHide = { timerHidden = true })

    LaunchedEffect(Unit) {
        DailyProductivityManager.reschedule(context)
        val storedEnd = DailyProductivityManager.focusEndAt(context)
        if (storedEnd > 0L && storedEnd <= System.currentTimeMillis()) {
            val restore = DailyProductivityManager.previousMode(context)
            DailyProductivityManager.finishFocus(context)
            onMode(restore)
            endAt = 0L
            status = "Your focus session finished while the app was closed. Previous presence restored."
        } else if (storedEnd > 0L) {
            endAt = storedEnd
            previousMode = DailyProductivityManager.previousMode(context)
            focusMode = DailyProductivityManager.focusMode(context)
            minutes = DailyProductivityManager.focusMinutes(context)
            associatedTask = DailyProductivityManager.focusTaskTitle(context)
        }
    }

    LaunchedEffect(secondsLeft, running, soundEnabled) {
        if (running && AccountScopedPreferences.get(context, "focus_sound").getBoolean("tick", false) && secondsLeft in 1..10) FocusTimerSound.playTick()
    }

    LaunchedEffect(endAt) {
        while (endAt > System.currentTimeMillis()) {
            secondsLeft = ((endAt - System.currentTimeMillis() + 999L) / 1000L).toInt()
            kotlinx.coroutines.delay(1000)
        }
        if (endAt > 0L) {
            val restore = DailyProductivityManager.previousMode(context)
            DailyProductivityManager.finishFocus(context)
            onMode(restore)
            endAt = 0L
            secondsLeft = minutes * 60
            status = "Session complete. Previous presence restored." + (associatedTask?.let { " Task: $it." } ?: "")
            associatedTask = null
        }
    }

    CardBox {
        Text("Daily productivity", color = Mint, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Daily availability check-in", color = Color.White, fontWeight = FontWeight.SemiBold)
        Text("Confirm your preferred presence for today.", color = Muted, fontSize = 12.sp)
        Button(onClick = {
            DailyProductivityManager.saveCheckIn(context)
            checkedIn = true
            PresenceLocalStore.addHistory(context, "Daily check-in", "Confirmed $mode for today")
            status = "Daily check-in saved on this device."
        }, modifier = Modifier.fillMaxWidth()) {
            Text(if (checkedIn) "Check-in saved for today" else "Complete daily check-in")
        }

        HorizontalDivider(color = Muted.copy(alpha = 0.35f))
        Text("Morning reminder", color = Color.White, fontWeight = FontWeight.SemiBold)
        Text("A daily reminder helps you confirm your availability for the day.", color = Muted, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (reminderEnabled.value) "Reminder is on" else "Reminder is off", color = Color.White)
                Text("Default time: 7:00 a.m.", color = Muted, fontSize = 11.sp)
            }
            Switch(checked = reminderEnabled.value, onCheckedChange = {
                reminderEnabled.value = it
                DailyProductivityManager.setMorningReminder(context, it, reminderHour, reminderMinute)
                status = if (it) "Daily morning reminder enabled." else "Daily morning reminder disabled."
            })
        }
        OutlinedButton(onClick = {
            TimePickerDialog(context, { _, hour, minute ->
                reminderHour = hour
                reminderMinute = minute
                DailyProductivityManager.setMorningReminder(context, reminderEnabled.value, hour, minute)
                status = "Morning reminder time saved."
            }, reminderHour, reminderMinute, false).show()
        }, modifier = Modifier.fillMaxWidth()) {
            Text("Reminder time: %02d:%02d".format(reminderHour, reminderMinute))
        }

        HorizontalDivider(color = Muted.copy(alpha = 0.35f))
        Text("Focus session timer", color = Color.White, fontWeight = FontWeight.SemiBold)
        val sessionsUsedToday = DailyProductivityManager.focusSessionsToday(context)
        val freeFocusLimitReached = !isPremium && sessionsUsedToday >= 2
        Text(if (isPremium) "Premium focus access" else "Free focus sessions: $sessionsUsedToday of 2 used today", color = Muted, fontSize = 11.sp)
        if (freeFocusLimitReached) {
            Text("You have used today’s two Free focus sessions. Premium includes expanded focus access.", color = Mint, fontSize = 12.sp)
            TextButton(onClick = onOpenPremium) { Text("Explore Premium", color = Mint) }
        }
        if (running && !associatedTask.isNullOrBlank()) Text("Focusing on: $associatedTask", color = Mint, fontWeight = FontWeight.SemiBold)
        else if (!running && taskToFocus != null) Text("Ready to focus on: ${taskToFocus.title}", color = Mint, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Countdown sounds", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(if (soundEnabled) "Gentle final-10-second ticks and a completion chime" else "Silent countdown", color = Muted, fontSize = 11.sp)
            }
            Switch(checked = soundEnabled, onCheckedChange = {
                soundEnabled = it
                DailyProductivityManager.setFocusSoundEnabled(context, it)
            })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(25, 45, 60, 90).forEach { value ->
                FilterChip(selected = minutes == value, onClick = {
                    if (!running) { minutes = value; secondsLeft = value * 60 }
                }, label = { Text("$value min") }, enabled = !running)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = focusMode == "Study", onClick = { focusMode = "Study" }, label = { Text("Study") }, enabled = !running)
            FilterChip(selected = focusMode == "Meeting", onClick = { focusMode = "Meeting" }, label = { Text("Busy") }, enabled = !running)
        }
        Text("%02d:%02d".format(secondsLeft / 60, secondsLeft % 60), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !running && !paused && !freeFocusLimitReached, onClick = {
                timerHidden = false
                previousMode = mode
                secondsLeft = minutes * 60
                endAt = System.currentTimeMillis() + minutes * 60_000L
                DailyProductivityManager.startFocus(context, minutes, focusMode, previousMode, taskToFocus?.id, taskToFocus?.title)
                associatedTask = taskToFocus?.title
                onTaskFocusStarted()
                onMode(focusMode)
                PresenceLocalStore.addHistory(context, "Focus session started", "$minutes minutes · $focusMode" + (taskToFocus?.title?.let { " · Task: $it" } ?: ""))
                status = "Focus session started. It will continue if you close the app."
            }, modifier = Modifier.weight(1f)) { Text("Start") }
            OutlinedButton(enabled = running, onClick = {
                val stoppedTask = associatedTask
                DailyProductivityManager.stopFocus(context)
                endAt = 0L
                secondsLeft = minutes * 60
                onMode(previousMode)
                status = "Stopped. Previous presence restored." + (stoppedTask?.let { " Focus on $it was interrupted." } ?: "")
                associatedTask = null
                PresenceLocalStore.addHistory(context, "Focus session interrupted", "Stopped after a partial session · Previous presence restored" + (stoppedTask?.let { " · Task: $it" } ?: ""))
            }, modifier = Modifier.weight(1f)) { Text("Stop & restore") }
        }
        if (running || paused) TextButton({ timerHidden = false }) { Text("Open full-screen timer") }
        if (status.isNotBlank()) Text(status, color = Mint, fontSize = 12.sp)
        Text("Focus sessions and reminders use Android alarms. Notifications may require permission in Android settings.", color = Muted, fontSize = 11.sp)
    }
}
@Composable
private fun ScheduleScreen(mod: Modifier) {
    val context = LocalContext.current
    var schedules by remember { mutableStateOf(PresenceLocalStore.schedules(context)) }
    var title by remember { mutableStateOf("My schedule") }
    var mode by remember { mutableStateOf("Study") }
    var start by remember { mutableStateOf("09:00") }
    var end by remember { mutableStateOf("11:00") }
    var days by remember { mutableStateOf(setOf(2,3,4,5,6)) }
    var note by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    val dayNames = listOf("Sun","Mon","Tue","Wed","Thu","Fri","Sat")
    fun persist(rows: List<PresenceSchedule>) {
        schedules = rows
        PresenceLocalStore.saveSchedules(context, rows)
        ScheduleAlarmManager.reconcile(context)
    }
    Column(mod.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Intelligent schedules", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("Repeat your availability automatically. If schedules overlap, the one that started most recently takes priority. Your previous presence is restored when all active schedules finish.", color = Muted)
        CardBox {
            Text("Create a recurring schedule", color = Mint, fontWeight = FontWeight.Bold)
            OutlinedTextField(title, { title = it }, label = { Text("Schedule name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Box {
                OutlinedButton(onClick = { expanded = true }) { Text("Presence: $mode") }
                DropdownMenu(expanded, { expanded = false }) {
                    listOf("Available","Class","Study","Meeting","Rest","Custom").forEach {
                        DropdownMenuItem(text = { Text(it) }, onClick = { mode = it; expanded = false })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val c=Calendar.getInstance()
                    TimePickerDialog(context,{ _,h,m -> start="%02d:%02d".format(h,m) },c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE),true).show()
                }, modifier = Modifier.weight(1f)) { Text("Start $start") }
                OutlinedButton(onClick = {
                    val c=Calendar.getInstance()
                    TimePickerDialog(context,{ _,h,m -> end="%02d:%02d".format(h,m) },c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE),true).show()
                }, modifier = Modifier.weight(1f)) { Text("End $end") }
            }
            Text("Repeat on", color = Color.White, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                dayNames.forEachIndexed { i,d ->
                    FilterChip(selected = (i+1) in days, onClick = {
                        days = if ((i+1) in days) days - (i+1) else days + (i+1)
                    }, label = { Text(d) })
                }
            }
            Button(onClick = {
                val a=start.split(":"); val b=end.split(":")
                val sh=a[0].toInt(); val sm=a[1].toInt(); val eh=b[0].toInt(); val em=b[1].toInt()
                if (days.isEmpty()) note = "Choose at least one day."
                else {
                    val row=PresenceSchedule(System.currentTimeMillis(),title.ifBlank { "My schedule" },mode,days,sh,sm,eh,em,true)
                    persist(schedules + row)
                    note = "Schedule saved. The next start or end is now armed."
                    PresenceLocalStore.addHistory(context,"Schedule created","${row.title} · $mode")
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Save schedule") }
        }
        if (note.isNotBlank()) Text(note, color = Mint)
        Text("Your schedules", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        if (schedules.isEmpty()) Text("No schedules created yet.", color = Muted)
        schedules.forEach { s ->
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.title, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("${s.mode} · ${s.days.sorted().joinToString { dayNames[it-1] }}", color = Muted)
                        Text("%02d:%02d–%02d:%02d".format(s.startHour,s.startMinute,s.endHour,s.endMinute) + if (s.endHour*60+s.endMinute <= s.startHour*60+s.startMinute) " (next day end)" else "", color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked=s.enabled,onCheckedChange={ enabled ->
                        persist(schedules.map { if(it.id==s.id) it.copy(enabled=enabled) else it })
                        note = if(enabled) "Schedule enabled." else "Schedule paused."
                    })
                }
                OutlinedButton(onClick = {
                    persist(schedules.filterNot { it.id == s.id })
                    note = "Schedule removed and alarms recalculated."
                }, modifier = Modifier.fillMaxWidth()) { Text("Remove schedule") }
            }
        }
    }
}

@Composable
private fun ActivityScreen(mod: Modifier) {
    val context = LocalContext.current
    var rows by remember { mutableStateOf(PresenceLocalStore.history(context)) }
    Column(mod.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Activity & call reports", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("A record of presence changes and call-screening events saved on this device.", color = Muted)
        CardBox {
            Text("Call report guide", color = Mint, fontWeight = FontWeight.Bold)
            Text("Call entries show the caller information Android provided, your active presence mode and the screening action requested. Android call screening cannot confirm whether a call was ultimately answered, missed or ended.", color = Muted, fontSize = 12.sp)
            Text("Tap a Smart Presence notification to open this report page.", color = Color.White, fontSize = 12.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { rows = PresenceLocalStore.history(context) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Refresh reports")
            }
            OutlinedButton(onClick = { PresenceLocalStore.clearHistory(context); rows = emptyList() }, modifier = Modifier.weight(1f)) {
                Text("Clear history")
            }
        }
        if(rows.isEmpty()) Text("No activity recorded yet.", color = Muted)
        rows.forEach { e ->
            CardBox {
                Text(e.title, color = Color.White, fontWeight = FontWeight.Bold)
                Text(e.detail, color = Muted)
                Text(e.time, color = Mint, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    mod: Modifier,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAssistant: () -> Unit
) {
    val context = LocalContext.current
    var category by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    val categories = listOf("General", "Calls", "Messaging", "Premium", "Privacy Center", "Block", "About", "Help")
    val shown = categories.filter { it.contains(query, ignoreCase = true) }

    @Composable
    fun SettingsCard(title: String, subtitle: String, action: () -> Unit) {
        Surface(onClick = action, color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 17.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, color = Muted, fontSize = 12.sp)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Muted)
            }
        }
    }

    LazyColumn(mod.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 30.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (category == null) onBack() else category = null }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Mint)
                }
                Column {
                    Text(category ?: "Settings", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    if (category == null) Text("Control how Smart Presence works on your device.", color = Muted, fontSize = 12.sp)
                }
            }
        }
        if (category == null) {
            item {
                CardBox {
                    Text("Default phone app", color = Mint, fontWeight = FontWeight.Bold)
                    Text("Set Smart Presence caller as your default phone app to use supported calling features.", color = Muted, fontSize = 12.sp)
                    if (Build.VERSION.SDK_INT >= 29) RoleRow("Default phone app", RoleManager.ROLE_DIALER)
                }
            }
            item { SettingsCard("Your profile", "Manage your profile photo and personal details", onOpenProfile) }
            item {
                OutlinedTextField(value = query, onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Search settings") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) })
            }
            items(shown) { item ->
                SettingsCard(item, when (item) {
                    "General" -> "Notifications, reminders and app preferences"
                    "Calls" -> "Caller identification, SIMs and call history"
                    "Messaging" -> "Automatic replies and SMS permission status"
                    "Premium" -> "Membership information, plans and benefits"
                    "Privacy Center" -> "Device permissions and account controls"
                    "Block" -> "Android blocked-number settings"
                    "About" -> "App version and developer information"
                    else -> "Support information"
                }) { category = item }
            }
        } else {
            when (category) {
                "General" -> {
                    item { CardBox {
                        Text("Notifications", color = Mint, fontWeight = FontWeight.Bold)
                        Text("Allow call-screening updates, focus completion and availability reminders.", color = Muted, fontSize = 12.sp)
                        OutlinedButton(onClick = {
                            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                        }, modifier = Modifier.fillMaxWidth()) { Text("Open notification settings") }
                    } }
                    item { CardBox {
                        Text("Scheduled reminders", color = Mint, fontWeight = FontWeight.Bold)
                        Text("Exact alarms may be needed for scheduled availability on supported Android versions.", color = Muted, fontSize = 12.sp)
                        OutlinedButton(onClick = {
                            if (Build.VERSION.SDK_INT >= 31) context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName)))
                            else context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)))
                        }, modifier = Modifier.fillMaxWidth()) { Text("Open alarm settings") }
                    } }
                    item {
                        val sounds = remember { AccountScopedPreferences.get(context, "focus_sound") }
                        var ticking by remember { mutableStateOf(sounds.getBoolean("tick", false)) }
                        var finish by remember { mutableStateOf(DailyProductivityManager.focusSoundEnabled(context)) }
                        CardBox {
                            Text("Focus sounds", color = Mint, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Ticking in the final 10 seconds", color = Color.White, modifier = Modifier.weight(1f))
                                Switch(ticking, { ticking = it; sounds.edit().putBoolean("tick", it).apply() })
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Focus completion sound", color = Color.White, modifier = Modifier.weight(1f))
                                Switch(finish, { finish = it; DailyProductivityManager.setFocusSoundEnabled(context, it) })
                            }
                        }
                    }
                }
                "Calls" -> {
                    item { CardBox {
                        Text("Calling permissions", color = Mint, fontWeight = FontWeight.Bold)
                        Text("Android requires the relevant system role before supported call-handling features can operate.", color = Muted, fontSize = 12.sp)
                        if (Build.VERSION.SDK_INT >= 29) {
                            RoleRow("Default phone app", RoleManager.ROLE_DIALER)
                            RoleRow("Call screening", RoleManager.ROLE_CALL_SCREENING)
                        } else Text("Call-screening role requires Android 10 or later.", color = Muted)
                    } }
                    item {
                        val telecom = remember { context.getSystemService(android.telecom.TelecomManager::class.java) }
                        val accounts = remember { runCatching { telecom.callCapablePhoneAccounts }.getOrDefault(emptyList()) }
                        CardBox {
                            Text("SIM management", color = Mint, fontWeight = FontWeight.Bold)
                            if (accounts.isEmpty()) {
                                Text("Android has not reported any call-capable SIM accounts to this app.", color = Muted, fontSize = 12.sp)
                            } else {
                                Text("SIM accounts available on this device:", color = Muted, fontSize = 12.sp)
                                accounts.forEachIndexed { index, account ->
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.SimCard, contentDescription = null, tint = Mint)
                                        Text(telecom.getPhoneAccount(account)?.label?.toString() ?: "SIM ${index + 1}",
                                            color = Color.White, modifier = Modifier.padding(start = 10.dp))
                                    }
                                }
                                Text("Choose a SIM from the dial pad or call screen when placing a call. Availability depends on your device and carrier.", color = Muted, fontSize = 12.sp)
                            }
                        }
                    }
                    item { CardBox {
                        Text("Caller identification", color = Mint, fontWeight = FontWeight.Bold)
                        Text("Names and photos can be matched against contacts stored on your device when Contacts permission is granted. An external caller-ID or spam-identification database is not connected.", color = Muted, fontSize = 12.sp)
                    } }
                    item { CardBox {
                        Text("Call history", color = Mint, fontWeight = FontWeight.Bold)
                        Text("Recent calls are read from Android call history when permission is granted. Incoming, outgoing, missed and rejected filters are available on the Calls screen.", color = Muted, fontSize = 12.sp)
                        OutlinedButton(onClick = {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)))
                        }, modifier = Modifier.fillMaxWidth()) { Text("Review call and contacts permissions") }
                    } }
                    item { CardBox {
                        Text("Caller Assistant", color = Mint, fontWeight = FontWeight.Bold)
                        Text("Configure availability-based screening, allowed contacts and supported follow-up actions.", color = Muted, fontSize = 12.sp)
                        Button(onClick = onOpenAssistant, modifier = Modifier.fillMaxWidth()) { Text("Open Caller Assistant") }
                    } }
                }
                "Messaging" -> {
                    item {
                        val activeMode = CallAssistantStore.activeMode(context)
                        var reply by remember(activeMode) { mutableStateOf(modeMessage(context, activeMode)) }
                        val receiveGranted = context.checkSelfPermission(android.Manifest.permission.RECEIVE_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        val sendGranted = context.checkSelfPermission(android.Manifest.permission.SEND_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        CardBox {
                            Text("Automatic replies", color = Mint, fontWeight = FontWeight.Bold)
                            Text("Reply template for your current mode: $activeMode", color = Muted, fontSize = 12.sp)
                            OutlinedTextField(value = reply, onValueChange = { reply = it; saveModeMessage(context, activeMode, it) },
                                modifier = Modifier.fillMaxWidth(), minLines = 2, label = { Text("Automatic reply message") })
                            Text("Incoming SMS permission: ${if (receiveGranted) "Granted" else "Not granted"}", color = if (receiveGranted) Mint else Color.White, fontSize = 12.sp)
                            Text("Send SMS permission: ${if (sendGranted) "Granted" else "Not granted"}", color = if (sendGranted) Mint else Color.White, fontSize = 12.sp)
                            Text("Replies are limited by the app's per-number cooldown. Android accepting an SMS request does not confirm delivery; carrier charges may apply.", color = Muted, fontSize = 12.sp)
                            Button(onClick = onOpenAssistant, modifier = Modifier.fillMaxWidth()) { Text("Open Caller Assistant controls") }
                        }
                    }
                    item { CardBox {
                        Text("SMS app status", color = Mint, fontWeight = FontWeight.Bold)
                        Text("The full SMS inbox, conversation and compose experience is not implemented yet. Keep your current messaging app as the default SMS app.", color = Muted, fontSize = 12.sp)
                        Text("Smart Presence currently provides configured automatic replies only; it is not a replacement SMS inbox.", color = Muted, fontSize = 12.sp)
                    } }
                }
                "Premium" -> item { CardBox {
                    Text("Smart Presence Premium", color = Mint, fontWeight = FontWeight.Bold)
                    Text("$1.50 monthly or $18 yearly. The 3-day trial begins only after secure Play Billing is connected and eligibility is confirmed.", color = Muted, fontSize = 12.sp)
                    Button(onClick = onOpenPremium, modifier = Modifier.fillMaxWidth()) { Text("View Premium plans") }
                } }
                "Privacy Center" -> item { CardBox {
                    Text("Your privacy and permissions", color = Mint, fontWeight = FontWeight.Bold)
                    Text("Contacts and call history are accessed on this device for the features you choose. Review Android permissions here. Smart Presence does not provide profile-view or profile-search tracking.", color = Muted, fontSize = 12.sp)
                    OutlinedButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)))
                    }, modifier = Modifier.fillMaxWidth()) { Text("Open app permissions") }
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
                } }
                "Block" -> item { CardBox {
                    Text("Blocked numbers", color = Mint, fontWeight = FontWeight.Bold)
                    Text("Manage numbers blocked by Android's supported phone app. Availability depends on your device and default phone app.", color = Muted, fontSize = 12.sp)
                    if (Build.VERSION.SDK_INT >= 24) OutlinedButton(onClick = {
                        runCatching { context.startActivity(context.getSystemService(android.telecom.TelecomManager::class.java).createManageBlockedNumbersIntent()) }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Open blocked numbers") }
                    else Text("Blocked-number management is not available on this Android version.", color = Muted)
                } }
                "About" -> item { CardBox {
                    Text("Smart Presence caller", color = Mint, fontWeight = FontWeight.Bold)
                    Text("A call and message availability assistant.", color = Color.White)
                    Text("Developed by Nexus Technologies.", color = Muted, fontSize = 12.sp)
                    Text("Version 1.1.1", color = Muted, fontSize = 12.sp)
                } }
                "Help" -> item { CardBox {
                    Text("Help and support", color = Mint, fontWeight = FontWeight.Bold)
                    Text("In-app chat support and a help centre are not connected yet. Use the app's Settings and Android permission screens to review supported setup.", color = Muted, fontSize = 12.sp)
                } }
            }
        }
    }
}
@Composable
private fun ProfileScreen(mod: Modifier, onOpenSettings: () -> Unit, onOpenPremium: () -> Unit, onSignOut: () -> Unit) {
    val context = LocalContext.current
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var profession by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Could not read selected image.")
                AuthRepository.uploadMyAvatar(bytes)
            }.onSuccess { profile = it; message = "Profile photo updated." }
             .onFailure { message = it.message ?: "Upload failed. Check avatar storage configuration." }
            busy = false
        }
    }
    LaunchedEffect(Unit) {
        runCatching { AuthRepository.loadMyProfile() }.onSuccess {
            profile = it; name = it.displayName.orEmpty(); phone = it.phoneNumber.orEmpty(); profession = it.profession.orEmpty(); bio = it.bio.orEmpty()
        }.onFailure { message = it.message ?: "Profile unavailable" }
    }
    LazyColumn(mod.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("Profile", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold); Text("Your account and personal details", color = Muted) }; IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, contentDescription = "Open settings", tint = Mint) } } }
        item { CardBox {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (!profile?.avatarUrl.isNullOrBlank()) AsyncImage(model = profile?.avatarUrl, contentDescription = "Your profile photo", modifier = Modifier.size(86.dp).clip(RoundedCornerShape(43.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                else Surface(modifier = Modifier.size(86.dp), shape = RoundedCornerShape(43.dp), color = Navy, border = BorderStroke(1.dp, Mint)) { Box(contentAlignment = Alignment.Center) { Text(name.trim().split(" ").lastOrNull()?.take(1)?.uppercase() ?: "U", color = Mint, fontSize = 30.sp, fontWeight = FontWeight.Bold) } }
                Column(Modifier.weight(1f)) { Text(name.ifBlank { "Your profile" }, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold); Text("Profile photo and account details", color = Muted, fontSize = 12.sp); OutlinedButton(enabled = !busy, onClick = { avatarPicker.launch("image/*") }) { Icon(Icons.Default.PhotoCamera, null); Spacer(Modifier.width(6.dp)); Text(if (busy) "Please wait…" else "Change photo") } }
            }
        } }
        item { CardBox {
            Text("Personal information", color = Mint, fontWeight = FontWeight.Bold)
            OutlinedTextField(name, { name = it }, label = { Text("Full name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(phone, { phone = it }, label = { Text("Phone number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(profession, { profession = it }, label = { Text("Profession") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(bio, { bio = it }, label = { Text("About me") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            Button(enabled = !busy, onClick = { scope.launch { busy = true; runCatching { AuthRepository.updateMyProfile(name, phone, profession, bio); AuthRepository.loadMyProfile() }.onSuccess { profile = it; message = "Profile saved." }.onFailure { message = it.message ?: "Could not save profile." }; busy = false } }, modifier = Modifier.fillMaxWidth()) { Text("Save profile") }
            if (message.isNotBlank()) Text(message, color = Mint, fontSize = 12.sp)
        } }
        item { CardBox { Column(Modifier.fillMaxWidth().clickable(onClick = onOpenPremium), verticalArrangement = Arrangement.spacedBy(6.dp)) { Text("Premium membership", color = Mint, fontWeight = FontWeight.Bold); Text("$1.50/month or $18/year · 3-day trial for eligible new accounts", color = Color.White); Text("View plans", color = Mint, fontWeight = FontWeight.SemiBold) } } }
        item { OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text("Sign out") } }
    }
}
@Composable
private fun CallAssistantSettingsSection() {
    val context = LocalContext.current
    val roleManager = if (Build.VERSION.SDK_INT >= 29) {
        context.getSystemService(RoleManager::class.java)
    } else null

    var roleHeld by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT >= 29 &&
                roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        )
    }
    var enabled by remember { mutableStateOf(CallAssistantStore.isScreeningEnabled(context)) }
    var action by remember { mutableStateOf(CallAssistantStore.screeningAction(context)) }
    var followUpMessage by remember { mutableStateOf(CallAssistantStore.followUpMessage(context)) }
    var automaticSmsPreference by remember { mutableStateOf(CallAssistantStore.wantsAutomaticSms(context)) }
    var smsPermissionGranted by remember {
        mutableStateOf(
            context.checkSelfPermission(android.Manifest.permission.SEND_SMS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }
    var status by remember { mutableStateOf("") }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        smsPermissionGranted = granted
        if (granted) {
            automaticSmsPreference = true
            CallAssistantStore.setWantsAutomaticSms(context, true)
            status = "SMS permission granted. Automatic replies are enabled."
        } else {
            automaticSmsPreference = false
            CallAssistantStore.setWantsAutomaticSms(context, false)
            status = "SMS permission was not granted. Automatic replies remain off."
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        roleHeld = Build.VERSION.SDK_INT >= 29 &&
            roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        if (roleHeld) {
            enabled = true
            CallAssistantStore.setScreeningEnabled(context, true)
            status = "Call-screening access granted. Screening is enabled."
        } else {
            enabled = false
            CallAssistantStore.setScreeningEnabled(context, false)
            status = "Call-screening access was not granted. Nothing will be screened."
        }
    }

    fun requestScreeningRole() {
        if (Build.VERSION.SDK_INT < 29 || roleManager == null ||
            !roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)
        ) {
            status = "Call screening requires Android 10 or later and device support."
            return
        }
        roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
    }

    CardBox {
        Text("Call Assistant", color = Mint, fontWeight = FontWeight.Bold)
        Text(
            "When your presence is not Available, Android can let Smart Presence Assistant silence or reject incoming calls after you grant the call-screening role.",
            color = Muted
        )

        Text(
            if (roleHeld) "Android call-screening role: granted"
            else "Android call-screening role: not granted",
            color = if (roleHeld) Mint else Color.White,
            fontWeight = FontWeight.SemiBold
        )
        Button(onClick = { requestScreeningRole() }, modifier = Modifier.fillMaxWidth()) {
            Text(if (roleHeld) "Review call-screening app setting" else "Set as call-screening app")
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Enable call screening", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text("Only applies while your saved presence is not Available.", color = Muted, fontSize = 12.sp)
            }
            Switch(
                checked = enabled && roleHeld,
                onCheckedChange = { checked ->
                    if (!checked) {
                        enabled = false
                        CallAssistantStore.setScreeningEnabled(context, false)
                        status = "Call screening is switched off."
                    } else if (roleHeld) {
                        enabled = true
                        CallAssistantStore.setScreeningEnabled(context, true)
                        status = "Call screening is enabled."
                    } else {
                        requestScreeningRole()
                    }
                },
                enabled = Build.VERSION.SDK_INT >= 29
            )
        }

        Text("When a call arrives", color = Color.White, fontWeight = FontWeight.SemiBold)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = action == "SILENCE",
                    onClick = {
                        action = "SILENCE"
                        CallAssistantStore.setScreeningAction(context, action)
                    },
                    label = { Text("Silence ringtone") }
                )
                FilterChip(
                    selected = action == "REJECT",
                    onClick = {
                        action = "REJECT"
                        CallAssistantStore.setScreeningAction(context, action)
                    },
                    label = { Text("Reject call") }
                )
            }
            FilterChip(
                selected = action == "ANSWER",
                onClick = {
                    action = "ANSWER"
                    CallAssistantStore.setScreeningAction(context, action)
                },
                label = { Text("Allow call to ring") }
            )
        }
        if (action == "ANSWER") {
            Text(
                "Allow call means let it ring normally. Android's call-screening service cannot automatically answer calls.",
                color = Muted,
                fontSize = 12.sp
            )
        }

        Text("Follow-up message template", color = Color.White, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = followUpMessage,
            onValueChange = { followUpMessage = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            label = { Text("Message to use after a rejected call") }
        )
        Button(
            onClick = {
                CallAssistantStore.setFollowUpMessage(context, followUpMessage.trim())
                status = "Follow-up message template saved on this device."
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save message template")
        }

        Text(
            if (smsPermissionGranted) "SMS permission: granted"
            else "SMS permission: not granted",
            color = if (smsPermissionGranted) Mint else Color.White,
            fontWeight = FontWeight.SemiBold
        )
        if (!smsPermissionGranted) {
            OutlinedButton(
                onClick = { smsPermissionLauncher.launch(android.Manifest.permission.SEND_SMS) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Allow SMS permission")
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Automatic follow-up SMS", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(
                    "Sends your saved message only when this app rejects an incoming call. It does not send after a silenced or allowed call.",
                    color = Muted,
                    fontSize = 12.sp
                )
            }
            Switch(
                checked = automaticSmsPreference && smsPermissionGranted,
                onCheckedChange = { checked ->
                    if (checked && !smsPermissionGranted) {
                        smsPermissionLauncher.launch(android.Manifest.permission.SEND_SMS)
                    } else {
                        automaticSmsPreference = checked
                        CallAssistantStore.setWantsAutomaticSms(context, checked)
                    }
                }
            )
        }

        Text(
            "Automatic SMS is rate-limited to one reply per caller per hour. Android accepting the send request does not confirm network delivery or that the recipient read it. SMS charges may apply.",
            color = Muted,
            fontSize = 12.sp
        )
        Text(
            "Call-screening events cannot confirm whether a call was answered or missed. Allow call is pass-through only; it does not auto-answer.",
            color = Muted,
            fontSize = 12.sp
        )
        if (status.isNotBlank()) Text(status, color = Mint, fontSize = 12.sp)
        CallExtras()
    }
}
@Composable
private fun CardBox(content: @Composable ColumnScope.()->Unit) {
    Surface(color=Panel, shape=RoundedCornerShape(18.dp), modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp), content=content)
    }
}

@Composable
private fun ProductivityPage(mod: Modifier, mode: String, onMode: (String) -> Unit, task: SmartTask?, onStarted: () -> Unit, onPremium: () -> Unit) {
    val context = LocalContext.current
    val tasks = SmartTaskStore.load(context)
    val now = System.currentTimeMillis()
    val sessions = PresenceLocalStore.history(context).filter { it.title == "Focus session completed" }
    val day = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    val week = (6 downTo 0).map { back ->
        val d = day.format(java.util.Date(now - back * 86_400_000L))
        d.takeLast(5) to sessions.filter { it.time.startsWith(d) }.sumOf { it.detail.substringBefore("-").toIntOrNull() ?: 0 }
    }
    LazyColumn(mod.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("Daily Productivity", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
        item { CardBox {
            val done = tasks.count { it.completed }
            val late = tasks.count { !it.completed && (it.dueLabel.toLongOrNull() ?: Long.MAX_VALUE) < now }
            Text("$done completed · ${tasks.size - done} pending · $late overdue", color = Color.White)
            Text("Focus minutes, last 7 days", color = Mint)
            if (week.all { it.second == 0 }) Text("Finish a focus session to see your trend.", color = Muted)
            else week.forEach { (label, minutes) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$label  ", color = Muted, fontSize = 12.sp)
                    Surface(Modifier.width((minutes * 150 / week.maxOf { it.second }).dp).height(10.dp), color = Mint) {}
                    Text("  $minutes", color = Color.White, fontSize = 12.sp)
                }
            }
        } }
        item { DailyProductivitySection(mode, onMode, task, onStarted, isPremium = false, onOpenPremium = onPremium) }
    }
}

@Composable
private fun CallsPage(mod: Modifier, mode: String, onMode: (String) -> Unit) {
    val context = LocalContext.current
    var number by remember { mutableStateOf("") }
    var allowed by remember { mutableStateOf(callExceptions(context)) }
    fun save(next: Set<String>) {
        AccountScopedPreferences.get(context, "call_exceptions").edit().putStringSet("numbers", next).apply()
        allowed = next
    }
    LazyColumn(mod.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 18.dp, bottom = 28.dp)) {
        item {
            Text("Caller Assistant", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("Manage how Smart Presence handles interruptions.", color = Muted, fontSize = 13.sp)
        }
        item {
            CardBox {
                Text("CURRENT MODE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(mode, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                listOf("Available", "Class", "Study", "Meeting", "Rest", "Driving", "Custom").chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { m -> FilterChip(selected = mode == m, onClick = { onMode(m) }, label = { Text(m) }) }
                    }
                }
            }
        }
        item { ActivationCard(mode) }
        item {
            CardBox {
                Text("Automatic replies", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Reply message for $mode", color = Muted, fontSize = 12.sp)
                var reply by remember(mode) { mutableStateOf(modeMessage(context, mode)) }
                OutlinedTextField(value = reply, onValueChange = { reply = it; saveModeMessage(context, mode, it) },
                    modifier = Modifier.fillMaxWidth(), placeholder = { Text("Use your general reply") }, minLines = 2)
            }
        }
        item { CallAssistantSettingsSection() }
        item {
            CardBox {
                Text("Allowed contacts", color = Color.White, fontWeight = FontWeight.Bold)
                Text("These numbers can bypass your selected availability rules.", color = Muted, fontSize = 12.sp)
                OutlinedTextField(value = number, onValueChange = { number = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Phone number") }, singleLine = true)
                Button(onClick = {
                    val key = number.filter { it.isDigit() }.takeLast(9)
                    if (key.length == 9) { save(allowed + key); number = "" }
                }, modifier = Modifier.fillMaxWidth()) { Text("Add allowed number") }
                allowed.forEach { n ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("••• $n", color = Color.White, modifier = Modifier.weight(1f))
                        TextButton({ save(allowed - n) }) { Text("Remove") }
                    }
                }
            }
        }
    }
}
