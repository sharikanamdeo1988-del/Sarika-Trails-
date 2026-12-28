package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

private const val PHONE_AUTH_TAG = "PhoneOtpAuth"

data class CountryCodeOption(
    val flag: String,
    val name: String,
    val dialCode: String
)

val DefaultCountryCodes = listOf(
    CountryCodeOption(flag = "IN", name = "India", dialCode = "+91"),
    CountryCodeOption(flag = "US", name = "United States", dialCode = "+1"),
    CountryCodeOption(flag = "GB", name = "United Kingdom", dialCode = "+44"),
    CountryCodeOption(flag = "AE", name = "UAE", dialCode = "+971"),
    CountryCodeOption(flag = "AU", name = "Australia", dialCode = "+61"),
    CountryCodeOption(flag = "SG", name = "Singapore", dialCode = "+65"),
    CountryCodeOption(flag = "DE", name = "Germany", dialCode = "+49"),
    CountryCodeOption(flag = "FR", name = "France", dialCode = "+33"),
    CountryCodeOption(flag = "JP", name = "Japan", dialCode = "+81")
)

private tailrec fun Context?.findActivityForPhoneAuth(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityForPhoneAuth()
    else -> null
}

fun formatE164PhoneNumber(dialCode: String, rawLocalNumber: String): String? {
    val cleanDial = dialCode.trim().removePrefix("+").filter { it.isDigit() }
    val cleanLocal = rawLocalNumber.filter { it.isDigit() }
    if (cleanDial.isEmpty() || cleanLocal.length < 6 || cleanLocal.length > 14) {
        return null
    }
    val combined = cleanDial + cleanLocal
    return if (combined.length in 8..15) "+$combined" else null
}

fun startPhoneOtpVerification(
    context: Context,
    phoneNumberE164: String,
    pendingDisplayName: String?,
    resendToken: PhoneAuthProvider.ForceResendingToken?,
    scope: CoroutineScope,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
    onAutoVerified: () -> Unit,
    onError: (String) -> Unit
) {
    val activity = context.findActivityForPhoneAuth()
    if (activity == null) {
        onError("Unable to start phone verification without an active screen.")
        return
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            scope.launch {
                val result = signInWithPhoneCredential(credential, pendingDisplayName)
                result.onSuccess { onAutoVerified() }
                    .onFailure { err -> onError(mapPhoneAuthError(err)) }
            }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.e(PHONE_AUTH_TAG, "Phone OTP verification failed", e)
            onError(mapPhoneAuthError(e))
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId, token)
        }
    }

    val optionsBuilder = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(phoneNumberE164)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)

    if (resendToken != null) {
        optionsBuilder.setForceResendingToken(resendToken)
    }

    try {
        PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
    } catch (e: Exception) {
        Log.e(PHONE_AUTH_TAG, "Failed to invoke verifyPhoneNumber", e)
        onError(mapPhoneAuthError(e))
    }
}

suspend fun verifyPhoneOtpCode(
    verificationId: String,
    smsCode: String,
    pendingDisplayName: String?
): Result<Unit> {
    val cleanCode = smsCode.trim()
    if (cleanCode.length != 6 || !cleanCode.all { it.isDigit() }) {
        return Result.failure(IllegalArgumentException("Enter the 6-digit OTP code."))
    }
    return try {
        val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
        signInWithPhoneCredential(credential, pendingDisplayName)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(Exception(mapPhoneAuthError(e), e))
    }
}

private suspend fun signInWithPhoneCredential(
    credential: PhoneAuthCredential,
    pendingDisplayName: String?
): Result<Unit> {
    return try {
        val authResult = Firebase.auth.signInWithCredential(credential).await()
        val safeName = pendingDisplayName?.trim()?.take(80)?.takeIf { it.isNotBlank() }
        val user = authResult.user
        if (user != null && safeName != null && user.displayName.isNullOrBlank()) {
            try {
                user.updateProfile(userProfileChangeRequest { displayName = safeName }).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(PHONE_AUTH_TAG, "Unable to update display name after OTP sign-in: ${e.message}")
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(PHONE_AUTH_TAG, "signInWithCredential failed", e)
        Result.failure(Exception(mapPhoneAuthError(e), e))
    }
}

private fun mapPhoneAuthError(error: Throwable): String {
    val message = error.localizedMessage.orEmpty()
    val errorCode = (error as? FirebaseAuthException)?.errorCode.orEmpty()
    return when {
        error is IllegalArgumentException -> message.ifBlank { "Please check your details." }
        errorCode == "ERROR_OPERATION_NOT_ALLOWED" ||
            message.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
            message.contains("not enabled", ignoreCase = true) ->
            "Phone OTP sign-in is not enabled yet in Firebase Console. Enable Authentication → Sign-in method → Phone, or continue with Google below."
        errorCode == "ERROR_INVALID_VERIFICATION_CODE" ->
            "That OTP code doesn't match. Please check the SMS and try again."
        errorCode == "ERROR_SESSION_EXPIRED" ->
            "Your OTP expired. Tap Resend OTP to get a new code."
        error is FirebaseAuthInvalidCredentialsException ->
            "Invalid phone number or verification code."
        error is FirebaseTooManyRequestsException ->
            "Too many SMS attempts. Please wait a minute and try again."
        else -> message.ifBlank { "Verification failed. Please try again." }
    }
}
