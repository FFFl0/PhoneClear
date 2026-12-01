package com.phoneclear.data

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs

data class Usage(val total: Long, val free: Long) {
    val used: Long get() = (total - free).coerceAtLeast(0)
    val fraction: Float get() = if (total > 0) used.toFloat() / total else 0f
}

object DeviceInfo {

    fun storage(): Usage {
        val stat = StatFs(Environment.getDataDirectory().path)
        return Usage(stat.blockCountLong * stat.blockSizeLong, stat.availableBlocksLong * stat.blockSizeLong)
    }

    fun ram(context: Context): Usage {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return Usage(info.totalMem, info.availMem)
    }

    fun isLowRamDevice(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return am.isLowRamDevice
    }
}
