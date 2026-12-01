package com.phoneclear.data

import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings
import java.util.concurrent.TimeUnit

data class AppEntry(
    val packageName: String,
    val label: String,
    /** Time of last use, or 0 if the app wasn't used in the past year. */
    val lastUsed: Long,
    val installedAt: Long,
    val appBytes: Long,
    val dataBytes: Long,
    val cacheBytes: Long,
    val isSystem: Boolean,
) {
    val totalBytes: Long get() = appBytes + dataBytes + cacheBytes

    /** How many days since last use (if never used: since installation). */
    fun idleDays(now: Long = System.currentTimeMillis()): Long {
        val ref = if (lastUsed > 0) lastUsed else installedAt
        return TimeUnit.MILLISECONDS.toDays(now - ref).coerceAtLeast(0)
    }
}

object AppsRepository {

    fun loadApps(context: Context, includeSystem: Boolean): List<AppEntry> {
        val pm = context.packageManager
        val now = System.currentTimeMillis()
        val hasUsage = Permissions.hasUsageAccess(context)

        val lastUsed: Map<String, Long> = if (hasUsage) {
            val usm = context.getSystemService("usagestats") as? UsageStatsManager
            usm?.queryAndAggregateUsageStats(now - TimeUnit.DAYS.toMillis(365), now)
                ?.mapValues { it.value.lastTimeUsed }.orEmpty()
        } else emptyMap()

        val storageStats = if (hasUsage && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
        } else null

        @Suppress("DEPRECATION")
        val installed = pm.getInstalledApplications(0)
        return installed.mapNotNull { info ->
            val isSystem = info.flags and ApplicationInfo.FLAG_SYSTEM != 0 &&
                info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP == 0
            if (isSystem && !includeSystem) return@mapNotNull null
            if (info.packageName == context.packageName) return@mapNotNull null
            // Only apps that can be launched: hide system services
            if (pm.getLaunchIntentForPackage(info.packageName) == null && isSystem) return@mapNotNull null

            var appB = 0L
            var dataB = 0L
            var cacheB = 0L
            if (storageStats != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    val s = storageStats.queryStatsForPackage(
                        StorageManager.UUID_DEFAULT, info.packageName, Process.myUserHandle()
                    )
                    appB = s.appBytes
                    cacheB = s.cacheBytes
                    dataB = (s.dataBytes - s.cacheBytes).coerceAtLeast(0)
                } catch (_: Exception) {
                }
            }
            if (appB == 0L) appB = info.sourceDir?.let { java.io.File(it).length() } ?: 0L

            val installedAt = try {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(info.packageName, 0).firstInstallTime
            } catch (_: Exception) {
                0L
            }

            AppEntry(
                packageName = info.packageName,
                label = info.loadLabel(pm).toString(),
                lastUsed = lastUsed[info.packageName]?.takeIf { it > 0 } ?: 0L,
                installedAt = installedAt,
                appBytes = appB,
                dataBytes = dataB,
                cacheBytes = cacheB,
                isSystem = isSystem,
            )
        }
    }

    fun uninstallIntent(pkg: String): Intent =
        Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))

    fun detailsIntent(pkg: String): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
}
