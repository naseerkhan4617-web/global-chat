package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.auth.PhoneVerificationEvent
import com.example.auth.signInWithPhoneCredential
import com.example.auth.startPhoneVerification
import com.example.auth.verifyPhoneOtp
import com.example.data.CountryCode
import com.example.data.CountryCodes
import com.example.data.LocalAppStrings
import com.example.ui.components.GlassCard
import com.example.ui.theme.Cyan300
import com.example.ui.theme.Cyan400
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkGlass
import com.example.ui.theme.Mint300
import com.example.ui.theme.Sapphire950
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PhoneAuthDialog(
    onDismiss: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val isDark = LocalIsDarkGlass.current

    var selectedCountry by remember { mutableStateOf(CountryCodes.defaultCountry()) }
    var showCountryPicker by remember { mutableStateOf(false) }
    var localPhone by remember { mutableStateOf("") }
    var optionalName by remember { mutableStateOf("") }

    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var otpCode by remember { mutableStateOf("") }
    var resendSecondsLeft by remember { mutableIntStateOf(0) }

    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val formattedE164 = remember(selectedCountry, localPhone) {
        CountryCodes.toE164(selectedCountry, localPhone)
    }
    val displayNumber = remember(selectedCountry, localPhone) {
        CountryCodes.formatDisplay(selectedCountry, localPhone)
    }
    val isPhoneValid = remember(formattedE164) {
        CountryCodes.isValidE164(formattedE164)
    }

    val isOtpStep = verificationId != null

    LaunchedEffect(resendSecondsLeft) {
        if (resendSecondsLeft > 0) {
            delay(1000L)
            resendSecondsLeft -= 1
        }
    }

    fun triggerVerification(useResendToken: Boolean) {
        if (!isPhoneValid) {
            errorMessage = "Please enter a valid phone number for ${selectedCountry.name}."
            return
        }
        errorMessage = null
        isBusy = true
        val launched = startPhoneVerification(
            context = context,
            phoneE164 = formattedE164,
            countryName = selectedCountry.name,
            resendToken = if (useResendToken) resendToken else null
        ) { event ->
            when (event) {
                is PhoneVerificationEvent.AutoVerified -> {
                    scope.launch {
                        val result = signInWithPhoneCredential(event.credential, optionalName)
                        isBusy = false
                        result.onSuccess { onAuthSuccess() }
                            .onFailure { errorMessage = it.localizedMessage }
                    }
                }
                is PhoneVerificationEvent.CodeSent -> {
                    isBusy = false
                    verificationId = event.verificationId
                    resendToken = event.resendToken
                    resendSecondsLeft = 60
                    errorMessage = null
                }
                is PhoneVerificationEvent.Failed -> {
                    isBusy = false
                    errorMessage = event.message
                }
            }
        }
        if (!launched) {
            isBusy = false
        }
    }

    fun submitOtp(code: String) {
        val vid = verificationId ?: return
        val digits = code.filter { it.isDigit() }
        if (digits.length != 6) {
            errorMessage = "Please enter the full 6-digit SMS code."
            return
        }
        errorMessage = null
        isBusy = true
        scope.launch {
            val result = verifyPhoneOtp(vid, digits, optionalName)
            isBusy = false
            result.onSuccess { onAuthSuccess() }
                .onFailure { errorMessage = it.localizedMessage }
        }
    }

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(horizontal = 20.dp)
        ) {
            GlassCard(
                shape = RoundedCornerShape(28.dp),
                elevated = true,
                tintOverride = if (isDark) Color(0xF00B1C36) else Color(0xF5FFFFFF),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Cyan400.copy(alpha = 0.18f))
                                .border(1.dp, Cyan300.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isOtpStep) Icons.Filled.Sms else Icons.Filled.Phone,
                                contentDescription = null,
                                tint = Cyan400,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isOtpStep) strings.verifyCodeTitle else strings.phoneAuthTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isOtpStep) displayNumber else strings.phoneAuthSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { if (!isBusy) onDismiss() },
                            modifier = Modifier.testTag("phone_auth_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close phone sign-in",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!isOtpStep) {
                        // Country Code Picker Trigger
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.75f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    RoundedCornerShape(16.dp)
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(enabled = !isBusy) { showCountryPicker = true }
                                .heightIn(min = 56.dp)
                                .testTag("country_code_picker_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedCountry.flag,
                                    fontSize = 24.sp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedCountry.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${selectedCountry.iso} • ${CountryCodes.all.size} countries supported",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = selectedCountry.dialCode,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    color = Cyan400
                                )
                                Icon(
                                    imageVector = Icons.Filled.ArrowDropDown,
                                    contentDescription = "Choose country code",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Phone Number Input
                        OutlinedTextField(
                            value = localPhone,
                            onValueChange = { input ->
                                localPhone = input.filter { it.isDigit() || it == ' ' || it == '-' }.take(18)
                                errorMessage = null
                            },
                            label = { Text(strings.phoneNumberLabel) },
                            placeholder = {
                                Text(selectedCountry.example.ifBlank { "123 456 7890" })
                            },
                            prefix = {
                                Text(
                                    text = "${selectedCountry.dialCode} ",
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Cyan400
                                )
                            },
                            supportingText = {
                                if (localPhone.isNotBlank()) {
                                    Text(
                                        text = if (isPhoneValid) "E.164: $formattedE164" else "Enter 7–15 digits total with country code",
                                        color = if (isPhoneValid) Mint300 else MaterialTheme.colorScheme.error
                                    )
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            enabled = !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("phone_number_input")
                        )

                        // Optional Display Name
                        OutlinedTextField(
                            value = optionalName,
                            onValueChange = { optionalName = it.take(80) },
                            label = { Text(strings.displayNameOptionalLabel) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            singleLine = true,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("phone_display_name_input")
                        )
                    } else {
                        // OTP Verification Step
                        OutlinedTextField(
                            value = otpCode,
                            onValueChange = { input ->
                                val clean = input.filter { it.isDigit() }.take(6)
                                otpCode = clean
                                errorMessage = null
                                if (clean.length == 6 && !isBusy) {
                                    submitOtp(clean)
                                }
                            },
                            label = { Text(strings.otpLabel) },
                            placeholder = { Text("• • • • • •") },
                            textStyle = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = JetBrainsMono,
                                textAlign = TextAlign.Center,
                                letterSpacing = 6.sp
                            ),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            enabled = !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("otp_code_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    verificationId = null
                                    otpCode = ""
                                    errorMessage = null
                                },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("change_phone_button")
                            ) {
                                Text(strings.changeNumber)
                            }
                            TextButton(
                                onClick = { triggerVerification(useResendToken = true) },
                                enabled = !isBusy && resendSecondsLeft == 0,
                                modifier = Modifier.testTag("resend_otp_button")
                            ) {
                                Text(
                                    text = if (resendSecondsLeft > 0) {
                                        "${strings.resendCode} (${resendSecondsLeft}s)"
                                    } else {
                                        strings.resendCode
                                    }
                                )
                            }
                        }
                    }

                    if (errorMessage != null) {
                        GlassCard(
                            shape = RoundedCornerShape(14.dp),
                            tintOverride = MaterialTheme.colorScheme.error.copy(alpha = 0.22f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Primary Gradient Action Button
                    val actionEnabled = if (isOtpStep) !isBusy && otpCode.length == 6 else !isBusy && isPhoneValid
                    Button(
                        onClick = {
                            if (isOtpStep) submitOtp(otpCode)
                            else triggerVerification(useResendToken = false)
                        },
                        enabled = actionEnabled,
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            contentColor = Sapphire950
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(
                                if (actionEnabled) Brush.horizontalGradient(listOf(Cyan300, Mint300))
                                else Brush.horizontalGradient(
                                    listOf(
                                        Cyan300.copy(alpha = 0.35f),
                                        Mint300.copy(alpha = 0.35f)
                                    )
                                )
                            )
                            .testTag(if (isOtpStep) "verify_otp_button" else "send_otp_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = Sapphire950,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Text(
                                text = if (isOtpStep) strings.verifyCodeButton else strings.sendCodeButton,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Sapphire950
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCountryPicker) {
        CountryPickerDialog(
            selected = selectedCountry,
            onSelect = { country ->
                selectedCountry = country
                showCountryPicker = false
                errorMessage = null
            },
            onDismiss = { showCountryPicker = false }
        )
    }
}

@Composable
private fun CountryPickerDialog(
    selected: CountryCode,
    onSelect: (CountryCode) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isDark = LocalIsDarkGlass.current
    var search by remember { mutableStateOf("") }
    val filtered = remember(search) { CountryCodes.filter(search) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(horizontal = 18.dp, vertical = 28.dp)
        ) {
            GlassCard(
                shape = RoundedCornerShape(28.dp),
                elevated = true,
                tintOverride = if (isDark) Color(0xF5091930) else Color(0xFAFFFFFF),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Public,
                            contentDescription = null,
                            tint = Cyan400,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.selectCountryTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close country picker"
                            )
                        }
                    }

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text(strings.searchCountryPlaceholder) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (search.isNotEmpty()) {
                                IconButton(onClick = { search = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear search"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("country_search_input")
                    )

                    Text(
                        text = "${filtered.size} countries & territories",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(filtered, key = { "${it.iso}_${it.dialCode}" }) { country ->
                            val isSelected = country.iso == selected.iso && country.dialCode == selected.dialCode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .background(
                                        if (isSelected) Cyan400.copy(alpha = 0.16f) else Color.Transparent
                                    )
                                    .clickable { onSelect(country) }
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = country.flag, fontSize = 22.sp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = country.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = country.iso,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = country.dialCode,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Mint300 else Cyan400
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
