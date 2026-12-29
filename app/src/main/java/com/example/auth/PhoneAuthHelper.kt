package com.example.auth

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

private const val PHONE_AUTH_TAG = "PhoneAuth"

sealed interface PhoneVerificationEvent {
    data class AutoVerified(val credential: PhoneAuthCredential) : PhoneVerificationEvent
    data class CodeSent(
        val verificationId: String,
        val resendToken: PhoneAuthProvider.ForceResendingToken
    ) : PhoneVerificationEvent
    data class Failed(val message: String) : PhoneVerificationEvent
}

/**
 * Starts real Firebase Phone Number verification for any E.164 phone number worldwide.
 * Requires Phone Sign-In enabled in Firebase Console (Authentication -> Sign-in method -> Phone).
 */
fun startPhoneVerification(
    context: Context,
    phoneE164: String,
    countryName: String? = null,
    resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    onEvent: (PhoneVerificationEvent) -> Unit
): Boolean {
    val activity = context.findActivity()
    if (activity == null) {
        onEvent(PhoneVerificationEvent.Failed("Unable to verify phone number without an Activity context."))
        return false
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            Log.d(PHONE_AUTH_TAG, "Phone verification auto-completed")
            onEvent(PhoneVerificationEvent.AutoVerified(credential))
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.e(PHONE_AUTH_TAG, "Phone verification failed: ${e.message}", e)
            onEvent(PhoneVerificationEvent.Failed(mapPhoneAuthError(e, countryName)))
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            Log.d(PHONE_AUTH_TAG, "SMS verification code sent")
            onEvent(PhoneVerificationEvent.CodeSent(verificationId, token))
        }
    }

    return try {
        val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
            .setPhoneNumber(phoneE164)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
        if (resendToken != null) {
            builder.setForceResendingToken(resendToken)
        }
        PhoneAuthProvider.verifyPhoneNumber(builder.build())
        true
    } catch (e: Exception) {
        Log.e(PHONE_AUTH_TAG, "Failed to launch PhoneAuthProvider", e)
        onEvent(PhoneVerificationEvent.Failed(mapPhoneAuthError(e, countryName)))
        false
    }
}

/**
 * Completes sign-in with either a manual SMS code credential or an auto-retrieved credential.
 * Optionally updates Firebase Auth displayName for new phone accounts.
 */
suspend fun signInWithPhoneCredential(
    credential: PhoneAuthCredential,
    optionalDisplayName: String?
): Result<Unit> = try {
    val result = Firebase.auth.signInWithCredential(credential).await()
    val cleanName = optionalDisplayName?.trim()?.take(80)
    if (!cleanName.isNullOrBlank()) {
        val user = result.user
        if (user != null && user.displayName.isNullOrBlank()) {
            try {
                user.updateProfile(
                    UserProfileChangeRequest.Builder()
                        .setDisplayName(cleanName)
                        .build()
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(PHONE_AUTH_TAG, "Could not set initial display name: ${e.message}")
            }
        }
    }
    Result.success(Unit)
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.e(PHONE_AUTH_TAG, "Phone sign-in failed", e)
    Result.failure(IllegalStateException(mapPhoneAuthError(e), e))
}

suspend fun verifyPhoneOtp(
    verificationId: String,
    smsCode: String,
    optionalDisplayName: String?
): Result<Unit> {
    val cleanCode = smsCode.filter { it.isDigit() }
    if (cleanCode.length != 6) {
        return Result.failure(IllegalArgumentException("Please enter the 6-digit verification code."))
    }
    val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
    return signInWithPhoneCredential(credential, optionalDisplayName)
}

private fun mapPhoneAuthError(e: Exception, countryName: String? = null): String {
    if (e is FirebaseTooManyRequestsException) {
        return "Too many SMS attempts right now. Please wait a bit or continue with Google."
    }
    if (e is FirebaseAuthInvalidCredentialsException) {
        return formatPhoneAuthErrorMessage(e.errorCode, e.localizedMessage, countryName)
    }
    if (e is FirebaseAuthException) {
        return formatPhoneAuthErrorMessage(e.errorCode, e.localizedMessage, countryName)
    }
    return formatPhoneAuthErrorMessage(null, e.localizedMessage, countryName)
}

internal fun formatPhoneAuthErrorMessage(
    errorCode: String?,
    rawMessage: String?,
    countryName: String? = null
): String {
    val msg = rawMessage.orEmpty()
    val target = countryName?.takeIf { it.isNotBlank() } ?: "this country/region"

    if (msg.contains("region", ignoreCase = true) ||
        msg.contains("SMS unable to be sent", ignoreCase = true)
    ) {
        return "SMS to $target is blocked by your Firebase SMS region policy. Enable $target in Firebase Console → Authentication → Settings → SMS region policy, use a test phone number, or continue with Google."
    }
    if (errorCode == "ERROR_BILLING_NOT_ENABLED" ||
        msg.contains("BILLING_NOT_ENABLED", ignoreCase = true)
    ) {
        return "Real SMS sending requires the Firebase Blaze plan. Upgrade in Firebase Console, add a test phone number for free testing, or continue with Google."
    }

    return when (errorCode) {
        "ERROR_INVALID_VERIFICATION_CODE" ->
            "That 6-digit code doesn't match. Please double-check and try again."
        "ERROR_SESSION_EXPIRED" ->
            "This code expired. Tap Resend code for a new one."
        "ERROR_OPERATION_NOT_ALLOWED" ->
            "Phone Sign-In isn't enabled in Firebase Console yet (Authentication → Sign-in method → Phone). Enable it there or continue with Google."
        "ERROR_QUOTA_EXCEEDED" ->
            "Daily SMS quota reached. Please try again later or continue with Google."
        "ERROR_APP_NOT_AUTHORIZED",
        "ERROR_MISSING_CLIENT_IDENTIFIER",
        "ERROR_CAPTCHA_CHECK_FAILED" ->
            "SMS verification couldn't verify this app. Ensure Phone Auth is enabled, SHA-1/SHA-256 are registered, and reCAPTCHA Enterprise is configured if required in Firebase Console."
        "ERROR_INVALID_PHONE_NUMBER" ->
            "That phone number looks invalid. Check the country code and digits."
        else -> {
            if (msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true)) {
                "Phone Sign-In isn't enabled in Firebase Console yet (Authentication → Sign-in method → Phone). Enable it there or continue with Google."
            } else {
                msg.ifBlank { "Phone verification failed. Please try again." }
            }
        }
    }
}

