package com.auth.thekami.ui.settings

private val separators = Regex("[\\s_/–—-]+")
private fun String.normalized() = lowercase().replace(separators, " ").trim()

/** Built once per settings index. A keystroke only normalizes the new query. */
internal class SearchTerms(title: String, other: String) {
    val label = title.normalized()
    val all = "$label ${other.normalized()}"
    val tokens = all.split(' ')
}

internal fun <T> List<T>.rankedMatches(query: String, terms: (T) -> SearchTerms): List<T> {
    val phrase = query.normalized()
    if (phrase.isEmpty()) return emptyList()
    val words = phrase.split(' ')
    val buckets = List(5) { mutableListOf<T>() }
    for (entry in this) {
        val item = terms(entry)
        val rank = when {
            item.label == phrase -> 0
            item.label.startsWith(phrase) -> 1
            words.all { it in item.label } -> 2
            words.all { word -> item.tokens.any { it.startsWith(word) } } -> 3
            words.all { it in item.all } -> 4
            else -> continue
        }
        buckets[rank].add(entry)
    }
    return buckets.flatten()
}
