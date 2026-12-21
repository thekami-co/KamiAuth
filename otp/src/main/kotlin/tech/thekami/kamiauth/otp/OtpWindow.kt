package tech.thekami.kamiauth.otp

/** Both codes and the timer are calculated from the same sampled wall-clock window. */
data class OtpWindow(val index: Long, val nextTimestamp: Long, val secondsRemaining: Long) {
    companion object {
        fun at(timestamp: Long, period: Long): OtpWindow? {
            if (timestamp < 0 || period <= 0) return null
            val remaining = period - timestamp % period
            if (timestamp > Long.MAX_VALUE - remaining) return null
            return OtpWindow(timestamp / period, timestamp + remaining, remaining)
        }
    }
}
