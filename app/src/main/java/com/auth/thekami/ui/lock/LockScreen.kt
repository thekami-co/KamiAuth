package com.auth.thekami.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.auth.thekami.settings.LockMethod

@Composable
fun LockScreen(method: LockMethod, available: Set<LockMethod>, busy: Boolean, error: String?,
               onSystem: (LockMethod) -> Unit, onPassword: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("KamiAuth is locked", style = MaterialTheme.typography.headlineSmall)
        if (method == LockMethod.PASSWORD) {
            OutlinedTextField(password, { if (it.length <= 256) password = it }, label = { Text("App password") },
                singleLine = true, visualTransformation = PasswordVisualTransformation())
            Button({ onPassword(password); password = "" }, enabled = !busy && password.isNotBlank()) {
                Text(if (busy) "Checking…" else "Unlock")
            }
            Text("A forgotten app password cannot be reset. A separate encrypted backup can be restored with its own password.")
        } else {
            val choices = when {
                method in available -> listOf(method)
                method == LockMethod.SYSTEM -> listOf(LockMethod.BIOMETRIC, LockMethod.DEVICE).filter { it in available }
                else -> emptyList()
            }
            choices.forEach { Button({ onSystem(it) }, enabled = !busy) { Text(it.label) } }
            if (choices.isEmpty()) Text("The configured method is unavailable. Restore its enrollment in Android settings; the vault remains locked.")
        }
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
    }
}
