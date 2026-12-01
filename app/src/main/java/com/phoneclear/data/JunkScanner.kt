package com.phoneclear.data

import android.content.Context
import android.os.Build
import android.os.Environment
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import java.io.File

enum class JunkCategory(
    val title: String,
    val description: String,
    val selectedByDefault: Boolean,
) {
    APP_CACHE(
        "Кэш приложений",
        "Временные данные, которые приложения создадут заново при необходимости",
        true
    ),
    THUMBNAILS(
        "Миниатюры галереи",
        "Папки .thumbnails: превью фото, галерея пересоздаст их сама",
        true
    ),
    TEMP(
        "Временные файлы и логи",
        "Файлы .tmp, .temp, .log и прочий мусор",
        true
    ),
    APK(
        "Установочные APK-файлы",
        "Файлы установки приложений: после установки они не нужны",
        false
    ),
    EMPTY_DIRS(
        "Пустые папки",
        "Папки без файлов, оставшиеся после удалённых приложений",
        true
    ),
}

/**
 * One item found during the scan.
 * [clearContentsOnly]: delete only the folder's contents and keep the folder itself (used for caches).
 */
data class JunkItem(
    val file: File,
    val size: Long,
    val category: JunkCategory,
    val clearContentsOnly: Boolean = false,
    val label: String = file.name,
) {
    val path: String get() = file.absolutePath
}

data class ScanProgress(val currentPath: String, val filesScanned: Int, val foundBytes: Long)

object JunkScanner {

    private val TEMP_EXTENSIONS = setOf("tmp", "temp", "log", "dmp", "chk")
    private val TEMP_NAMES = setOf("thumbs.db", ".ds_store", "desktop.ini")

    /** System folders that must stay even when empty. */
    private val PROTECTED_DIRS = setOf(
        "android", "dcim", "download", "downloads", "pictures", "music", "movies", "documents",
        "alarms", "notifications", "podcasts", "ringtones", "audiobooks", "recordings", "screenshots"
    )

    private const val MAX_DEPTH = 12

    suspend fun scan(
        context: Context,
        hasStorage: Boolean,
        onProgress: (ScanProgress) -> Unit,
    ): List<JunkItem> {
        val result = ArrayList<JunkItem>()
        var scanned = 0
        var found = 0L

        fun add(item: JunkItem) {
            if (item.size <= 0 && item.category != JunkCategory.EMPTY_DIRS) return
            result += item
            found += item.size
        }

        // 1. The app's own cache: always accessible
        context.cacheDir?.let { add(JunkItem(it, dirSize(it), JunkCategory.APP_CACHE, true, "PhoneClear (внутренний)")) }
        context.externalCacheDir?.let { add(JunkItem(it, dirSize(it), JunkCategory.APP_CACHE, true, "PhoneClear (внешний)")) }

        if (!hasStorage) return result

        val root = Environment.getExternalStorageDirectory()
        val androidDir = File(root, "Android")

        // 2. Other apps' caches in Android/data (accessible only up to Android 10)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
            val dataDir = File(androidDir, "data")
            dataDir.listFiles()?.forEach { appDir ->
                currentCoroutineContext().ensureActive()
                if (appDir.name == context.packageName) return@forEach
                val cache = File(appDir, "cache")
                if (cache.isDirectory) {
                    val size = dirSize(cache)
                    if (size > 0) add(JunkItem(cache, size, JunkCategory.APP_CACHE, true, appDir.name))
                }
                onProgress(ScanProgress(cache.path, ++scanned, found))
            }
        }

        // 3. Walk the shared storage (skipping Android/: other apps' data lives there)
        val emptyDirCandidates = ArrayList<File>()
        val thumbnailDirs = ArrayList<File>()
        root.walkTopDown()
            .maxDepth(MAX_DEPTH)
            .onEnter { dir ->
                when {
                    dir == androidDir -> false
                    dir.name.equals(".thumbnails", ignoreCase = true) -> {
                        thumbnailDirs += dir // counted as a whole, no need to descend
                        false
                    }
                    else -> true
                }
            }
            .forEach { f ->
                currentCoroutineContext().ensureActive()
                scanned++
                if (scanned % 200 == 0) onProgress(ScanProgress(f.path, scanned, found))

                if (f.isDirectory) {
                    val isProtected = f == root ||
                        (f.parentFile == root && f.name.lowercase() in PROTECTED_DIRS)
                    if (!isProtected && f.list()?.isEmpty() == true) emptyDirCandidates += f
                    return@forEach
                }

                val name = f.name.lowercase()
                val ext = name.substringAfterLast('.', "")
                when {
                    ext == "apk" -> add(JunkItem(f, f.length(), JunkCategory.APK))
                    ext in TEMP_EXTENSIONS || name in TEMP_NAMES || name.endsWith("~") ->
                        add(JunkItem(f, f.length(), JunkCategory.TEMP))
                }
            }

        thumbnailDirs.forEach { dir ->
            val label = (dir.parentFile?.name ?: "") + "/.thumbnails"
            add(JunkItem(dir, dirSize(dir), JunkCategory.THUMBNAILS, true, label))
        }
        emptyDirCandidates.forEach { dir ->
            add(JunkItem(dir, 0, JunkCategory.EMPTY_DIRS, label = dir.path.removePrefix(root.path)))
        }

        onProgress(ScanProgress("", scanned, found))
        return result
    }

    /** Finds files larger than [minSize], biggest first. */
    suspend fun findLargeFiles(minSize: Long, onProgress: (ScanProgress) -> Unit): List<JunkItem> {
        val root = Environment.getExternalStorageDirectory()
        val androidDir = File(root, "Android")
        val result = ArrayList<JunkItem>()
        var scanned = 0
        var found = 0L
        root.walkTopDown()
            .maxDepth(MAX_DEPTH)
            .onEnter { it != androidDir }
            .forEach { f ->
                currentCoroutineContext().ensureActive()
                scanned++
                if (scanned % 200 == 0) onProgress(ScanProgress(f.path, scanned, found))
                if (f.isFile) {
                    val len = f.length()
                    if (len >= minSize) {
                        result += JunkItem(f, len, JunkCategory.TEMP, label = f.path.removePrefix(root.path))
                        found += len
                    }
                }
            }
        onProgress(ScanProgress("", scanned, found))
        return result.sortedByDescending { it.size }
    }

    /** Deletes the items. Returns the number of bytes freed. */
    suspend fun delete(items: Collection<JunkItem>): Long {
        var freed = 0L
        for (item in items) {
            currentCoroutineContext().ensureActive()
            val f = item.file
            if (!f.exists()) continue
            if (item.clearContentsOnly && f.isDirectory) {
                f.listFiles()?.forEach { child ->
                    val s = if (child.isDirectory) dirSize(child) else child.length()
                    if (child.deleteRecursively()) freed += s
                }
            } else if (f.isDirectory) {
                if (f.deleteRecursively()) freed += item.size
            } else {
                if (f.delete()) freed += item.size
            }
        }
        return freed
    }

    /**
     * Android 5–7: asks the system to free space by clearing ALL apps' caches.
     * Starting with Android 8, ordinary apps can't do this anymore. In that case the method just returns 0.
     */
    suspend fun clearSystemCachesLegacy(context: Context): Long {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) return 0
        return try {
            val before = DeviceInfo.storage().free
            val pm = context.packageManager
            val observerClass = Class.forName("android.content.pm.IPackageDataObserver")
            val method = pm.javaClass.getMethod(
                "freeStorageAndNotify",
                Long::class.javaPrimitiveType,
                observerClass
            )
            method.invoke(pm, Long.MAX_VALUE, null)
            delay(2000) // The system clears caches asynchronously
            (DeviceInfo.storage().free - before).coerceAtLeast(0)
        } catch (_: Throwable) {
            0
        }
    }

    fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0
        if (dir.isFile) return dir.length()
        var total = 0L
        dir.walkTopDown().maxDepth(MAX_DEPTH).forEach { if (it.isFile) total += it.length() }
        return total
    }
}
