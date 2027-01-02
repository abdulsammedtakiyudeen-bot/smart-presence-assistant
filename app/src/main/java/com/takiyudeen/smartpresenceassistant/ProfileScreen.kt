package com.takiyudeen.smartpresenceassistant

import android.app.DatePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.launch

private val ProfileBg = Color(0xFF050B1C)
private val ProfilePanel = Color(0xFF0B1733)
private val ProfilePanel2 = Color(0xFF12264B)
private val ProfileMint = Color(0xFF168BFF)
private val ProfileCyan = Color(0xFF25C7FF)
private val ProfileMuted = Color(0xFF9AAED0)

@Composable
fun ProfileScreen(
    modifier: Modifier,
    onOpenSettings: () -> Unit,
    onOpenPremium: () -> Unit,
    onSignOut: () -> Unit,
    onEditProfile: () -> Unit = {}
) {
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        runCatching { AuthRepository.loadMyProfile() }
            .onSuccess { profile = it }
            .onFailure { message = it.message ?: "Unable to load your profile." }
        loading = false
    }

    Column(
        modifier.fillMaxSize().background(ProfileBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("My Profile", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("Your Smart Presence identity", color = ProfileMuted, fontSize = 13.sp)
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = ProfileMint)
            }
        }

        if (loading) {
            Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ProfileMint)
            }
        } else {
            val p = profile
            Surface(
                color = ProfilePanel,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        if (!p?.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = p?.avatarUrl,
                                contentDescription = "Profile picture",
                                modifier = Modifier.size(112.dp).clip(CircleShape)
                                    .border(2.dp, ProfileMint, CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                Modifier.size(112.dp).clip(CircleShape)
                                    .background(ProfilePanel2).border(2.dp, ProfileMint, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    p?.displayName?.firstOrNull()?.uppercase() ?: "?",
                                    color = ProfileMint, fontSize = 38.sp, fontWeight = FontWeight.Bold
                                )
                            }
                        }

                    }
                    Text(p?.displayName.orEmpty().ifBlank { "Your display name" }, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Phone verification pending", color = ProfileMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    val visibleLocation = listOfNotNull(
                        p?.city?.takeIf { p.showCity && it.isNotBlank() },
                        p?.country?.takeIf { p.showCountry && it.isNotBlank() }
                    ).joinToString(", ")
                    if (visibleLocation.isNotBlank()) {
                        Text(visibleLocation, color = ProfileMuted, fontSize = 13.sp)
                    }
                    Button(
                        onClick = onEditProfile,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ProfileMint, contentColor = ProfileBg)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Edit Profile", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Surface(
                color = ProfilePanel,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = ProfileMint)
                        Spacer(Modifier.width(8.dp))
                        Text("Your privacy", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Your phone number, date of birth and email are kept private in your account. Your profile is not publicly searchable by phone number.",
                        color = ProfileMuted, fontSize = 12.sp, lineHeight = 18.sp
                    )
                }
            }

            ProfileMenuRow("Upgrade to Premium", "View your membership and benefits", onOpenPremium)
            ProfileMenuRow("Settings", "Permissions and app preferences", onOpenSettings)
            TextButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                Text("Sign out", color = Color(0xFFFFA6A6))
            }
            if (message.isNotBlank()) Text(message, color = ProfileMint, fontSize = 12.sp)
        }
    }
}

@Composable
private fun PhoneNumberField(
    label: String, value: String, onValueChange: (String) -> Unit,
    selectedRegion: String, onRegionChange: (String) -> Unit,
    countries: List<CountryInfo>, colors: TextFieldColors
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = countries.firstOrNull { it.region == selectedRegion } ?: countries.first { it.region == "GH" }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = ProfileMuted, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                OutlinedButton(onClick = { expanded = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                    Text("${selected.flag} +${selected.callingCode}", color = Color.White)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 360.dp)) {
                    countries.forEach { item ->
                        DropdownMenuItem(text = { Text("${item.flag}  ${item.name}  +${item.callingCode}") }, onClick = { onRegionChange(item.region); expanded = false })
                    }
                }
            }
            OutlinedTextField(value, onValueChange, modifier = Modifier.weight(1f), singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                placeholder = { Text("Phone number") }, colors = colors)
        }
    }
}

@Composable
private fun ProfileMenuRow(title: String, subtitle: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = ProfilePanel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = ProfileMuted, fontSize = 12.sp)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = ProfileMuted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(modifier: Modifier, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var firstName by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var phone1 by remember { mutableStateOf("") }
    var phone2 by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var dob by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var avatarUrl by remember { mutableStateOf<String?>(null) }
    var countryExpanded by remember { mutableStateOf(false) }
    var genderExpanded by remember { mutableStateOf(false) }
    var countryQuery by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    var phone1Region by remember { mutableStateOf("GH") }
    var phone2Region by remember { mutableStateOf("GH") }
    val countries = remember { supportedCountries() }
    val filteredCountries = remember(countryQuery) { countries.filter { it.name.contains(countryQuery, ignoreCase = true) } }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Unable to read the selected picture.")
                AuthRepository.uploadMyAvatar(bytes)
            }.onSuccess {
                profile = it
                avatarUrl = it.avatarUrl
                message = "Profile picture updated."
            }.onFailure { message = it.message ?: "Unable to upload the picture." }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { AuthRepository.loadMyProfile() }
            .onSuccess { p ->
                profile = p
                firstName = p.firstName.orEmpty()
                displayName = p.displayName.orEmpty()
                phone1Region = inferCountryRegion(p.phoneNumber.orEmpty(), p.country.orEmpty())
                phone2Region = inferCountryRegion(p.secondPhoneNumber.orEmpty(), p.country.orEmpty())
                phone1 = phoneNationalPart(p.phoneNumber.orEmpty(), phone1Region)
                phone2 = phoneNationalPart(p.secondPhoneNumber.orEmpty(), phone2Region)
                gender = p.gender.orEmpty()
                dob = p.dateOfBirth.orEmpty()
                country = p.country.orEmpty()
                city = p.city.orEmpty()
                email = p.contactEmail.orEmpty()
                avatarUrl = p.avatarUrl
                countryQuery = p.country.orEmpty()
            }
            .onFailure { message = it.message ?: "Unable to load your profile." }
        loading = false
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ProfileMint,
        unfocusedBorderColor = ProfileMuted.copy(alpha = 0.35f),
        focusedLabelColor = ProfileMint,
        unfocusedLabelColor = ProfileMuted,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = ProfileMint
    )

    Column(
        modifier.fillMaxSize().background(ProfileBg).verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = ProfileMint)
            }
            Column {
                Text("Edit Profile", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Manage your personal information", color = ProfileMuted, fontSize = 12.sp)
            }
        }

        Surface(
            color = ProfilePanel,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.fillMaxWidth().padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    if (!avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = "Profile picture",
                            modifier = Modifier.size(104.dp).clip(CircleShape).border(2.dp, ProfileMint, CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(Modifier.size(104.dp).clip(CircleShape).background(ProfilePanel2).border(2.dp, ProfileMint, CircleShape), contentAlignment = Alignment.Center) {
                            Text(displayName.firstOrNull()?.uppercase() ?: "?", color = ProfileMint, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        onClick = { photoPicker.launch("image/*") },
                        shape = CircleShape,
                        color = ProfileMint,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = "Change profile picture", tint = ProfileBg, modifier = Modifier.padding(8.dp))
                    }
                }
                Text("My Profile", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Add or update your details below", color = ProfileMuted, fontSize = 12.sp)
            }
        }

        if (loading) {
            Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ProfileMint)
            }
        } else {
            ProfileSectionCard("Personal information") {
                OutlinedTextField(firstName, { firstName = it }, label = { Text("First name (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = textFieldColors)
                OutlinedTextField(displayName, { displayName = it }, label = { Text("Display name *") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = textFieldColors)
                PhoneNumberField("Phone number 1 *", phone1, { phone1 = it }, phone1Region, { phone1Region = it }, countries, textFieldColors)
                PhoneNumberField("Phone number 2 (optional)", phone2, { phone2 = it }, phone2Region, { phone2Region = it }, countries, textFieldColors)
            }

            ProfileSectionCard("Additional information") {
                ExposedDropdownMenuBox(expanded = genderExpanded, onExpandedChange = { genderExpanded = !genderExpanded }) {
                    OutlinedTextField(
                        value = gender, onValueChange = {}, readOnly = true,
                        label = { Text("Gender (optional)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = genderExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(), colors = textFieldColors
                    )
                    ExposedDropdownMenu(expanded = genderExpanded, onDismissRequest = { genderExpanded = false }) {
                        listOf("Female", "Male", "Prefer not to say").forEach { item ->
                            DropdownMenuItem(text = { Text(item) }, onClick = { gender = item; genderExpanded = false })
                        }
                    }
                }

                OutlinedTextField(
                    value = dob, onValueChange = {},
                    readOnly = true,
                    label = { Text("Date of birth (optional)") },
                    trailingIcon = {
                        TextButton(onClick = {
                            val parsed = runCatching { LocalDate.parse(dob) }.getOrNull() ?: LocalDate.of(2000, 1, 1)
                            DatePickerDialog(context, { _, y, m, d -> dob = "%04d-%02d-%02d".format(y, m + 1, d) }, parsed.year, parsed.monthValue - 1, parsed.dayOfMonth).show()
                        }) { Text("Choose", color = ProfileMint) }
                    },
                    modifier = Modifier.fillMaxWidth(), colors = textFieldColors
                )

                ExposedDropdownMenuBox(expanded = countryExpanded, onExpandedChange = { countryExpanded = !countryExpanded }) {
                    OutlinedTextField(
                        value = countryQuery,
                        onValueChange = { countryQuery = it; countryExpanded = true; country = it },
                        label = { Text("Country (optional)") },
                        leadingIcon = { Text(countries.firstOrNull { it.name == countryQuery }?.flag.orEmpty()) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = countryExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        singleLine = true,
                        colors = textFieldColors
                    )
                    ExposedDropdownMenu(expanded = countryExpanded, onDismissRequest = { countryExpanded = false }) {
                        filteredCountries.forEach { item ->
                            DropdownMenuItem(text = { Text("${item.flag}  ${item.name}  +${item.callingCode}") }, onClick = { country = item.name; countryQuery = item.name; countryExpanded = false })
                        }
                    }
                }

                OutlinedTextField(city, { city = it }, label = { Text("City (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = textFieldColors)
                OutlinedTextField(email, { email = it }, label = { Text("Email (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), colors = textFieldColors)
            }

            Surface(color = ProfilePanel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = ProfileMint)
                    Spacer(Modifier.width(9.dp))
                    Text("Your phone numbers, date of birth and email are private. Public profile discovery is kept off by default.", color = ProfileMuted, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }

            if (message.isNotBlank()) Text(message, color = ProfileMint, fontSize = 12.sp)
            Button(
                onClick = {
                    if (displayName.isBlank()) { message = "Please enter a display name."; return@Button }
                    if (phone1.trim().length < 5) { message = "Please enter a valid first phone number."; return@Button }
                    if (dob.isNotBlank() && runCatching { LocalDate.parse(dob) }.isFailure) { message = "Choose a valid date of birth."; return@Button }
                    scope.launch {
                        saving = true
                        message = ""
                        runCatching {
                            AuthRepository.updateMyProfile(
                                firstName = firstName,
                                displayName = displayName,
                                phoneNumber = formatInternationalNumber(phone1, phone1Region),
                                secondPhoneNumber = formatInternationalNumber(phone2, phone2Region),
                                gender = gender,
                                dateOfBirth = dob,
                                country = country,
                                city = city,
                                contactEmail = email
                            )
                            AuthRepository.loadMyProfile()
                        }.onSuccess {
                            profile = it
                            avatarUrl = it.avatarUrl
                            message = "Profile saved successfully."
                        }.onFailure { message = it.message ?: "Unable to save your profile." }
                        saving = false
                    }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ProfileMint, contentColor = ProfileBg)
            ) {
                if (saving) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ProfileBg, strokeWidth = 2.dp)
                else Text("Save Profile", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ProfileSectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = ProfilePanel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, color = ProfileMint, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            content()
        }
    }
}
