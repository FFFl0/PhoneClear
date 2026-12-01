package com.phoneclear.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.provider.Settings
import kotlinx.coroutines.delay

data class BoostResult(val appsStopped: Int, val freedBytes: Long)

object MemoryBooster {

    /**
     * Stops the BACKGROUND processes of user apps.
     * Android doesn't touch the active app, the launcher, or the keyboard: we explicitly exclude them,
     * so the phone doesn't feel "slower" afterward because of restarts.
     */
    suspend fun boost(context: Context): BoostResult {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val pm = context.packageManager
        val before = DeviceInfo.ram(context).free

        val excluded = buildSet {
            add(context.packageName)
            launcherPackage(pm)?.let(::add)
            keyboardPackage(context)?.let(::add)
        }

        @Suppress("DEPRECATION")
        val apps = pm.getInstalledApplications(0).filter { info ->
            info.flags and ApplicationInfo.FLAG_SYSTEM == 0 &&
                info.flags and ApplicationInfo.FLAG_PERSISTENT == 0 &&
                info.packageName !in excluded
        }

        var stopped = 0
        for (app in apps) {
            try {
                am.killBackgroundProcesses(app.packageName)
                stopped++
            } catch (_: SecurityException) {
            }
        }

        delay(1500) // Give the system time to reclaim memory
        val after = DeviceInfo.ram(context).free
        return BoostResult(stopped, (after - before).coerceAtLeast(0))
    }

    private fun launcherPackage(pm: PackageManager): String? {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        @Suppress("DEPRECATION")
        return pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    }

    private fun keyboardPackage(context: Context): String? =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')
}
