package com.auth.thekami.fileio

internal object EnteKdfLimits {
    private const val MiB = 1024L * 1024L
    private const val MaxMemory = 1024L * MiB
    private const val MaxWork = 4L * MaxMemory
    private const val MaxOperations = 512L
    private const val Fallback = "Try the encrypted backup on a device with more RAM."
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

    // Only for the disposable KDF process. Android can reclaim cached processes
    // during allocation; availMem is a snapshot, not a per-process limit.
    fun workerBudget(total: Long, available: Long, threshold: Long, lowMemory: Boolean,
                      lowRamDevice: Boolean, is64Bit: Boolean): Long {
        if (lowMemory || total <= 0 || available <= threshold || threshold < 0) return 0
        val reserve = maxOf(256L * MiB, threshold)
        val headroom = (available - reserve).coerceAtLeast(0)
        if (lowRamDevice || !is64Bit || total < 3072L * MiB) {
            return minOf(DefaultBudget, total / 4, headroom)
        }
        // Permit one bounded attempt on 4 GB phones (often ~3.6 GiB usable).
        // Never start near the system's low-memory threshold or assume Android
        // can recover more than 512 MiB beyond the current available memory.
        if (headroom < 128L * MiB) return headroom
        return minOf(MaxMemory, total / 3, available.coerceAtMost(MaxMemory) + 512L * MiB)
    }

    fun requireBudget(memory: Long, budget: Long) {
        if (memory > budget) allocationFailure(memory)
    }

    fun allocationFailure(memory: Long): Nothing {
        val needed = (memory + MiB - 1) / MiB
        throw ImportFailure("This Ente backup needs $needed MiB of RAM. Close other apps and retry, or use a device with more RAM.")
    }
}
