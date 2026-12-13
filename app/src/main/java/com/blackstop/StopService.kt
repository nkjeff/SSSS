package com.blackstop

import android.os.RemoteException

class StopService : IStopService.Stub() {
    override fun stopPackage(packageName: String): Boolean {
        if (!packageName.matches(Regex("[A-Za-z0-9_.]+"))) return false

        return try {
            val process = Runtime.getRuntime().exec(
                arrayOf("sh", "-c", "am force-stop --user current $packageName")
            )
            val exitCode = process.waitFor()
            exitCode == 0
        } catch (_: Exception) {
            false
        }
    }

    @Throws(RemoteException::class)
    override fun destroy() {
        System.exit(0)
    }
}
