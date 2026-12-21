package com.auth.thekami.fileio

/** Read only the embedded PNG per export entry. Never render HTML or fetch its external images. */
internal object EnteHtmlExport {
    private val cardStart = Regex("""<section\s+class=["']otp-entry-card["'][^>]*>""", RegexOption.IGNORE_CASE)
    private val cardEnd = Regex("""</section\s*>""", RegexOption.IGNORE_CASE)
    private val image = Regex("""<img\s+[^>]*?\bsrc\s*=\s*["']data:image/png;base64,([A-Za-z0-9+/=]+)["']""", RegexOption.IGNORE_CASE)

    fun recognizes(html: String): Boolean = cardStart.containsMatchIn(html)

    fun decode(html: String, readQr: (String) -> String?, parse: (String, String) -> ImportRow): DecodedAccounts {
        val cards = cardStart.findAll(html).take(MaxImportEntries + 1).toList()
        if (cards.size > MaxImportEntries) throw ImportFailure("Too many accounts in one import")
        val rows = cards.mapIndexed { index, card ->
            val source = "Entry ${index + 1}"
            val start = card.range.last + 1
            val limit = cards.getOrNull(index + 1)?.range?.first ?: html.length
            val end = cardEnd.find(html, start)?.range?.first?.takeIf { it < limit } ?: limit
            val encoded = image.find(html.substring(start, end))?.groupValues?.get(1)
            val uri = encoded?.let(readQr)
            if (uri == null) ImportRow(source, null, null, "Missing or unreadable embedded QR code")
            else parse(source, uri)
        }
        return DecodedAccounts("Ente Auth HTML", rows)
    }
}
