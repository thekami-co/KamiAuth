package com.auth.thekami.icons

import java.util.Locale

/** Only an explicitly entered domain or a local directory result may leave the device. */
internal class LogoDomains(rows: Sequence<String>) {
    private val sites = mutableMapOf<String, String>()
    private val names = mutableMapOf<String, String>()

    init {
        for (row in rows) {
            val fields = row.split('\t')
            val domain = normalize(fields.first()) ?: continue
            if (fields.size < 2) continue
            sites[domain] = domain
            sites.putIfAbsent(fields[1].lowercase(Locale.ROOT), domain)
            for (alias in fields.drop(2)) normalize(alias)?.let { sites.putIfAbsent(it, domain) }
            val key = key(fields[1])
            if (key.isNotEmpty() && names.putIfAbsent(key, domain)?.let { it != domain } == true) names[key] = ""
        }
        names.putAll(mapOf("openai" to "openai.com", "chatgpt" to "chatgpt.com", "twitter" to "x.com",
            "x" to "x.com", "steam" to "steampowered.com", "slack" to "slack.com", "zoom" to "zoom.us"))
    }

    fun match(issuer: String?): String? {
        val label = issuer?.trim()?.lowercase(Locale.ROOT)?.removePrefix("https://")?.removePrefix("http://")
            ?.trimEnd('/')?.removePrefix("www.") ?: return null
        sites[label]?.let { return it }
        if (label.isBlank() || label.any { it in "@/?#:=\\" }) return null
        names[key(label)]?.takeIf { it.isNotEmpty() }?.let { return it }
        if (normalize(label) == null) return null
        var parent = label.substringAfter('.', "")
        while ('.' in parent) {
            sites[parent]?.let { return it }
            parent = parent.substringAfter('.')
        }
        return null
    }

    companion object {
        private val host = Regex("(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}")
        private val reserved = setOf("localhost", "local", "internal", "invalid", "test", "example", "onion", "arpa", "lan", "home")
        private fun key(value: String) = value.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)
        fun normalize(value: String): String? = value.trim().lowercase(Locale.ROOT).removePrefix("www.")
            .takeIf { it.length <= 253 && host.matches(it) && it.substringAfterLast('.') !in reserved }
    }
}
