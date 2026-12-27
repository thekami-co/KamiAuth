package com.auth.thekami.updates

private val releasePattern = Regex("""v?([0-9]{1,9})\.([0-9]{1,9})\.([0-9]{1,9})""")

internal fun newerRelease(installed: String, tag: String): Boolean {
    fun parts(value: String) = releasePattern.matchEntire(value)?.destructured?.toList()?.map(String::toInt)
    val current = parts(installed) ?: return false
    val available = parts(tag) ?: return false
    for (i in current.indices) if (current[i] != available[i]) return available[i] > current[i]
    return false
}

internal fun shouldCheck(now: Long, lastSuccess: Long, lastAttempt: Long): Boolean {
    fun elapsed(since: Long, interval: Long) = since <= 0 || now < since || now - since >= interval
    return elapsed(lastSuccess, 6 * 60 * 60_000L) && elapsed(lastAttempt, 15 * 60_000L)
}
