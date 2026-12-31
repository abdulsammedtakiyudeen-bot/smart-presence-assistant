
package com.takiyudeen.smartpresenceassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import kotlinx.coroutines.launch
import io.github.jan.supabase.auth.handleDeeplinks
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import java.text.SimpleDateFormat
import java.util.Locale
import androidx.compose.ui.platform.LocalContext
import java.util.Calendar
import java.util.Date

private val Navy = Color(0xFF101A2C)
private val Panel = Color(0xFF1B2940)
private val Mint = Color(0xFF55D6B0)
private val Muted = Color(0xFF9BAAC0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SupabaseClient.client.handleDeeplinks(intent)

        setContent {
            var passwordRecovery by remember {
                mutableStateOf(
                    intent.data?.getQueryParameter("type") == "recovery" ||
                    intent.data?.fragment?.contains("type=recovery") == true
                )
            }

            var authenticated by remember {
                mutableStateOf(AuthRepository.isLoggedIn())
            }

            val scope = rememberCoroutineScope()
            val context = LocalContext.current

            when {
                passwordRecovery -> {
                    ResetPasswordScreen(
                        onCompleted = {
                            passwordRecovery = false
                            authenticated = true
                        }
                    )
                }

                authenticated -> {
                    DashboardScreen(
                        onSignOut = {
                            scope.launch {
                                AuthRepository.signOut()
                                authenticated = false
                            }
                        }
                    )
                }

                else -> {
                    AuthScreen(
                        onAuthenticated = {
                            authenticated = true
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun DashboardScreen(onSignOut: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var selectedMode by remember {
        mutableStateOf("Available")
    }

    var customMessage by remember {
        mutableStateOf("")
    }
var returnAt by remember {
    mutableStateOf<String?>(null)
}
    var isLoadingAvailability by remember {
        mutableStateOf(true)
    }

    var availabilityError by remember {
        mutableStateOf("")
    }

    LaunchedEffect(Unit) {
        try {
            val saved = AvailabilityRepository.loadMyAvailability()
            selectedMode = saved.mode
            customMessage = saved.customMessage ?: ""
            returnAt = saved.returnAt
        } catch (e: Exception) {
            availabilityError = e.message
                ?: "Unable to load availability."
        } finally {
            isLoadingAvailability = false
        }
    }

    var selectedTab by remember {
        mutableStateOf("Home")
    }

    var showProfile by remember {
        mutableStateOf(false)
    }

    val modes = listOf(
        "Available",
        "Class",
        "Study",
        "Meeting",
        "Rest"
    )

    val descriptions = mapOf(
        "Available" to "You're open to calls and messages.",
        "Class" to "You're in class. Let people know you'll reply later.",
        "Study" to "You're focusing on your studies.",
        "Meeting" to "You're in a meeting and may not respond.",
        "Rest" to "You're taking a break."
    )

    if (showProfile) {
        ProfileScreen(
            onBack = {
                showProfile = false
                selectedTab = "Home"
            }
        )
        return
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Mint,
            background = Navy,
            surface = Panel,
            onPrimary = Navy,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Scaffold(
            containerColor = Navy,
            bottomBar = {
                NavigationBar(containerColor = Panel) {
                    listOf(
                        "Home" to Icons.Default.Home,
                        "Schedule" to Icons.Default.CalendarMonth,
                        "Activity" to Icons.Default.History,
                        "Settings" to Icons.Default.Settings
                    ).forEach { (label, icon) ->
                        NavigationBarItem(
                            selected = selectedTab == label,
                            onClick = {
                                selectedTab = label
                                if (label == "Settings") {
                                    showProfile = true
                                }
                            },
                            icon = {
                                Icon(icon, contentDescription = label)
                            },
                            label = {
                                Text(label)
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Mint,
                                selectedTextColor = Mint,
                                indicatorColor = Navy,
                                unselectedIconColor = Muted,
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }
        ) { padding ->

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(
                    top = 28.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {

                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "SMART PRESENCE",
                                color = Mint,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp
                            )

                            Text(
                                "Your time, respected.",
                                fontSize = 25.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        TextButton(onClick = onSignOut) {
                            Text("Sign out", color = Mint)
                        }
                    }
                }

                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(
                                Panel,
                                RoundedCornerShape(24.dp)
                            )
                            .padding(20.dp)
                    ) {
                        Text(
                            "CURRENT PRESENCE",
                            color = Muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )

                        Spacer(Modifier.height(12.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .background(
                                        Mint,
                                        RoundedCornerShape(50)
                                    )
                            )

                            Spacer(Modifier.width(9.dp))

                            Text(
                                selectedMode,
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        Text(
                            descriptions[selectedMode] ?: "",
                            color = Muted,
                            fontSize = 14.sp
                        )

                        Spacer(Modifier.height(18.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Schedule,
                                null,
                                tint = Mint,
                                modifier = Modifier.size(17.dp)
                            )

                            Spacer(Modifier.width(7.dp))

                            Text(
                                if (selectedMode == "Available")
                                    "Available now"
                                else
                                    "Until you change your status",
                                color = Mint,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                
                item {
                    Column {
                        Text(
                            "Automatic return time",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(10.dp))

                        Text(
                            returnAt ?: "No return time selected",
                            color = Muted,
                            fontSize = 14.sp
                        )

                        Spacer(Modifier.height(12.dp))

                        
                Button(
                    onClick = {
                        val calendar = Calendar.getInstance()

                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                calendar.set(year, month, day)

                                TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        calendar.set(
                                            Calendar.HOUR_OF_DAY,
                                            hour
                                        )
                                        calendar.set(
                                            Calendar.MINUTE,
                                            minute
                                        )

                                        val formatted =
                                            SimpleDateFormat(
                                                "yyyy-MM-dd HH:mm",
                                                Locale.getDefault()
                                            ).format(calendar.time)

                                        returnAt = formatted
                                    },
                                    calendar.get(Calendar.HOUR_OF_DAY),
                                    calendar.get(Calendar.MINUTE),
                                    false
                                ).show()
                            },
                            calendar.get(Calendar.YEAR),
                            calendar.get(Calendar.MONTH),
                            calendar.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Choose return date and time")
                }

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = {
                        scope.launch {
                            try {
                                AvailabilityRepository.saveAvailability(
                                    mode = selectedMode,
                                    customMessage = customMessage,
                                    returnAt = returnAt
                                )
                                availabilityError = ""
                            } catch (e: Exception) {
                                availabilityError = e.message
                                    ?: "Unable to save return time."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = returnAt != null
                ) {
                    Text("Save Return Time")
                }
                    }
                }
                item {
                    Column {
                        Text(
                            "Custom availability message",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(10.dp))

                        OutlinedTextField(
                            value = customMessage,
                            onValueChange = {
                                customMessage = it
                            },
                            label = {
                                Text("Your custom message")
                            },
                            placeholder = {
                                Text(
                                    "Tell people why you may be unavailable..."
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 3
                        )

                        Spacer(Modifier.height(12.dp))

                        Button(
                            onClick = {
                                scope.launch {
                                    try {
                                        AvailabilityRepository.saveAvailability(
    mode = selectedMode,
    customMessage = customMessage,
    returnAt = returnAt
)
                                        availabilityError = ""
                                    } catch (e: Exception) {
                                        availabilityError = e.message
                                            ?: "Unable to save custom message."
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Custom Message")
                        }

                        if (availabilityError.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                availabilityError,
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                item {
                    Text(
                        "Choose your mode",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(12.dp))

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        modes.chunked(2).forEach { rowModes ->

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowModes.forEach { mode ->

                                    val active = selectedMode == mode

                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                selectedMode = mode

                                                scope.launch {
                                                    try {
                                                        AvailabilityRepository.saveAvailability(
    mode = mode,
    customMessage = customMessage,
    returnAt = returnAt
)
                                                        availabilityError = ""
                                                    } catch (e: Exception) {
                                                        availabilityError =
                                                            e.message
                                                                ?: "Unable to save availability."
                                                    }
                                                }
                                            },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (active) Mint else Panel
                                    ) {
                                        Column(
                                            Modifier.padding(15.dp),
                                            verticalArrangement =
                                                Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                when (mode) {
                                                    "Available" ->
                                                        Icons.Default.CheckCircle

                                                    "Class" ->
                                                        Icons.Default.School

                                                    "Study" ->
                                                        Icons.Default.MenuBook

                                                    "Meeting" ->
                                                        Icons.Default.Groups

                                                    else ->
                                                        Icons.Default.Bedtime
                                                },
                                                contentDescription = null,
                                                tint = if (active) Navy else Mint
                                            )

                                            Text(
                                                mode,
                                                color = if (active) Navy
                                                else Color.White,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                if (rowModes.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Automatic replies",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                "A preview of the message people will see.",
                                color = Muted,
                                fontSize = 12.sp
                            )
                        }

                        Text(
                            "PREVIEW",
                            color = Mint,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Surface(
                        color = Panel,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Default.ChatBubbleOutline,
                                null,
                                tint = Mint
                            )

                            Spacer(Modifier.width(12.dp))

                            Text(
                                if (customMessage.isNotBlank()) {
                                    customMessage
                                } else if (selectedMode == "Available") {
                                    "I'm available now. Feel free to reach out."
                                } else {
                                    "I'm currently ${selectedMode.lowercase()}. I'll get back to you when I'm available."
                                },
                                color = Color.White,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                item {
                    Text(
                        "A simple promise",
                        color = Muted,
                        fontSize = 12.sp
                    )

                    Text(
                        "Let people know you're unavailable, without explaining yourself every time.",
                        color = Color.White,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}
