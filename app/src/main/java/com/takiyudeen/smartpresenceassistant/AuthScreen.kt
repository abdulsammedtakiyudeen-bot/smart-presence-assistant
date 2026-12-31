
package com.takiyudeen.smartpresenceassistant

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(onAuthenticated: () -> Unit) {
    var screen by remember { mutableStateOf("login") }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showResend by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val mint = Color(0xFF55D6B0)
    val navy = Color(0xFF101A2C)
    val panel = Color(0xFF1B2940)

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
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = navy
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    "SMART PRESENCE",
                    color = mint,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    when (screen) {
                        "signup" -> "Create your account"
                        "forgot" -> "Reset your password"
                        else -> "Welcome back"
                    },
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    when (screen) {
                        "signup" -> "Create an account to get started."
                        "forgot" -> "We'll send password recovery instructions to your email."
                        else -> "Sign in to continue to Smart Presence."
                    },
                    color = Color.LightGray
                )

                Spacer(Modifier.height(28.dp))

                if (screen == "signup") {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Full name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(12.dp))
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email address") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email
                    )
                )

                if (screen != "forgot") {
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                )
                            }
                        }
                    )
                }

                Spacer(Modifier.height(18.dp))

                if (message.isNotBlank()) {
                    Text(
                        message,
                        color = mint,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(12.dp))
                }

                Button(
                    onClick = {
                        message = ""

                        if (email.isBlank()) {
                            message = "Please enter your email address."
                            return@Button
                        }

                        if (screen == "signup" && name.isBlank()) {
                            message = "Please enter your name."
                            return@Button
                        }

                        if (screen != "forgot" && password.length < 6) {
                            message = "Password must contain at least 6 characters."
                            return@Button
                        }

                        scope.launch {
                            busy = true

                            try {
                                when (screen) {
                                    "signup" -> {
                                        AuthRepository.signUp(
                                            name,
                                            email,
                                            password
                                        )
                                        showResend = true
                                        screen = "login"
                                        password = ""
                                        message = "Account request submitted. Check your email for verification."
                                    }

                                    "forgot" -> {
                                        AuthRepository.forgotPassword(email)
                                        message = "If an account exists for this email, recovery instructions will be sent."
                                    }

                                    else -> {
                                        AuthRepository.signIn(
                                            email,
                                            password
                                        )
                                        onAuthenticated()
                                    }
                                }
                            } catch (e: Exception) {
                                message = e.message ?: "Something went wrong. Please try again."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        if (busy) "Please wait..." else when (screen) {
                            "signup" -> "Create account"
                            "forgot" -> "Send recovery email"
                            else -> "Log in"
                        }
                    )
                }

                if (showResend && screen == "login") {
                    TextButton(
                        onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    AuthRepository.resendVerification(email)
                                    message = "Verification email requested. Check your inbox."
                                } catch (e: Exception) {
                                    message = e.message ?: "Unable to resend verification email."
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Resend verification email")
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (screen == "login") {
                    TextButton(
                        onClick = {
                            screen = "forgot"
                            message = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Forgot password?")
                    }

                    TextButton(
                        onClick = {
                            screen = "signup"
                            message = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Create a new account")
                    }
                } else {
                    TextButton(
                        onClick = {
                            screen = "login"
                            message = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Back to login")
                    }
                }

                Spacer(Modifier.height(28.dp))

                Text(
                    "Powered by Nexus Technologies",
                    color = Color.Gray,
                    fontSize = 12.sp
                )
            }
        }
    }
}
