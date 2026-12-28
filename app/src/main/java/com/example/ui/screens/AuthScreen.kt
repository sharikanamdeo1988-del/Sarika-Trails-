package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.auth.CountryCodeOption
import com.example.ui.auth.DefaultCountryCodes
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.auth.formatE164PhoneNumber
import com.example.ui.auth.startPhoneOtpVerification
import com.example.ui.auth.verifyPhoneOtpCode
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthMode {
    SIGN_IN,
    SIGN_UP
}

private enum class OtpStep {
    PHONE_ENTRY,
    CODE_VERIFY
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var authMode by remember { mutableStateOf(AuthMode.SIGN_IN) }
    var otpStep by remember { mutableStateOf(OtpStep.PHONE_ENTRY) }
    var fullName by remember { mutableStateOf("") }
    var selectedCountry by remember { mutableStateOf(DefaultCountryCodes.first()) }
    var countryMenuExpanded by remember { mutableStateOf(false) }
    var phoneInput by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var sentPhoneE164 by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var resendSecondsLeft by remember { mutableIntStateOf(0) }
    var isSendingOtp by remember { mutableStateOf(false) }
    var isVerifyingOtp by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = otpStep == OtpStep.CODE_VERIFY) {
        otpStep = OtpStep.PHONE_ENTRY
        otpCode = ""
        errorMessage = null
        statusMessage = null
    }

    LaunchedEffect(otpStep, resendSecondsLeft) {
        if (otpStep == OtpStep.CODE_VERIFY && resendSecondsLeft > 0) {
            delay(1000L)
            resendSecondsLeft -= 1
        }
    }

    fun triggerSendOtp(isResend: Boolean) {
        errorMessage = null
        statusMessage = null

        val trimmedName = fullName.trim()
        if (authMode == AuthMode.SIGN_UP && trimmedName.length < 2) {
            errorMessage = "Please enter your full name to create an account."
            return
        }

        val e164 = if (isResend && sentPhoneE164.isNotBlank()) {
            sentPhoneE164
        } else {
            formatE164PhoneNumber(selectedCountry.dialCode, phoneInput)
        }

        if (e164 == null) {
            errorMessage = "Enter a valid mobile number."
            return
        }

        isSendingOtp = true
        startPhoneOtpVerification(
            context = context,
            phoneNumberE164 = e164,
            pendingDisplayName = if (authMode == AuthMode.SIGN_UP) trimmedName else null,
            resendToken = if (isResend) resendToken else null,
            scope = scope,
            onCodeSent = { verId, token ->
                isSendingOtp = false
                verificationId = verId
                resendToken = token
                sentPhoneE164 = e164
                otpCode = ""
                resendSecondsLeft = 60
                otpStep = OtpStep.CODE_VERIFY
                statusMessage = "6-digit OTP sent to $e164"
            },
            onAutoVerified = {
                isSendingOtp = false
                isVerifyingOtp = false
                onAuthSuccess()
            },
            onError = { msg ->
                isSendingOtp = false
                isVerifyingOtp = false
                errorMessage = msg
            }
        )
    }

    fun triggerVerifyOtp() {
        val verId = verificationId
        if (verId.isNullOrBlank()) {
            errorMessage = "Request an OTP code first."
            return
        }
        errorMessage = null
        statusMessage = null
        isVerifyingOtp = true
        scope.launch {
            val result = verifyPhoneOtpCode(
                verificationId = verId,
                smsCode = otpCode,
                pendingDisplayName = if (authMode == AuthMode.SIGN_UP) fullName.trim() else null
            )
            isVerifyingOtp = false
            result.onSuccess {
                onAuthSuccess()
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Invalid OTP code. Please try again."
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF141413))
    ) {
        Image(
            painter = painterResource(R.drawable.img_hero_atelier),
            contentDescription = "Drape AR editorial fitting studio",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF141413).copy(alpha = 0.50f),
                            Color(0xFF141413).copy(alpha = 0.72f),
                            Color(0xFF141413).copy(alpha = 0.96f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 16.dp, bottom = 20.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF161614),
                    border = BorderStroke(1.5.dp, Color(0xFFE8DED1).copy(alpha = 0.35f)),
                    shadowElevation = 12.dp,
                    modifier = Modifier.size(84.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_fg_art),
                        contentDescription = "Drape AR app icon",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(24.dp))
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayLarge,
                    color = Color(0xFFFAF8F5)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.hero_eyebrow),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFDB8D74)
                )
            }

            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (authMode == AuthMode.SIGN_UP) {
                            "Create your fitting account"
                        } else {
                            "Welcome back"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Verify your mobile number with a one-time SMS code or continue with Google.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    AuthModeToggle(
                        selectedMode = authMode,
                        enabled = !isSendingOtp && !isVerifyingOtp,
                        onSelect = { newMode ->
                            authMode = newMode
                            errorMessage = null
                            statusMessage = null
                            if (otpStep == OtpStep.CODE_VERIFY) {
                                otpStep = OtpStep.PHONE_ENTRY
                                otpCode = ""
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    AnimatedContent(
                        targetState = otpStep,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "auth_otp_step"
                    ) { step ->
                        if (step == OtpStep.PHONE_ENTRY) {
                            PhoneEntryStep(
                                authMode = authMode,
                                fullName = fullName,
                                onFullNameChange = {
                                    fullName = it
                                    errorMessage = null
                                },
                                selectedCountry = selectedCountry,
                                countryMenuExpanded = countryMenuExpanded,
                                onToggleCountryMenu = { countryMenuExpanded = it },
                                onSelectCountry = {
                                    selectedCountry = it
                                    countryMenuExpanded = false
                                    errorMessage = null
                                },
                                phoneInput = phoneInput,
                                onPhoneInputChange = { raw ->
                                    phoneInput = raw.filter { it.isDigit() || it == ' ' || it == '-' }.take(16)
                                    errorMessage = null
                                },
                                isSendingOtp = isSendingOtp,
                                onSendOtp = { triggerSendOtp(isResend = false) }
                            )
                        } else {
                            OtpVerifyStep(
                                authMode = authMode,
                                sentPhoneE164 = sentPhoneE164,
                                otpCode = otpCode,
                                onOtpChange = { raw ->
                                    otpCode = raw.filter { it.isDigit() }.take(6)
                                    errorMessage = null
                                },
                                resendSecondsLeft = resendSecondsLeft,
                                isSendingOtp = isSendingOtp,
                                isVerifyingOtp = isVerifyingOtp,
                                onVerify = { triggerVerifyOtp() },
                                onResend = { triggerSendOtp(isResend = true) },
                                onChangeNumber = {
                                    otpStep = OtpStep.PHONE_ENTRY
                                    otpCode = ""
                                    errorMessage = null
                                    statusMessage = null
                                }
                            )
                        }
                    }

                    statusMessage?.let { info ->
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sms,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = info,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    errorMessage?.let { msg ->
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.auth_or_divider),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    GoogleSignInButton(
                        onAuthSuccess = {
                            errorMessage = null
                            onAuthSuccess()
                        },
                        onAuthError = { errorMessage = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthModeToggle(
    selectedMode: AuthMode,
    enabled: Boolean,
    onSelect: (AuthMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AuthModePill(
                label = stringResource(R.string.auth_mode_sign_in),
                selected = selectedMode == AuthMode.SIGN_IN,
                enabled = enabled,
                testTag = "auth_mode_sign_in",
                modifier = Modifier.weight(1f),
                onClick = { onSelect(AuthMode.SIGN_IN) }
            )
            AuthModePill(
                label = stringResource(R.string.auth_mode_sign_up),
                selected = selectedMode == AuthMode.SIGN_UP,
                enabled = enabled,
                testTag = "auth_mode_sign_up",
                modifier = Modifier.weight(1f),
                onClick = { onSelect(AuthMode.SIGN_UP) }
            )
        }
    }
}

@Composable
private fun AuthModePill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun PhoneEntryStep(
    authMode: AuthMode,
    fullName: String,
    onFullNameChange: (String) -> Unit,
    selectedCountry: CountryCodeOption,
    countryMenuExpanded: Boolean,
    onToggleCountryMenu: (Boolean) -> Unit,
    onSelectCountry: (CountryCodeOption) -> Unit,
    phoneInput: String,
    onPhoneInputChange: (String) -> Unit,
    isSendingOtp: Boolean,
    onSendOtp: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (authMode == AuthMode.SIGN_UP) {
            OutlinedTextField(
                value = fullName,
                onValueChange = onFullNameChange,
                label = { Text(stringResource(R.string.auth_full_name_label)) },
                leadingIcon = {
                    Icon(Icons.Rounded.PersonOutline, contentDescription = null)
                },
                singleLine = true,
                enabled = !isSendingOtp,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_name_input")
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.padding(top = 8.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isSendingOtp) { onToggleCountryMenu(true) }
                        .testTag("country_code_picker")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedCountry.flag} ${selectedCountry.dialCode}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = "Choose country code",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                DropdownMenu(
                    expanded = countryMenuExpanded,
                    onDismissRequest = { onToggleCountryMenu(false) }
                ) {
                    DefaultCountryCodes.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text("${option.flag}  ${option.name} (${option.dialCode})")
                            },
                            onClick = { onSelectCountry(option) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = phoneInput,
                onValueChange = onPhoneInputChange,
                label = { Text(stringResource(R.string.auth_phone_label)) },
                leadingIcon = {
                    Icon(Icons.Rounded.PhoneAndroid, contentDescription = null)
                },
                singleLine = true,
                enabled = !isSendingOtp,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("phone_number_input")
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onSendOtp,
            enabled = !isSendingOtp && phoneInput.count { it.isDigit() } >= 6,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("send_otp_button")
        ) {
            if (isSendingOtp) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onTertiary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Sending OTP…", style = MaterialTheme.typography.labelLarge)
            } else {
                Icon(
                    imageVector = Icons.Rounded.Sms,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.auth_send_otp), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun OtpVerifyStep(
    authMode: AuthMode,
    sentPhoneE164: String,
    otpCode: String,
    onOtpChange: (String) -> Unit,
    resendSecondsLeft: Int,
    isSendingOtp: Boolean,
    isVerifyingOtp: Boolean,
    onVerify: () -> Unit,
    onResend: () -> Unit,
    onChangeNumber: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Code sent to $sentPhoneE164",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onChangeNumber,
                enabled = !isVerifyingOtp && !isSendingOtp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("change_phone_button")
            ) {
                Text(stringResource(R.string.auth_change_number))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        SixDigitOtpField(
            value = otpCode,
            enabled = !isVerifyingOtp,
            onValueChange = onOtpChange
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onVerify,
            enabled = !isVerifyingOtp && !isSendingOtp && otpCode.length == 6,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("verify_otp_button")
        ) {
            if (isVerifyingOtp) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onTertiary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Verifying…", style = MaterialTheme.typography.labelLarge)
            } else {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (authMode == AuthMode.SIGN_UP) {
                        stringResource(R.string.auth_verify_create)
                    } else {
                        stringResource(R.string.auth_verify_continue)
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        TextButton(
            onClick = onResend,
            enabled = resendSecondsLeft == 0 && !isSendingOtp && !isVerifyingOtp,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("resend_otp_button")
        ) {
            Text(
                text = if (resendSecondsLeft > 0) {
                    "Resend OTP in ${resendSecondsLeft}s"
                } else {
                    stringResource(R.string.auth_resend_otp)
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun SixDigitOtpField(
    value: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.tertiary),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Six-digit OTP verification code" }
            .testTag("otp_code_input"),
        decorationBox = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(6) { index ->
                    val char = value.getOrNull(index)?.toString().orEmpty()
                    val isFocused = index == value.length || (value.length == 6 && index == 5)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (char.isNotEmpty()) {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (isFocused) 2.dp else 1.dp,
                            color = if (isFocused) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = char,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    )
}
