package com.opencode.habitflow.util

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

object AppLock {

    fun isDeviceSecure(context: Context): Boolean {
        val keyguard = context.getSystemService(KeyguardManager::class.java) ?: return false
        return keyguard.isDeviceSecure
    }

    fun hasBiometric(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val pm = context.packageManager
        return pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                pm.hasSystemFeature(PackageManager.FEATURE_FACE)) ||
            pm.hasSystemFeature(PackageManager.FEATURE_IRIS)
    }

    fun credentialIntent(context: Context): Intent? {
        val keyguard = context.getSystemService(KeyguardManager::class.java) ?: return null
        if (!keyguard.isDeviceSecure) return null
        return keyguard.createConfirmDeviceCredentialIntent(
            "Desbloquear HabitFlow",
            "Confirme seu PIN, padrão ou senha",
        )
    }

    fun authenticateBiometric(
        activity: Activity,
        onResult: (Boolean, String?) -> Unit,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasBiometric(activity)) {
            return false
        }
        return try {
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt.Builder(activity)
                .setTitle("Desbloquear HabitFlow")
                .setSubtitle("Use sua biometria para continuar")
                .setDescription("Seus registros ficam protegidos neste aparelho.")
                .setNegativeButton("Cancelar", executor) { _, _ ->
                    onResult(false, null)
                }
                .build()
            prompt.authenticate(
                CancellationSignal(),
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(
                        result: BiometricPrompt.AuthenticationResult?,
                    ) {
                        onResult(true, null)
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onResult(false, errString?.toString())
                    }

                    override fun onAuthenticationFailed() {
                    }
                },
            )
            true
        } catch (t: Throwable) {
            onResult(false, t.message)
            false
        }
    }
}
