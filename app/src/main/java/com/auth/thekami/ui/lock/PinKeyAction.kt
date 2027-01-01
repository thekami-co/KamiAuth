package com.auth.thekami.ui.lock

/** Display and input share a single mapping, including the leading-zero case. */
internal enum class PinKeyAction(val digit: String = "") {
    ONE("1"), TWO("2"), THREE("3"),
    FOUR("4"), FIVE("5"), SIX("6"),
    SEVEN("7"), EIGHT("8"), NINE("9"),
    BIOMETRIC, ZERO("0"), DELETE;

    fun applyTo(input: String): String = when (this) {
        DELETE -> input.dropLast(1)
        BIOMETRIC -> input
        else -> input + digit
    }
}
