package com.auth.thekami.icons

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import com.auth.thekami.R
import com.auth.thekami.ui.components.IssuerBrand
import com.auth.thekami.ui.components.PreferenceLink
import com.auth.thekami.ui.components.VaultSheet
import kotlinx.coroutines.CancellationException

@Composable
private fun Brand(brand: IssuerBrand, size: Dp) {
    Icon(painterResource(brand.drawable), null, Modifier.size(size),
        tint = if (brand.useOriginalColor) Color.Unspecified else MaterialTheme.colorScheme.onSurface)
}

@Composable
internal fun AccountIcon(id: String, issuer: String?, name: String, size: Dp, domain: String,
                         vm: IconViewModel = hiltViewModel(), fallback: @Composable () -> Unit) {
    val index by vm.repository.index.collectAsStateWithLifecycle()
    key(id, issuer, name, domain, index.revision) {
        val owner = LocalLifecycleOwner.current
        val resolved by produceState<ResolvedIcon?>(null, owner) {
            if (index.revision == 0L) return@produceState
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                try {
                    var backoff = 60_000L
                    while (true) {
                        value = vm.repository.resolve(index, id, issuer, name, domain)
                        val retry = vm.repository.nextRetry(issuer, domain) ?: break
                        delay(maxOf(backoff, retry - android.os.SystemClock.elapsedRealtime()))
                        backoff = (backoff * 2).coerceAtMost(900_000L)
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { value = null }
            }
        }
        val icon = resolved
        when {
            icon?.bitmap != null -> Image(icon.bitmap.asImageBitmap(), null, Modifier.size(size))
            icon?.brand != null -> Brand(icon.brand, size)
            else -> fallback()
        }
    }
}

@Composable
internal fun IconPackPreference(vm: IconViewModel = hiltViewModel()) {
    var open by rememberSaveable { mutableStateOf(false) }
    val index by vm.repository.index.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.perform { vm.repository.changePack(uri) }
    }
    val title = stringResource(R.string.icon_packs)
    PreferenceLink(title) { open = true }
    if (open) VaultSheet(title, { open = false; vm.clearError() }) {
        Button({
            try { picker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }
            catch (_: android.content.ActivityNotFoundException) { vm.pickerUnavailable() }
            catch (_: SecurityException) { vm.pickerUnavailable() }
        }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy) {
            Text(stringResource(R.string.import_icon_pack))
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        index.packs.forEach { pack ->
            ListItem(headlineContent = { Text(pack.definition.name) }, supportingContent = { Text("v${pack.definition.version}") },
                trailingContent = { TextButton({ vm.perform { vm.repository.changePack(null, pack.definition.id) } }, enabled = !busy) {
                    Text(stringResource(R.string.remove_pack))
                } })
        }
    }
}
