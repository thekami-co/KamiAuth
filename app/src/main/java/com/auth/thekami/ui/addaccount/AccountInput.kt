package com.auth.thekami.ui.addaccount

import com.auth.thekami.R
import tech.thekami.kamiauth.otp.Base32

/** Validate the actual input. Never turn a bad paste into a different, valid setup. */
internal object AccountInput {
    fun keyError(value: String): Int? = when {
        value.isBlank() -> R.string.key_required
        value.length > 512 -> R.string.key_limit
        !Base32.isValidSecret(value) -> R.string.key_invalid
        else -> null
    }

    fun parameter(value: String, timed: Boolean): Long? {
        if (value.any { it !in '0'..'9' }) return null
        return value.toLongOrNull()?.takeIf { if (timed) it in 1L..86_400L else it >= 0L }
    }

    fun parseTags(text: String): List<String>? {
        val tags = linkedSetOf<String>()
        for (part in text.splitToSequence(',')) {
            val tag = part.trim()
            if (tag.isEmpty()) continue
            if (tag.length > 40) return null
            tags.add(tag)
            if (tags.size > 20) return null
        }
        return tags.toList()
    }
}
