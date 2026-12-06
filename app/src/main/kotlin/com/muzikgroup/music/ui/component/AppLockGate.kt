package com.muzikgroup.music.ui.component

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.muzikgroup.music.R
import com.muzikgroup.music.constants.AppLockEnabledKey
import com.muzikgroup.music.constants.AppLockTimeoutMinutesKey
import com.muzikgroup.music.constants.AppLockVerifierKey
import com.muzikgroup.music.security.AppLockVerifier
import com.muzikgroup.music.security.BiometricUnlock
import com.muzikgroup.music.utils.rememberPreference

@Composable
fun AppLockGate(content: @Composable () -> Unit) {
    val (enabled) = rememberPreference(AppLockEnabledKey, defaultValue = false)
    val (verifier) = rememberPreference(AppLockVerifierKey, defaultValue = "")
    val (timeoutMinutes) = rememberPreference(AppLockTimeoutMinutesKey, defaultValue = 0)
    if (!enabled || verifier.isBlank()) {
        content()
        return
    }

    var unlocked by remember { mutableStateOf(false) }
    var unlockedAt by remember { mutableStateOf(0L) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, timeoutMinutes, enabled) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    if (timeoutMinutes <= 0) unlocked = false
                }
                androidx.lifecycle.Lifecycle.Event.ON_START -> {
                    if (timeoutMinutes > 0 && unlockedAt > 0L &&
                        System.currentTimeMillis() - unlockedAt >= timeoutMinutes * 60_000L
                    ) unlocked = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (unlocked) {
        content()
        return
    }

    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val biometricAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
        context is Activity && runCatching { BiometricUnlock.isAvailable(context) }.getOrDefault(false)
    Column(
        modifier = Modifier.padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.app_lock_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.app_lock_desc), color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = pin,
            onValueChange = { value -> if (value.length <= 12 && value.all(Char::isDigit)) { pin = value; error = false } },
            label = { Text(stringResource(R.string.app_lock_pin)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            isError = error,
            supportingText = if (error) ({ Text(stringResource(R.string.app_lock_invalid_pin)) }) else null,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                error = !AppLockVerifier.verify(pin.toCharArray(), verifier)
                if (!error) {
                    unlocked = true
                    unlockedAt = System.currentTimeMillis()
                }
            },
            enabled = pin.length in 4..12,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.app_lock_unlock)) }
        if (biometricAvailable) {
            Button(
                onClick = {
                    BiometricUnlock.authenticate(context as Activity, {
                        unlocked = true
                        unlockedAt = System.currentTimeMillis()
                    }) { error = true }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.app_lock_biometric)) }
        }
    }
}
