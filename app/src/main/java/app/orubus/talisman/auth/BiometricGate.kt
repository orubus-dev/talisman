package app.orubus.talisman.auth

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Android's Face ID: BiometricPrompt Class 3 (STRONG) covers fingerprint,
 * face and iris on devices that ship them. Credential fallback stays manual
 * so the user can always reach the PIN/pattern/password pad.
 */
object BiometricGate {

    fun canAuthenticate(ctx: Context): Int =
        BiometricManager.from(ctx)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)

    fun prompt(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onError: (code: Int, message: CharSequence) -> Unit = { _, _ -> }
    ) {
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
                override fun onAuthenticationError(code: Int, errString: CharSequence) {
                    onError(code, errString)
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock")
            .setSubtitle("Talisman is guarding this app")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButtonText("Use secret")
            .build()
        prompt.authenticate(info)
    }
}
