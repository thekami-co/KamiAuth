package com.auth.thekami.icons

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.auth.thekami.R
import com.auth.thekami.ui.components.IssuerBrand
import com.auth.thekami.ui.components.PreferenceLink
import com.auth.thekami.ui.components.VaultSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
private fun Brand(brand: IssuerBrand, size: Dp) {
    Icon(painterResource(brand.drawable), null, Modifier.size(size),
        tint = if (brand.useOriginalColor) Color.Unspecified else MaterialTheme.colorScheme.onSurface)
}

@Composable
internal fun AccountIcon(id: String, issuer: String?, name: String, size: Dp,
                         vm: IconViewModel = hiltViewModel(), fallback: @Composable () -> Unit) {
    val index by vm.repository.index.collectAsStateWithLifecycle()
    key(id, issuer, name, index.revision) {
        val resolved by produceState<ResolvedIcon?>(null) {
            value = try { vm.repository.resolve(index, id, issuer, name) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { null }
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
        }, enabled = !busy) {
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

private data class Pick(val title: String, val source: String, val choice: IconChoice)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChooseAccountIcon(id: String, vm: IconViewModel = hiltViewModel()) {
    var open by rememberSaveable(id) { mutableStateOf(false) }
    val index by vm.repository.index.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    fun select(choice: IconChoice?) = vm.perform { vm.repository.select(id, choice); open = false }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) select(IconChoice.Gallery(uri))
    }
    val label = stringResource(R.string.choose_account_icon)
    TextButton({ open = true }) { Text(label) }
    if (!open) return
    val builtIn = stringResource(R.string.built_in_icons)
    val options by produceState<List<Pick>>(emptyList(), index, builtIn) {
        value = withContext(Dispatchers.Default) {
            buildList {
                IssuerBrand.entries.forEach { add(Pick(it.name, builtIn, IconChoice.BuiltIn(it))) }
                index.packs.forEach { pack -> pack.definition.icons.forEachIndexed { i, icon ->
                    add(Pick(icon.name, "${pack.definition.name} · ${icon.category}", IconChoice.Pack(pack.image(i))))
                } }
            }
        }
    }
    var query by remember { mutableStateOf("") }
    val matches by produceState<List<Pick>>(emptyList(), options, query) {
        val term = query.trim()
        val source = options
        value = if (term.isEmpty()) source else withContext(Dispatchers.Default) {
            source.filter { it.title.contains(term, true) || it.source.contains(term, true) }
        }
    }
    ModalBottomSheet(onDismissRequest = { open = false; vm.clearError() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(Modifier.fillMaxWidth().imePadding(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            item {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.search_icons)) })
                PreferenceLink(stringResource(R.string.automatic_icon), enabled = !busy) { select(null) }
                PreferenceLink(stringResource(R.string.choose_gallery), enabled = !busy) {
                    try { gallery.launch("image/*") }
                    catch (_: android.content.ActivityNotFoundException) { vm.pickerUnavailable() }
                    catch (_: SecurityException) { vm.pickerUnavailable() }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (matches.isEmpty() && options.isNotEmpty()) Text(stringResource(R.string.no_icons))
            }
            items(matches) { item ->
                ListItem(headlineContent = { Text(item.title) }, supportingContent = { Text(item.source) },
                    modifier = Modifier.clickable(enabled = !busy) { select(item.choice) },
                    leadingContent = {
                        when (val choice = item.choice) {
                            is IconChoice.BuiltIn -> Brand(choice.brand, 32.dp)
                            is IconChoice.Pack -> Preview(choice.file, vm)
                            is IconChoice.Gallery -> Unit
                        }
                    })
            }
        }
    }
}

@Composable
private fun Preview(file: File, vm: IconViewModel) {
    key(file) {
        val bitmap by produceState<android.graphics.Bitmap?>(null) { value = vm.repository.preview(file) }
        Box(Modifier.size(32.dp)) { bitmap?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) } }
    }
}
