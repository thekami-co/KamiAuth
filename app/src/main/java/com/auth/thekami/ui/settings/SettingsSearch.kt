package com.auth.thekami.ui.settings

import android.os.Build
import android.view.KeyEvent
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.key.onPreInterceptKeyBeforeSoftKeyboard
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.contentDescription
import com.auth.thekami.navigation.LocalSearchClosed
import com.auth.thekami.navigation.SearchBarHeight
import com.auth.thekami.navigation.SearchBarGap
import com.auth.thekami.navigation.searchBarWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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

@OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun SettingsSearch(settings: AppSettings, close: () -> Unit, open: (SettingsPage, String?) -> Unit,
                           backup: (String?) -> Unit, about: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val list = rememberLazyListState()
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val index = remember(context, LocalConfiguration.current, settings.lockMethod, settings.pinBiometric) {
        settingsSearchIndex(context, settings.lockMethod, android.os.Build.VERSION.SDK_INT, settings.pinBiometric)
    }
    val results = remember(index, query) { index.searchFor(query) }
    fun changeQuery(value: String) {
        val next = value.take(128)
        if (query == next) return
        query = next
        list.requestScrollToItem(0)
    }
    LifecycleResumeEffect(Unit) {
        if (query.isEmpty()) { focus.requestFocus(); keyboard?.show() }
        onPauseOrDispose { keyboard?.hide() }
    }
    val dismiss by rememberUpdatedState { keyboard?.hide(); close() }
    val swipe = LocalPageSwipe.current { dismiss() }
    val closed = LocalSearchClosed.current
    // The IME normally consumes Back first. Only while Search is resumed and the
    // keyboard is visible, let one committed Back dismiss both together.
    if (Build.VERSION.SDK_INT >= 33 && WindowInsets.isImeVisible) {
        val view = LocalView.current
        LifecycleResumeEffect(view) {
            val dispatcher = view.findOnBackInvokedDispatcher()
            val callback = OnBackInvokedCallback { dismiss() }
            dispatcher?.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback)
            onPauseOrDispose { dispatcher?.unregisterOnBackInvokedCallback(callback) }
        }
    }
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val bottom = WindowInsets.navigationBars.getBottom(density)
    val top = WindowInsets.safeDrawing.getTop(density)
    val label = stringResource(R.string.search_settings)
    BoxWithConstraints(Modifier.fillMaxSize().then(swipe), contentAlignment = Alignment.TopCenter) {
        val barWidth = searchBarWidth(maxWidth, density.fontScale)
        val height = constraints.maxHeight.toFloat()
        Column(Modifier.safeDrawingPadding().imePadding().widthIn(max = PageWidth).fillMaxSize()
            .padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(12.dp))
            // Move the field with the top edge of the expanding bar, keeping text at native scale.
            Row(Modifier.fillMaxWidth().heightIn(min = SearchBarHeight).graphicsLayer {
                val p = closed()
                val inset = (size.width - barWidth.toPx()) / 2f + 18.dp.toPx()
                translationX = (if (rtl) -inset else inset) * p
                translationY = (height - bottom - SearchBarGap.toPx() - SearchBarHeight.toPx() / 2f -
                    top - 12.dp.toPx() - size.height / 2f) * p
            }, verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_search), null, Modifier.size(24.dp), tint = colors.onSurface)
                Spacer(Modifier.width(12.dp))
                BasicTextField(query, ::changeQuery,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).focusRequester(focus)
                        .onPreInterceptKeyBeforeSoftKeyboard { event ->
                            val key = event.nativeKeyEvent
                            if (key.keyCode != KeyEvent.KEYCODE_BACK) false else {
                                if (key.action == KeyEvent.ACTION_UP && !key.isCanceled) dismiss()
                                true
                            }
                        }
                        .semantics { contentDescription = label },
                    singleLine = true, cursorBrush = SolidColor(colors.primary),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    decorationBox = { input ->
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) Text(label, style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            input()
                        }
                    })
                if (query.isNotEmpty()) IconButton({
                    changeQuery("")
                    focus.requestFocus()
                    keyboard?.show()
                }) { Icon(painterResource(R.drawable.ic_x), stringResource(R.string.clear_search)) }
                else Spacer(Modifier.width(48.dp))
            }
            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.graphicsLayer {
                alpha = (1f - closed() * 3f).coerceIn(0f, 1f)
            })
            LazyColumn(Modifier.fillMaxWidth().weight(1f).scrollFeedback().graphicsLayer {
                alpha = (1f - closed() * 2.5f).coerceIn(0f, 1f)
                translationY = 12.dp.toPx() * closed()
            }, state = list, userScrollEnabled = list.canScrollBackward || list.canScrollForward,
                contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)) {
                if (query.isBlank()) {
                    item {
                        Text(stringResource(R.string.settings_suggestions),
                            Modifier.padding(vertical = 8.dp).semantics { heading() },
                            color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                        Suggestion(R.string.setting_method, R.drawable.ic_vault_shield) { open(SettingsPage.SECURITY, "lock") }
                        Suggestion(R.string.setting_theme, R.drawable.ic_vault_moon) { open(SettingsPage.APPEARANCE, "theme") }
                        Suggestion(R.string.backup_trash, R.drawable.ic_trash_line) { backup("trash") }
                    }
                } else if (results.isEmpty()) {
                    item {
                        Text(stringResource(R.string.no_settings), Modifier.padding(vertical = 12.dp),
                            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                    }
                } else {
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
private fun Suggestion(label: Int, icon: Int, action: () -> Unit) {
    val feedback = LocalTouch.current
    Row(Modifier.fillMaxWidth().clickable { feedback.tick(); action() }.heightIn(min = 56.dp)
        .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(18.dp))
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
}
