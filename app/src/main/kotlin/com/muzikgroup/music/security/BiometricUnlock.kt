package com.muzikgroup.music.security

import android.app.Activity
import android.hardware.biometrics.BiometricPrompt
import android.hardware.fingerprint.FingerprintManager
import android.os.Build
import androidx.annotation.RequiresApi
import java.security.KeyStore
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

object BiometricUnlock {
    private const val ALIAS = "muzik_app_lock_biometric"

    @RequiresApi(Build.VERSION_CODES.P)
    fun isAvailable(activity: Activity): Boolean =
        activity.getSystemService(FingerprintManager::class.java)?.let {
            it.isHardwareDetected && it.hasEnrolledFingerprints()
        } == true

    @RequiresApi(Build.VERSION_CODES.P)
    fun authenticate(activity: Activity, onSuccess: () -> Unit, onFailure: (CharSequence) -> Unit = {}) {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!keyStore.containsAlias(ALIAS)) {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            generator.init(
                KeyGenParameterSpec.Builder(
                    ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setUserAuthenticationRequired(true)
                    .setInvalidatedByBiometricEnrollment(false)
                    .build(),
            )
            generator.generateKey()
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            keyStore.getKey(ALIAS, null),
            GCMParameterSpec(128, ByteArray(12)),
        )
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle("Unlock Muzik")
            .setSubtitle("Confirm your biometric to continue")
            .setNegativeButton("Use PIN", activity.mainExecutor) { _, _ -> }
            .build()
        prompt.authenticate(
            BiometricPrompt.CryptoObject(cipher),
            android.os.CancellationSignal(),
            Executors.newSingleThreadExecutor(),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onFailure(errString)
                override fun onAuthenticationFailed() = onFailure("Biometric not recognized")
            },
        )
    }
}
