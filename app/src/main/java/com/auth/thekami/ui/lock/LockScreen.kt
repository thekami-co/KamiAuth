package com.auth.thekami.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.*
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.settings.LockMethod

@Composable
fun LockScreen(method: LockMethod, available: Set<LockMethod>, busy: Boolean, error: String?,
               onSystem: (LockMethod) -> Unit, onPassword: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    LifecycleStartEffect(Unit) { onStopOrDispose { password = "" } }
    fun submit() {
        if (busy || password.isBlank() || password.length > 256) return
        onPassword(password)
        password = ""
    }
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 408.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally) {
            LockBadge()
            Text(stringResource(R.string.app_locked), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            val showError = error != null && !busy && password.isEmpty()
            Text(if (showError) error.orEmpty() else stringResource(R.string.unlock_hint),
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, minLines = 2,
                color = if (showError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { if (showError) liveRegion = LiveRegionMode.Polite })
            if (method == LockMethod.PASSWORD) {
                OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), enabled = !busy,
                    label = { Text(stringResource(R.string.app_password_label)) }, isError = password.length > 256,
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }))
                if (password.length > 256) Text(stringResource(R.string.password_max), color = MaterialTheme.colorScheme.error)
                Button(::submit, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy && password.isNotBlank() && password.length <= 256) {
                    Text(if (busy) stringResource(R.string.checking_password) else stringResource(R.string.unlock_action))
                }
                Text(stringResource(R.string.password_recovery), style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val choices = when {
                    method in available -> listOf(method)
                    method == LockMethod.SYSTEM -> listOf(LockMethod.BIOMETRIC, LockMethod.DEVICE).filter { it in available }
                    else -> emptyList()
                }
                choices.forEach { Button({ onSystem(it) }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy) { Text(it.label) } }
                if (choices.isEmpty()) Text(stringResource(R.string.auth_unavailable))
            }
        }
    }
}
