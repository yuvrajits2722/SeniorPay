package com.app.oldageupi.util

import android.content.Context
import android.content.pm.PackageManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

data class BiometricSupport(
    val ok: Boolean,
    val reason: String? = null, // "no_hardware" | "not_enrolled"
    val label: String = "Fingerprint"
)

object BiometricHelper {

    const val ALLOWED_AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_STRONG

    fun getSupport(context: Context): BiometricSupport {
        val hasFingerprintHardware = context.packageManager
            .hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        if (!hasFingerprintHardware) {
            return BiometricSupport(ok = false, reason = "no_hardware", label = "Fingerprint")
        }

        val manager = BiometricManager.from(context)
        return when (manager.canAuthenticate(ALLOWED_AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS ->
                BiometricSupport(ok = true, reason = null, label = "Fingerprint")
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                BiometricSupport(ok = false, reason = "not_enrolled", label = "Fingerprint")
            else ->
                BiometricSupport(ok = false, reason = "no_hardware", label = "Fingerprint")
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailure: (String?) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    val msg = if (
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_USER_CANCELED
                    ) {
                        null
                    } else {
                        errString.toString()
                    }
                    onFailure(msg)
                }

                override fun onAuthenticationFailed() {
                    // System fingerprint prompt stays open for retry
                }
            }
        )

        // Fingerprint biometric only: no device PIN/pattern/password fallback
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .setConfirmationRequired(false)
            .setNegativeButtonText("Cancel")
            .build()

        prompt.authenticate(promptInfo)
    }
}
