package com.blackstop

import android.app.Service
import android.content.Intent
import android.os.IBinder

class StopService : Service() {
    private val binder = object : IStopService.Stub() {
        override fun stopPackage(packageName: String): Boolean {
            if (!packageName.matches(Regex("[A-Za-z0-9_.]+"))) return false
            return try {
                val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", "am force-stop --user 0 $packageName"))
                process.waitFor() == 0
            } catch (_: Exception) {
                false
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder
}
