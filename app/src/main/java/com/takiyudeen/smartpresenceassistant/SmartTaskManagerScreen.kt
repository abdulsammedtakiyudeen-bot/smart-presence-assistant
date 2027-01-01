package com.takiyudeen.smartpresenceassistant

import android.content.Context
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import java.text.DateFormat
import java.util.Date
import java.util.Calendar
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID

private val TaskNavy = Color(0xFF101A2C)
private val TaskPanel = Color(0xFF1B2940)
private val TaskMint = Color(0xFF55D6B0)
private val TaskMuted = Color(0xFF9BAAC0)

private fun parseTaskReminderOffsets(value: String): Set<Int> = value.split(";").mapNotNull { part ->
    if (part.trim().equals("At task time", ignoreCase = true)) 0
    else Regex("([0-9]+) minutes before").find(part)?.groupValues?.get(1)?.toIntOrNull()
}.toSet()

private fun formatTaskReminderOffsets(offsets: Set<Int>): String =
    offsets.sortedDescending().joinToString("; ") { if (it == 0) "At task time" else "$it minutes before" }

enum class TaskAudience(val label: String) {
    STUDENT("Student"), WORKER("Worker"), PERSONAL("Personal"), OTHER("Other")
}

data class TaskSubtask(val id: String, val title: String, val completed: Boolean = false)

data class SmartTask(
    val id: String,
    val title: String,
    val details: String,
    val category: String,
    val dueLabel: String,
    val reminder: String,
    val priority: String,
    val estimateMinutes: Int,
    val repeat: String,
    val completed: Boolean,
    val subtasks: List<TaskSubtask> = emptyList()
)

object SmartTaskStore {
    private const val PREFS = "smart_task_manager"
    private const val TASKS = "tasks_json"
    private const val AUDIENCE = "audience"

    private fun prefs(context: Context) = context.getSharedPreferences(
        "$PREFS-${AuthRepository.currentUserId() ?: "signed_out"}",
        Context.MODE_PRIVATE
    )

    fun audience(context: Context): TaskAudience =
        runCatching { TaskAudience.valueOf(prefs(context).getString(AUDIENCE, "") ?: "") }.getOrNull()
            ?: TaskAudience.OTHER

    fun hasAudience(context: Context): Boolean = prefs(context).contains(AUDIENCE)

    fun saveAudience(context: Context, audience: TaskAudience) {
        prefs(context).edit().putString(AUDIENCE, audience.name).apply()
    }

    fun load(context: Context): List<SmartTask> = runCatching {
        val raw = prefs(context).getString(TASKS, "[]") ?: "[]"
        val json = JSONArray(raw)
        (0 until json.length()).map { i ->
            val o = json.getJSONObject(i)
            SmartTask(o.getString("id"), o.getString("title"), o.optString("details"), o.optString("category"),
                o.optString("dueLabel"), o.optString("reminder"), o.optString("priority", "Normal"),
                o.optInt("estimateMinutes", 30), o.optString("repeat", "Never"), o.optBoolean("completed"),
                (0 until (o.optJSONArray("subtasks")?.length() ?: 0)).mapNotNull { index ->
                    val item = o.optJSONArray("subtasks")?.opt(index)
                    when (item) {
                        is JSONObject -> item.optString("title").takeIf { it.isNotBlank() }?.let {
                            TaskSubtask(item.optString("id", UUID.randomUUID().toString()), it, item.optBoolean("completed"))
                        }
                        is String -> item.takeIf { it.isNotBlank() }?.let { TaskSubtask(UUID.randomUUID().toString(), it) }
                        else -> null
                    }
                })
        }
    }.getOrDefault(emptyList())

    fun save(context: Context, tasks: List<SmartTask>) {
        val json = JSONArray()
        tasks.forEach { t ->
            json.put(JSONObject().put("id", t.id).put("title", t.title).put("details", t.details)
                .put("category", t.category).put("dueLabel", t.dueLabel).put("reminder", t.reminder)
                .put("priority", t.priority).put("estimateMinutes", t.estimateMinutes)
                .put("repeat", t.repeat).put("completed", t.completed)
                .put("subtasks", JSONArray().apply { t.subtasks.forEach { step -> put(JSONObject().put("id", step.id).put("title", step.title).put("completed", step.completed)) } }))
        }
        prefs(context).edit().putString(TASKS, json.toString()).apply()
    }

    fun newTask(title: String, details: String, category: String, due: String, reminder: String,
                priority: String, estimate: Int, repeat: String, subtasks: List<TaskSubtask> = emptyList()) =
        SmartTask(UUID.randomUUID().toString(), title, details, category, due, reminder, priority, estimate, repeat, false, subtasks)
}

@Composable
fun SmartTaskManagerScreen(
    modifier: Modifier = Modifier,
    isPremium: Boolean = false,
    onOpenPremium: () -> Unit,
    onStartFocus: (SmartTask) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var audience by remember { mutableStateOf(SmartTaskStore.audience(context)) }
    var audienceChosen by remember { mutableStateOf(SmartTaskStore.hasAudience(context)) }
    var tasks by remember { mutableStateOf(SmartTaskStore.load(context)) }
    var showAdd by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("Today") }
    var recoveryTask by remember { mutableStateOf<SmartTask?>(null) }
    var editingTask by remember { mutableStateOf<SmartTask?>(null) }
    var deletingTask by remember { mutableStateOf<SmartTask?>(null) }
    var info by remember { mutableStateOf("") }
    var clockNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val activeTasks = tasks.count { !it.completed }
    val freeLimitReached = !isPremium && activeTasks >= 3

    LaunchedEffect(Unit) {
        // Re-arm saved reminders whenever the task screen is opened.
        TaskReminderManager.sync(context, tasks)
        while (true) {
            clockNow = System.currentTimeMillis()
            kotlinx.coroutines.delay(60_000L)
        }
    }

    fun update(next: List<SmartTask>) {
        tasks = next
        SmartTaskStore.save(context, next)
        TaskReminderManager.sync(context, next)
    }

    fun completeTask(task: SmartTask, completed: Boolean) {
        if (!completed || task.repeat == "Never") {
            update(tasks.map { if (it.id == task.id) it.copy(completed = completed) else it })
            return
        }
        val due = task.dueLabel.toLongOrNull()
        val interval = when (task.repeat) { "Daily" -> Calendar.DAY_OF_YEAR; "Weekly" -> Calendar.WEEK_OF_YEAR; "Monthly" -> Calendar.MONTH; else -> null }
        if (due == null || interval == null) {
            update(tasks.map { if (it.id == task.id) it.copy(completed = true) else it })
            return
        }
        val nextDate = Calendar.getInstance().apply { timeInMillis = due }
        do { nextDate.add(interval, 1) } while (nextDate.timeInMillis <= System.currentTimeMillis())
        val nextOccurrence = task.copy(id = UUID.randomUUID().toString(), dueLabel = nextDate.timeInMillis.toString(), completed = false)
        update(tasks.map { if (it.id == task.id) it.copy(completed = true) else it } + nextOccurrence)
    }

    var query by remember { mutableStateOf("") }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        item {
            Text("Smart Task Manager", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("Plan your time. Remember what matters. Get things done.", color = TaskMuted, fontSize = 13.sp)
        }
        item {
            Surface(color = TaskPanel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("YOUR DAY, MORE UNDER CONTROL", color = TaskMint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("Keep classes, work, appointments and personal tasks together. Get reminders, recover missed tasks and connect important work with Focus sessions.", color = Color.White, fontSize = 13.sp)
                    Text("A presence-aware planner that connects your tasks with availability and focus.", color = TaskMuted, fontSize = 12.sp)
                }
            }
        }
        if (!audienceChosen) {
            item {
                Text("How will you use Smart Task Manager?", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("Choose a starting profile. You can still create any kind of task.", color = TaskMuted, fontSize = 12.sp)
                TaskAudience.values().forEach { option ->
                    Surface(
                        color = TaskPanel, shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.fillMaxWidth().clickable {
                            audience = option; audienceChosen = true; SmartTaskStore.saveAudience(context, option)
                        }
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(when(option) {
                                TaskAudience.STUDENT -> Icons.Default.School
                                TaskAudience.WORKER -> Icons.Default.Work
                                TaskAudience.PERSONAL -> Icons.Default.Person
                                else -> Icons.Default.Groups
                            }, null, tint = TaskMint)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(option.label, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text(when(option) {
                                    TaskAudience.STUDENT -> "Classes, assignments, exams and revision"
                                    TaskAudience.WORKER -> "Shifts, meetings, projects and follow-ups"
                                    TaskAudience.PERSONAL -> "Appointments, errands and everyday plans"
                                    else -> "Build your own activity categories"
                                }, color = TaskMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${audience.label} planner", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("$activeTasks active tasks · ${tasks.count { it.completed }} completed", color = TaskMuted, fontSize = 12.sp)
                    }
                    TextButton(onClick = { audienceChosen = false }) { Text("Change profile", color = TaskMint) }
                }
            }
            item {
                val nowForWorkload = clockNow
                val todayStart = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                val tomorrowStart = todayStart + 24L * 60L * 60L * 1000L
                val dueToday = tasks.filter { !it.completed && (it.dueLabel.toLongOrNull()?.let { due -> due >= todayStart && due < tomorrowStart } == true) }
                val minutesPlanned = dueToday.sumOf { it.estimateMinutes.coerceAtLeast(0) }
                val overdueCount = tasks.count { !it.completed && (it.dueLabel.toLongOrNull()?.let { due -> due < nowForWorkload } == true) }
                val estimatedWindows = dueToday.mapNotNull { task ->
                    task.dueLabel.toLongOrNull()?.let { due -> (due - task.estimateMinutes.coerceAtLeast(1) * 60_000L) to due }
                }.sortedBy { it.first }
                val possibleOverlaps = estimatedWindows.zipWithNext().count { pair -> pair.second.first < pair.first.second }
                Surface(color = TaskPanel, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Today’s workload", color = TaskMint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("${dueToday.size} scheduled tasks · ${minutesPlanned / 60}h ${minutesPlanned % 60}m estimated", color = Color.White, fontSize = 13.sp)
                        Text(if (overdueCount == 0) "No overdue tasks." else "$overdueCount task(s) need attention from an earlier deadline.", color = TaskMuted, fontSize = 12.sp)
                        if (possibleOverlaps > 0) Text("$possibleOverlaps possible workload overlap(s). Review estimated work windows and adjust deadlines if needed.", color = Color(0xFFFFB36B), fontSize = 11.sp)
                        else Text("No estimated workload overlaps detected for today's tasks.", color = TaskMuted, fontSize = 11.sp)
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Today", "Week", "Upcoming").forEach { label ->
                            FilterChip(selected = filter == label, onClick = { filter = label }, label = { Text(label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Overdue", "Completed").forEach { label ->
                            FilterChip(selected = filter == label, onClick = { filter = label }, label = { Text(label) })
                        }
                    }
                }
            }
            item {
                Button(
                    onClick = { if (freeLimitReached) info = "The Free plan allows 3 active tasks. Complete a task or view Premium for expanded capacity." else showAdd = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = TaskMint, contentColor = TaskNavy)
                ) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Add a new task", fontWeight = FontWeight.Bold) }
            }
            if (freeLimitReached) {
                item {
                    Surface(color = TaskPanel, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, TaskMint.copy(alpha = .4f))) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Free plan limit reached", color = TaskMint, fontWeight = FontWeight.Bold)
                            Text("You can keep up to 3 active tasks on Free. Premium gives you expanded task capacity and advanced planning tools.", color = Color.White, fontSize = 12.sp)
                            TextButton(onClick = onOpenPremium) { Text("Explore Premium", color = TaskMint) }
                        }
                    }
                }
            }
            val startOfToday = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val startOfTomorrow = startOfToday + 24L * 60L * 60L * 1000L
            val now = clockNow
            fun dueTime(task: SmartTask): Long? = task.dueLabel.toLongOrNull()
            fun belongsInFilter(task: SmartTask): Boolean {
                if (filter == "Completed") return task.completed
                if (task.completed) return false
                val due = dueTime(task)
                return when (filter) {
                    "Today" -> due != null && due >= now && due < startOfTomorrow
                    "Week" -> due != null && due >= now && due < startOfToday + 7L * 24L * 60L * 60L * 1000L
                    "Overdue" -> due != null && due < now
                    "Upcoming" -> due == null || due >= startOfTomorrow
                    else -> true
                }
            }
            item { androidx.compose.material3.OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                label = { Text("Search tasks") },
                textStyle = androidx.compose.ui.text.TextStyle(color = androidx.compose.ui.graphics.Color.White)) }
            val visible = tasks.filter(::belongsInFilter).filter { it.title.contains(query, true) || it.details.contains(query, true) }.sortedBy { dueTime(it) ?: Long.MAX_VALUE }
            if (visible.isEmpty()) item {
                Text(when (filter) { "Today" -> "No tasks scheduled for today."; "Week" -> "No tasks scheduled for the next seven days."; "Upcoming" -> "No upcoming tasks yet."; "Overdue" -> "You are all caught up. No overdue tasks."; else -> "No completed tasks yet." }, color = TaskMuted)
            }
            items(visible, key = { it.id }) { task ->
                Surface(color = TaskPanel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        if (filter == "Week") {
                            val taskIndex = visible.indexOfFirst { it.id == task.id }
                            fun dayStartFor(item: SmartTask): Long = Calendar.getInstance().apply {
                                timeInMillis = dueTime(item) ?: now
                                set(Calendar.HOUR_OF_DAY, 0)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }.timeInMillis
                            val currentDay = dayStartFor(task)
                            val previousDay = visible.getOrNull(taskIndex - 1)?.let(::dayStartFor)
                            if (taskIndex == 0 || previousDay != currentDay) {
                                Text(
                                    DateFormat.getDateInstance(DateFormat.FULL).format(Date(currentDay)),
                                    color = TaskMint,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(task.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("${task.category} · ${task.priority} priority", color = TaskMint, fontSize = 11.sp)
                            }
                            Checkbox(checked = task.completed, enabled = !(task.completed && task.repeat != "Never"), onCheckedChange = { done ->
                                completeTask(task, done)
                            })
                        }
                        if (task.details.isNotBlank()) Text(task.details, color = TaskMuted, fontSize = 12.sp)
                        if (task.subtasks.isNotEmpty()) {
                            if (isPremium) {
                                Text("Task breakdown · ${task.subtasks.size} steps", color = TaskMint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                task.subtasks.forEach { step ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = step.completed,
                                            onCheckedChange = { checked ->
                                                update(tasks.map { current ->
                                                    if (current.id == task.id) current.copy(
                                                        subtasks = current.subtasks.map { existing ->
                                                            if (existing.id == step.id) existing.copy(completed = checked) else existing
                                                        }
                                                    ) else current
                                                })
                                            }
                                        )
                                        Text(step.title, color = if (step.completed) TaskMuted else Color.White, fontSize = 12.sp,
                                            textDecoration = if (step.completed) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
                                    }
                                }
                                Text("${task.subtasks.count { it.completed }} of ${task.subtasks.size} steps completed", color = TaskMuted, fontSize = 11.sp)
                            } else {
                                Surface(color = TaskNavy, shape = RoundedCornerShape(9.dp), modifier = Modifier.fillMaxWidth().clickable { onOpenPremium() }) {
                                    Text("Task breakdown · Premium feature · View plans", color = TaskMint, modifier = Modifier.padding(10.dp), fontSize = 11.sp)
                                }
                            }
                        }
                        val due = dueTime(task)
                        val dueDescription = when {
                            task.completed -> "Completed"
                            due == null -> "No deadline set"
                            due < now -> "Overdue by " + android.text.format.DateUtils.getRelativeTimeSpanString(due, now, android.text.format.DateUtils.MINUTE_IN_MILLIS)
                            else -> "Due " + android.text.format.DateUtils.getRelativeTimeSpanString(due, now, android.text.format.DateUtils.MINUTE_IN_MILLIS)
                        }
                        Text("When: ${due?.let { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)) } ?: "Not set"} · Reminder: ${task.reminder.ifBlank { "None" }}", color = TaskMuted, fontSize = 12.sp)
                        Text(dueDescription, color = if (due != null && due < now && !task.completed) Color(0xFFFFB36B) else TaskMint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        if (!task.completed && due != null && due >= now) {
                            val remaining = due - now
                            val countdown = when {
                                remaining < 60_000L -> "Less than a minute remaining"
                                remaining < 3_600_000L -> "${remaining / 60_000L} minutes remaining"
                                remaining < 86_400_000L -> "${remaining / 3_600_000L} hours ${remaining % 3_600_000L / 60_000L} minutes remaining"
                                else -> "${remaining / 86_400_000L} days remaining"
                            }
                            Text("Deadline countdown · $countdown", color = TaskMint, fontSize = 11.sp)
                        }
                        Text("Estimated time: ${task.estimateMinutes} min · Repeat: ${task.repeat}", color = TaskMuted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!task.completed) OutlinedButton(onClick = { onStartFocus(task) }) { Icon(Icons.Default.Timer, null); Spacer(Modifier.width(4.dp)); Text("Focus on this") }
                            if (!task.completed && due != null && due < now) OutlinedButton(onClick = { recoveryTask = task }) { Icon(Icons.Default.Replay, null); Spacer(Modifier.width(4.dp)); Text("Reschedule") }
                            TextButton(onClick = { editingTask = task }) { Text("Edit", color = TaskMint) }
                            TextButton(onClick = { deletingTask = task }) { Text("Delete", color = TaskMuted) }
                        }
                    }
                }
            }
            item {
                Text("What makes it smart", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("More than a checklist: a presence-aware planner that helps people remember, prepare and follow through.", color = TaskMuted, fontSize = 12.sp)
            }
            item { TaskBenefit(Icons.Default.NotificationsActive, "Task reminders", "Set a reminder before or at a task deadline. Student and work categories can also suggest a relevant availability mode.") }
            item { TaskBenefit(Icons.Default.Replay, "Missed-task recovery", "When a task is missed, get help moving it to a realistic new time instead of forgetting it.") }
            item { TaskBenefit(Icons.Default.Timer, "Task-to-Focus connection", "Start a focus session for a task and keep the planned work connected to your productivity routine.") }
            item { TaskBenefit(Icons.Default.HourglassTop, "Deadline countdowns", "See the time remaining before important assignments, exams, meetings and events.") }
            item { TaskBenefit(Icons.Default.AccountTree, "Break big tasks into steps", "Turn a large assignment or project into smaller actions that are easier to begin and complete.") }
            item { TaskBenefit(Icons.Default.EventAvailable, "Daily planning and conflict awareness", "See daily tasks and upcoming events together, with warnings when planned times overlap.") }
            item { TaskBenefit(Icons.Default.Repeat, "Recurring routines", "Plan repeating classes, shifts, meetings, revision sessions and personal reminders.") }
            item {
                Surface(color = TaskPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Free plan", color = TaskMint, fontWeight = FontWeight.Bold)
                        Text("Up to 3 active tasks, basic reminders, task completion, a basic timetable and simple planning.", color = Color.White, fontSize = 12.sp)
                        HorizontalDivider(color = TaskMuted.copy(alpha = .25f))
                        Text("Premium plan", color = TaskMint, fontWeight = FontWeight.Bold)
                        Text("Expanded task capacity, advanced reminder sequences, recurring reminder controls, missed-task recovery, task breakdown, advanced task-to-Focus tools, workload insights and extended planning.", color = Color.White, fontSize = 12.sp)
                        Text("Eligible new accounts receive a 3-day Premium trial. After the trial, continued Premium access requires the $1.50 monthly or $18 yearly subscription. Trial eligibility and payment activation will be verified securely when backend checkout is connected.", color = TaskMuted, fontSize = 11.sp)
                    }
                }
            }
            item {
                Text("Tasks are currently saved on this device. Android schedules local reminders, but battery optimisation or notification settings can delay or suppress them. Advanced multi-stage reminders, a full timetable calendar and server-verified Premium access are still part of the remaining implementation.", color = TaskMuted, fontSize = 11.sp)
            }
        }
        if (info.isNotBlank()) item { Text(info, color = TaskMint, fontSize = 12.sp) }
    }

    deletingTask?.let { task ->
        AlertDialog(
            onDismissRequest = { deletingTask = null },
            title = { Text("Delete task?") },
            text = { Text("“${task.title}” will be removed from this device. Its pending reminders will also be cancelled.") },
            confirmButton = {
                TextButton(onClick = {
                    update(tasks.filterNot { it.id == task.id })
                    deletingTask = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingTask = null }) { Text("Keep task") } }
        )
    }

    editingTask?.let { task ->
        var title by remember(task.id) { mutableStateOf(task.title) }
        var details by remember(task.id) { mutableStateOf(task.details) }
        var category by remember(task.id) { mutableStateOf(task.category) }
        var dueAt by remember(task.id) { mutableStateOf(task.dueLabel.toLongOrNull()) }
        var reminderOffsets by remember(task.id) { mutableStateOf(parseTaskReminderOffsets(task.reminder)) }
        var priority by remember(task.id) { mutableStateOf(task.priority) }
        var estimate by remember(task.id) { mutableStateOf(task.estimateMinutes.toString()) }
        var repeat by remember(task.id) { mutableStateOf(task.repeat) }
        AlertDialog(
            onDismissRequest = { editingTask = null },
            title = { Text("Edit task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Task name") }, singleLine = true)
                    OutlinedTextField(details, { details = it }, label = { Text("Notes") })
                    OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true)
                    OutlinedButton(onClick = {
                        val initial = Calendar.getInstance().apply { timeInMillis = dueAt ?: System.currentTimeMillis() }
                        DatePickerDialog(context, { _, year, month, day ->
                            val selected = Calendar.getInstance().apply {
                                timeInMillis = dueAt ?: System.currentTimeMillis()
                                set(Calendar.YEAR, year); set(Calendar.MONTH, month); set(Calendar.DAY_OF_MONTH, day)
                            }
                            TimePickerDialog(context, { _, hour, minute ->
                                selected.set(Calendar.HOUR_OF_DAY, hour); selected.set(Calendar.MINUTE, minute)
                                selected.set(Calendar.SECOND, 0); selected.set(Calendar.MILLISECOND, 0)
                                dueAt = selected.timeInMillis
                            }, selected.get(Calendar.HOUR_OF_DAY), selected.get(Calendar.MINUTE), false).show()
                        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH), initial.get(Calendar.DAY_OF_MONTH)).show()
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(dueAt?.let { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)) } ?: "Choose date and time")
                    }
                    Text(if (isPremium) "Reminder stages · choose more than one" else "Reminder timing", color = TaskMuted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(0, 5, 15, 30, 60).forEach { mins ->
                            FilterChip(
                                selected = reminderOffsets.contains(mins),
                                onClick = {
                                    reminderOffsets = if (isPremium) {
                                        if (reminderOffsets.contains(mins)) reminderOffsets - mins else reminderOffsets + mins
                                    } else setOf(mins)
                                },
                                label = { Text(if (mins == 0) "At time" else "${mins}m") }
                            )
                        }
                    }
                    OutlinedTextField(priority, { priority = it }, label = { Text("Priority") }, singleLine = true)
                    OutlinedTextField(estimate, { estimate = it.filter(Char::isDigit).take(4) }, label = { Text("Estimated minutes") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Never", "Daily", "Weekly", "Monthly").forEach { option ->
                            FilterChip(selected = repeat == option, onClick = { repeat = option }, label = { Text(option) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        update(tasks.map { current ->
                            if (current.id == task.id) current.copy(
                                title = title.trim(), details = details.trim(), category = category.trim(),
                                dueLabel = dueAt?.toString().orEmpty(), reminder = formatTaskReminderOffsets(reminderOffsets),
                                priority = priority.trim(), estimateMinutes = estimate.toIntOrNull() ?: 30,
                                repeat = repeat
                            ) else current
                        })
                        editingTask = null
                    }
                }) { Text("Save changes") }
            },
            dismissButton = { TextButton(onClick = { editingTask = null }) { Text("Cancel") } }
        )
    }

    recoveryTask?.let { task ->
        AlertDialog(
            onDismissRequest = { recoveryTask = null },
            title = { Text("Recover missed task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose a new date and time for “${task.title}”. The existing task will be moved, not duplicated.")
                    OutlinedButton(onClick = {
                        val initial = Calendar.getInstance().apply { timeInMillis = System.currentTimeMillis() + 60L * 60L * 1000L }
                        DatePickerDialog(context, { _, year, month, day ->
                            val selected = Calendar.getInstance().apply { timeInMillis = initial.timeInMillis; set(Calendar.YEAR, year); set(Calendar.MONTH, month); set(Calendar.DAY_OF_MONTH, day) }
                            TimePickerDialog(context, { _, hour, minute ->
                                selected.set(Calendar.HOUR_OF_DAY, hour); selected.set(Calendar.MINUTE, minute); selected.set(Calendar.SECOND, 0); selected.set(Calendar.MILLISECOND, 0)
                                update(tasks.map { if (it.id == task.id) it.copy(dueLabel = selected.timeInMillis.toString()) else it })
                                recoveryTask = null; filter = "Upcoming"
                            }, selected.get(Calendar.HOUR_OF_DAY), selected.get(Calendar.MINUTE), false).show()
                        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH), initial.get(Calendar.DAY_OF_MONTH)).show()
                    }, modifier = Modifier.fillMaxWidth()) { Text("Choose new date and time") }
                }
            },
            confirmButton = { TextButton(onClick = { recoveryTask = null }) { Text("Close") } }
        )
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var details by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(when(audience) {
            TaskAudience.STUDENT -> "Assignment"
            TaskAudience.WORKER -> "Work task"
            TaskAudience.PERSONAL -> "Personal"
            else -> "Other"
        }) }
        var dueAt by remember { mutableStateOf<Long?>(null) }
        var reminderOffsets by remember { mutableStateOf(setOf(15)) }
        var priority by remember { mutableStateOf("Normal") }
        var estimate by remember { mutableStateOf("30") }
        var repeat by remember { mutableStateOf("Never") }
        var subtasksText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Create a task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Task name") }, singleLine = true)
                    OutlinedTextField(details, { details = it }, label = { Text("Notes (optional)") })
                    OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true)
                    OutlinedButton(onClick = {
                        val initial = Calendar.getInstance().apply { timeInMillis = dueAt ?: System.currentTimeMillis() }
                        DatePickerDialog(context, { _, year, month, day ->
                            val selected = Calendar.getInstance().apply {
                                timeInMillis = dueAt ?: System.currentTimeMillis()
                                set(Calendar.YEAR, year); set(Calendar.MONTH, month); set(Calendar.DAY_OF_MONTH, day)
                            }
                            TimePickerDialog(context, { _, hour, minute ->
                                selected.set(Calendar.HOUR_OF_DAY, hour); selected.set(Calendar.MINUTE, minute)
                                selected.set(Calendar.SECOND, 0); selected.set(Calendar.MILLISECOND, 0)
                                dueAt = selected.timeInMillis
                            }, selected.get(Calendar.HOUR_OF_DAY), selected.get(Calendar.MINUTE), false).show()
                        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH), initial.get(Calendar.DAY_OF_MONTH)).show()
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(dueAt?.let { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)) } ?: "Choose date and time")
                    }
                    Text(if (isPremium) "Reminder stages · choose more than one" else "Reminder timing", color = TaskMuted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(0, 5, 15, 30, 60).forEach { mins ->
                            FilterChip(selected = reminderOffsets.contains(mins), onClick = {
                                reminderOffsets = if (isPremium) {
                                    if (reminderOffsets.contains(mins)) reminderOffsets - mins else reminderOffsets + mins
                                } else setOf(mins)
                            }, label = { Text(if (mins == 0) "At time" else "${mins}m") })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(priority, { priority = it }, label = { Text("Priority") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(estimate, { estimate = it.filter(Char::isDigit).take(4) }, label = { Text("Minutes") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    if (isPremium) {
                        OutlinedTextField(subtasksText, { subtasksText = it }, label = { Text("Break into steps (one per line)") }, minLines = 2)
                    } else {
                        Surface(color = TaskPanel, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().clickable { onOpenPremium() }) {
                            Column(Modifier.padding(10.dp)) {
                                Text("Task breakdown · Premium", color = TaskMint, fontWeight = FontWeight.SemiBold)
                                Text("Turn a large task into individually checkable steps with Premium.", color = TaskMuted, fontSize = 11.sp)
                            }
                        }
                    }
                    Text("Repeat task", color = TaskMuted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("Never", "Daily", "Weekly", "Monthly").forEach { option ->
                            FilterChip(selected = repeat == option, onClick = { repeat = option }, label = { Text(option) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        val steps = subtasksText.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                            .map { TaskSubtask(UUID.randomUUID().toString(), it) }
                        update(tasks + SmartTaskStore.newTask(title.trim(), details.trim(), category.trim(), dueAt?.toString().orEmpty(), formatTaskReminderOffsets(reminderOffsets), priority.trim(), estimate.toIntOrNull() ?: 30, repeat.trim(), steps))
                        showAdd = false
                    }
                }) { Text("Save task") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun TaskBenefit(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, description: String) {
    Surface(color = TaskPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Icon(icon, contentDescription = null, tint = TaskMint)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(description, color = TaskMuted, fontSize = 12.sp)
            }
        }
    }
}
