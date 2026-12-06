package com.muzikgroup.music.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.muzikgroup.music.R
import com.muzikgroup.music.constants.AppLockEnabledKey
import com.muzikgroup.music.constants.AppLockVerifierKey
import com.muzikgroup.music.security.AppLockVerifier
import com.muzikgroup.music.utils.rememberPreference

@Composable
fun AppLockGate(content: @Composable () -> Unit) {
    val (enabled) = rememberPreference(AppLockEnabledKey, defaultValue = false)
    val (verifier) = rememberPreference(AppLockVerifierKey, defaultValue = "")
    if (!enabled || verifier.isBlank()) {
        content()
        return
    }

    var unlocked by remember { mutableStateOf(false) }
    if (unlocked) {
        content()
        return
    }

    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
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
            onClick = { error = !AppLockVerifier.verify(pin.toCharArray(), verifier); unlocked = !error },
            enabled = pin.length in 4..12,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.app_lock_unlock)) }
    }
}
