package com.auth.thekami.fileio

import android.app.ActivityManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.IBinder
import android.os.Process
import android.os.RemoteException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Private process: only the native password derivation runs here, never vault access. */
class EnteKdfService : Service() {
    private val worker = object : IEnteKdf.Stub() {
        @Synchronized
        override fun derive(password: ByteArray, salt: ByteArray, memory: Long, operations: Long, key: ByteArray): Boolean {
            try {
                if (Binder.getCallingUid() != Process.myUid()) throw SecurityException()
                EnteKdfLimits.validate(memory, operations)
                val manager = getSystemService(ActivityManager::class.java) ?: return false
                val info = ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
                val budget = EnteKdfLimits.workerBudget(info.totalMem, info.availMem, info.threshold,
                    info.lowMemory, manager.isLowRamDevice, Process.is64Bit())
                if (memory > budget) return false
                return VendorBackup.deriveEnteKey(password, salt, memory, operations, key)
            } finally {
                password.fill(0)
            }
        }
    }

    override fun onBind(intent: Intent): IBinder = worker
}

internal suspend fun <T> withEnteWorker(context: Context, block: (EnteKdf) -> T): T = withContext(Dispatchers.IO) {
    val connected = CompletableDeferred<IEnteKdf?>()
    val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            connected.complete(IEnteKdf.Stub.asInterface(service))
        }
        override fun onServiceDisconnected(name: ComponentName) { connected.complete(null) }
        override fun onBindingDied(name: ComponentName) { connected.complete(null) }
        override fun onNullBinding(name: ComponentName) { connected.complete(null) }
    }
    val intent = Intent(context, EnteKdfService::class.java)
    val bound = context.bindService(intent, connection, Context.BIND_AUTO_CREATE or Context.BIND_NOT_FOREGROUND)
    try {
        val service = if (bound) withTimeoutOrNull(10_000L) { connected.await() } else null
        if (service == null) throw ImportFailure("Could not start Ente password verification. Try again.")
        block(EnteKdf { password, salt, memory, operations, key ->
            try {
                if (!service.derive(password, salt, memory, operations, key)) EnteKdfLimits.allocationFailure(memory)
            } catch (_: RemoteException) {
                // Android reclaimed the worker. Never retry automatically under memory pressure.
                EnteKdfLimits.allocationFailure(memory)
            }
        })
    } finally {
        context.unbindService(connection)
    }
}
