package com.auth.thekami.fileio

/** Read only the embedded PNG per export entry. Never render HTML or fetch its external images. */
internal object EnteHtmlExport {
    private val section = Regex("""<section\b[^<>]*>""", RegexOption.IGNORE_CASE)
    private val classes = Regex("""\sclass\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
    private fun cards(html: String) = section.findAll(html).filter { match ->
        classes.find(match.value)?.groupValues?.get(1)?.split(Regex("\\s+"))
            ?.any { it.equals("otp-entry-card", ignoreCase = true) } == true
    }
    private val cardEnd = Regex("""</section\s*>""", RegexOption.IGNORE_CASE)
    private val image = Regex("""<img\b[^<>]*?\ssrc\s*=\s*["']data:image/png;base64,([A-Za-z0-9+/=\s]+)["']""", RegexOption.IGNORE_CASE)

    fun recognizes(html: String): Boolean = html.removePrefix("\uFEFF").trimStart().startsWith('<') && cards(html).any()

    fun decode(html: String, readQr: (String) -> String?, parse: (String, String) -> ImportRow): DecodedAccounts {
        val cards = cards(html).take(MaxImportEntries + 1).toList()
        if (cards.size > MaxImportEntries) throw ImportFailure("Too many accounts in one import")
        val rows = cards.mapIndexed { index, card ->
            val source = "Entry ${index + 1}"
            val start = card.range.last + 1
            val limit = cards.getOrNull(index + 1)?.range?.first ?: html.length
            val block = html.substring(start, limit)
            val body = block.substring(0, cardEnd.find(block)?.range?.first ?: block.length)
            val uri = image.findAll(body).take(8).mapNotNull { match ->
                readQr(match.groupValues[1].filterNot(Char::isWhitespace))
            }.firstOrNull { it.startsWith("otpauth://", ignoreCase = true) }
            if (uri == null) ImportRow(source, null, null, "Missing or unreadable embedded QR code")
            else parse(source, uri)
        }
        return DecodedAccounts("Ente Auth HTML", rows)
    }
}
