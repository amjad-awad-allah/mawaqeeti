package com.amjad.mawaqeeti.util

import android.app.ActivityManager
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration

object DeviceUtils {

    private const val WEAK_BELOW_BYTES = 1_600L * 1024 * 1024

    /** Many TVs and boxes have 1 to 1.5 GB of memory. A full animated background makes them slow. */
    fun isWeak(context: Context): Boolean {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
        return manager.isLowRamDevice || memory.totalMem in 1 until WEAK_BELOW_BYTES
    }

    /**
     * Some TV boxes do not report the television UI mode, so the features count too.
     * A few report nothing at all. Use DataStoreManager.tvMode, which the user can set.
     */
    @Suppress("DEPRECATION")
    fun isTv(context: Context): Boolean {
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
        val packages = context.packageManager
        return uiMode.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            packages.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            packages.hasSystemFeature(PackageManager.FEATURE_TELEVISION)
    }
}
