package com.auth.thekami.shortcuts

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.auth.thekami.MainActivity

abstract class VaultTile(private val action: String, private val requestCode: Int) : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.let { it.state = Tile.STATE_ACTIVE; it.updateTile() }
    }

    override fun onClick() {
        super.onClick()
        val launch = Runnable {
            val intent = Intent(this, MainActivity::class.java).setAction(action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, requestCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
        if (isLocked) unlockAndRun(launch) else launch.run()
    }
}

class AddAccountTile : VaultTile(MainActivity.ACTION_ADD, 1)
class ScanAccountTile : VaultTile(MainActivity.ACTION_SCAN, 2)
