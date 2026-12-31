
package com.takiyudeen.smartpresenceassistant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    onBack: () -> Unit
) {
    var displayName by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var profession by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }

    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()

    val navy = Color(0xFF101A2C)
    val panel = Color(0xFF1B2940)
    val mint = Color(0xFF55D6B0)
    val muted = Color(0xFF9BAAC0)

    LaunchedEffect(Unit) {
        try {
            val profile = AuthRepository.loadMyProfile()
            displayName = profile.displayName.orEmpty()
            phoneNumber = profile.phoneNumber.orEmpty()
            profession = profile.profession.orEmpty()
            bio = profile.bio.orEmpty()
        } catch (e: Exception) {
            message = e.message ?: "Unable to load your profile."
        } finally {
            loading = false
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = mint,
            background = navy,
            surface = panel,
            onPrimary = navy,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(navy)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TextButton(onClick = onBack) {
                Text("← Back to Settings", color = mint)
            }

            Text(
                "My Profile",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )

            Text(
                "Manage your personal information.",
                color = muted
            )

            if (loading) {
                CircularProgressIndicator(color = mint)
            } else {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    label = { Text("Phone number") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = profession,
                    onValueChange = { profession = it },
                    label = { Text("Profession or occupation") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("About me") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )

                if (message.isNotBlank()) {
                    Text(message, color = mint)
                }

                Button(
                    onClick = {
                        scope.launch {
                            saving = true
                            message = ""

                            try {
                                AuthRepository.updateMyProfile(
                                    displayName = displayName,
                                    phoneNumber = phoneNumber,
                                    profession = profession,
                                    bio = bio
                                )
                                message = "Profile saved successfully."
                            } catch (e: Exception) {
                                message = e.message
                                    ?: "Unable to save your profile."
                            } finally {
                                saving = false
                            }
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (saving) "Saving..." else "Save Profile")
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                "Powered by Nexus Technologies",
                color = muted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
