package com.auth.thekami.settings

/** Milliseconds since boot, including time asleep. Wall time is only for migrating old deadlines. */
internal object PinRetry {
    fun delayMillis(failures: Int): Long = when {
        failures < 3 -> 0L
        failures < 5 -> 5_000L
        failures < 7 -> 30_000L
        failures < 9 -> 60_000L
        else -> 300_000L
    }

    fun deadline(failures: Int, savedBoot: Int?, boot: Int, until: Long?, elapsed: Long,
                 legacyUntil: Long?, wall: Long): Long {
        val limit = delayMillis(failures)
        if (limit == 0L || until == 0L) return 0L
        if (until == null) return elapsed + ((legacyUntil ?: 0L) - wall).coerceIn(0L, limit)
        // A deadline on another boot has no meaning here. Count this boot's uptime toward the wait.
        if (savedBoot != boot || until > elapsed + limit) return limit
        return until
    }

    fun secondsLeft(until: Long, elapsed: Long) = ((until - elapsed).coerceAtLeast(0L) + 999L) / 1000L
}
