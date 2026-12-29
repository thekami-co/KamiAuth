package com.auth.thekami.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.navigation.LocalPageSwipe
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.auth.thekami.settings.AppSettings
import com.auth.thekami.ui.components.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsSearch(settings: AppSettings, close: () -> Unit, open: (SettingsPage, String?) -> Unit,
                           backup: (String?) -> Unit, about: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val list = key(query) { rememberLazyListState() }
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val index = remember(context, LocalConfiguration.current, settings.lockMethod) {
        settingsSearchIndex(context, settings.lockMethod, android.os.Build.VERSION.SDK_INT)
    }
    val results = remember(index, query) { index.searchFor(query) }
    LifecycleResumeEffect(Unit) {
        if (query.isEmpty()) { focus.requestFocus(); keyboard?.show() }
        onPauseOrDispose { keyboard?.hide() }
    }
    val swipe = LocalPageSwipe.current(close)
    Box(Modifier.fillMaxSize().then(swipe).safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = PageWidth).fillMaxSize().padding(horizontal = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ keyboard?.hide(); close() }) {
                    Icon(painterResource(R.drawable.ic_arrow_left), stringResource(R.string.back_action))
                }
                Spacer(Modifier.width(4.dp))
                OutlinedTextField(query, { query = it.take(128) },
                    Modifier.weight(1f).heightIn(min = 68.dp).focusRequester(focus),
                    singleLine = true, shape = CircleShape, textStyle = MaterialTheme.typography.titleLarge,
                    placeholder = { Text(stringResource(R.string.search_settings_hint), style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = {
                        IconButton({
                            if (query.isNotEmpty()) query = ""
                            focus.requestFocus()
                            keyboard?.show()
                        }) {
                            Icon(painterResource(if (query.isEmpty()) R.drawable.ic_search else R.drawable.ic_x),
                                stringResource(if (query.isEmpty()) R.string.search_settings else R.string.clear_search))
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surfaceContainerHigh, unfocusedContainerColor = colors.surfaceContainerHigh,
                        focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                        focusedLeadingIconColor = colors.onSurfaceVariant, focusedTrailingIconColor = colors.onSurfaceVariant))
            }

            LazyColumn(Modifier.fillMaxWidth().weight(1f).scrollFeedback(), state = list,
                contentPadding = PaddingValues(start = 6.dp, end = 6.dp, bottom = 28.dp)) {
                if (query.isBlank()) {
                    item {
                        SearchHeading(R.string.settings_suggestions)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Suggestion(R.string.setting_method) { open(SettingsPage.SECURITY, "lock") }
                            Suggestion(R.string.setting_theme) { open(SettingsPage.APPEARANCE, "theme") }
                            Suggestion(R.string.backup_trash) { backup("trash") }
                        }
                        SearchHeading(R.string.quick_access)
                    }
                    item {
                        PreferenceCard {
                            Shortcut(R.string.title_security, R.string.security_summary, R.drawable.ic_vault_shield) {
                                open(SettingsPage.SECURITY, null)
                            }
                            PreferenceDivider()
                            Shortcut(R.string.appearance_title, R.string.appearance_summary, R.drawable.ic_nav_palette) {
                                open(SettingsPage.APPEARANCE, null)
                            }
                            PreferenceDivider()
                            Shortcut(R.string.title_data_backup, R.string.data_summary, R.drawable.ic_nav_storage) { backup(null) }
                            PreferenceDivider()
                            Shortcut(R.string.general_title, R.string.general_summary, R.drawable.ic_sliders_horizontal) {
                                open(SettingsPage.GENERAL, null)
                            }
                        }
                    }
                } else if (results.isEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(top = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(painterResource(R.drawable.ic_search), null, Modifier.size(36.dp), tint = colors.onSurfaceVariant)
                            Text(stringResource(R.string.no_settings), Modifier.padding(vertical = 12.dp),
                                style = MaterialTheme.typography.titleMedium)
                            TextButton({ query = "" }) { Text(stringResource(R.string.clear_search)) }
                        }
                    }
                } else {
                    item { SearchHeading(R.string.settings_results) }
                    items(results, key = { it.id }) { hit ->
                        PreferenceLink(hit.title, hit.section.takeUnless { it == hit.title }, icon = {
                            Icon(painterResource(hit.icon), null)
                        }) {
                            keyboard?.hide()
                            when {
                                hit.page != null -> open(hit.page, hit.id)
                                hit.id == "about" -> about()
                                else -> backup(hit.id)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchHeading(label: Int) {
    Text(stringResource(label), Modifier.padding(start = 4.dp, top = 16.dp, bottom = 12.dp).semantics { heading() },
        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Shortcut(label: Int, hint: Int, icon: Int, action: () -> Unit) {
    PreferenceLink(stringResource(label), stringResource(hint), icon = {
        Icon(painterResource(icon), null)
    }, onOpen = action)
}

@Composable
private fun Suggestion(label: Int, action: () -> Unit) {
    val feedback = LocalTouch.current
    TextButton(onClick = { feedback.tick(); action() }, shape = CircleShape,
        modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        colors = ButtonDefaults.textButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
    }
}
