package com.auth.thekami.ui.about

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.ui.components.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

private data class Notice(val title: String, val subtitle: String, val text: String)

private fun parseNotices(text: String): List<Notice> = text.split(Regex("(?m)^## "))
    .filter(String::isNotBlank).map { section ->
        val header = section.substringBefore('\n')
        Notice(header.substringBefore(" | "), header.substringAfter(" | ", ""),
            section.substringAfter('\n').trim().replace(Regex("(?m)^ +"), ""))
    }.sortedBy { it.title.lowercase() }

@Composable
internal fun CreditsScreen(back: () -> Unit) {
    val context = LocalContext.current
    val notices by produceState<List<Notice>?>(null, context) {
        value = withContext(Dispatchers.IO) {
            try {
                context.assets.open("third_party_notices.txt").bufferedReader().use { parseNotices(it.readText()) }
            } catch (_: IOException) { emptyList() }
        }
    }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val current = notices?.find { it.title == selected }
    val pages = rememberSaveableStateHolder()
    fun up() { if (selected == null) back() else selected = null }
    BackHandler(selected != null) { up() }
    if (current != null) {
        key(current.title) {
            VaultPage(current.title, ::up) {
                SelectionContainer {
                    Text(current.text, Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        return
    }
    pages.SaveableStateProvider("notices") {
        VaultPage(stringResource(R.string.credits_page), ::up) {
            val entries = notices
            when {
                entries == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                entries.isEmpty() -> Text(stringResource(R.string.credits_error), color = MaterialTheme.colorScheme.error)
                else -> PreferenceCard {
                    entries.forEachIndexed { index, notice ->
                        if (index > 0) PreferenceDivider()
                        PreferenceLink(notice.title, notice.subtitle) { selected = notice.title }
                    }
                }
            }
        }
    }
}
