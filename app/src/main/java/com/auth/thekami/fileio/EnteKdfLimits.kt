package com.auth.thekami.fileio

internal object EnteKdfLimits {
    private const val MiB = 1024L * 1024L
    private const val MaxMemory = 1024L * MiB
    private const val MaxWork = 4L * MaxMemory
    private const val MaxOperations = 512L
    private const val Fallback = "Export TXT from Ente Auth, or use Ente’s official CLI on a computer you trust."
    const val DefaultBudget = 256L * MiB

    // Ente can halve memory and double operations at export time. Import must
    // use the exact stored pair; the same work product does not give the same key.
    fun validate(memory: Long, operations: Long) {
        if (memory < 8L * 1024 || memory % 1024 != 0L || operations < 1) {
            throw ImportFailure("Invalid Ente backup key derivation parameters")
        }
        if (memory > MaxMemory || operations > MaxOperations || operations > MaxWork / memory) {
            throw ImportFailure("This Ente backup exceeds the supported key derivation limits. $Fallback")
        }
    }

    // The native allocation needs RAM, not space in the managed Android heap.
    // This snapshot is advisory: other processes can consume memory afterwards.
    fun androidBudget(total: Long, available: Long, threshold: Long, lowMemory: Boolean,
                      lowRamDevice: Boolean, is64Bit: Boolean): Long {
        if (lowMemory || total <= 0 || available <= 0 || threshold < 0) return 0
        val reserve = maxOf(256L * MiB, threshold)
        val deviceCap = if (lowRamDevice || !is64Bit) DefaultBudget else MaxMemory
        return minOf(deviceCap, total / 4, (available - reserve).coerceAtLeast(0))
    }

    fun requireBudget(memory: Long, budget: Long) {
        if (memory > budget) {
            val needed = (memory + MiB - 1) / MiB
            throw ImportFailure("This Ente backup needs $needed MiB for password verification. Not enough memory is available for KamiAuth to try safely. $Fallback")
        }
    }

    fun allocationFailure(): Nothing = throw ImportFailure("This device could not allocate enough memory to unlock the Ente backup. $Fallback")
}
