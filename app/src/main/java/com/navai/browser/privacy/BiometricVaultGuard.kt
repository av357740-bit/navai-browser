package com.navai.browser.privacy

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.io.File

/**
 * Native Android Biometric / Device PIN Privacy Vault Guard.
 *
 * STRICT PRIVACY BOUNDARY:
 * Protects ONLY Private Tabs, Private Bookmarks, and Private Downloaded Media (.nomedia).
 * NEVER stores personal identity, Aadhaar, PAN, phone, email, or form profile data.
 */
object BiometricVaultGuard {

    /**
     * API-safe authenticators:
     * - Android 11+ (API 30+): BIOMETRIC_STRONG | BIOMETRIC_WEAK | DEVICE_CREDENTIAL
     * - Android 9-10 (API 28-29): BIOMETRIC_WEAK | DEVICE_CREDENTIAL (STRONG | DEVICE_CREDENTIAL throws IllegalArgumentException!)
     * - Android 8 (API 26-27): BIOMETRIC_WEAK (fallback to negative button if no biometric hardware)
     */
    private fun allowedAuthenticators(): Int = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ->
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        else ->
            BiometricManager.Authenticators.BIOMETRIC_WEAK
    }

    fun canAuthenticate(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val status = runCatching { manager.canAuthenticate(allowedAuthenticators()) }
            .getOrDefault(BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE)
        return status == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "Unlock NavAI Privacy Vault",
        subtitle: String = "Use Fingerprint, Face, or Device PIN",
        onAuthenticated: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (!canAuthenticate(activity)) {
            onError("No fingerprint or device screen lock is set up on this phone.")
            return
        }

        val authenticators = allowedAuthenticators()
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onAuthenticated()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onError(errString.toString())
                }
            }
        )

        runCatching {
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(authenticators)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                builder.setNegativeButtonText("Cancel")
            }
            prompt.authenticate(builder.build())
        }.onFailure { err ->
            onError(err.message ?: "Biometric prompt is unavailable on this device.")
        }
    }

    /**
     * Ensures app-private media folder contains a .nomedia marker so Android Gallery never indexes it.
     */
    fun getPrivateMediaFolder(context: Context): File {
        return File(context.filesDir, "private_vault_media").apply {
            mkdirs()
            val marker = File(this, ".nomedia")
            if (!marker.exists()) runCatching { marker.createNewFile() }
        }
    }
}
