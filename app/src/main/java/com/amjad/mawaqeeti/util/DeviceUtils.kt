package com.amjad.mawaqeeti.util

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration

object DeviceUtils {

    private const val WEAK_BELOW_BYTES = 1_600L * 1024 * 1024

    /** com.android.tv.frameworkpackagestubs on TVs, without "tv" on other devices. */
    private const val PLACEHOLDER_PACKAGE = ".frameworkpackagestubs"

    /**
     * True on phones and tablets, which get the touch layout. Everything else is treated as a TV: some
     * boxes do not say that they are one, or claim to have a touchscreen, but they are never held in a
     * hand, so they have neither a phone part nor a motion sensor.
     */
    fun isPhone(context: Context): Boolean {
        val packages = context.packageManager
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        val isTv = uiMode == Configuration.UI_MODE_TYPE_TELEVISION ||
            packages.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        return !isTv && packages.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) &&
            (packages.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) ||
                packages.hasSystemFeature(PackageManager.FEATURE_SENSOR_ACCELEROMETER))
    }

    /** Many TVs and boxes have 1 to 1.5 GB of memory. A full animated background makes them slow. */
    fun isWeak(context: Context): Boolean {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
        return manager.isLowRamDevice || memory.totalMem in 1 until WEAK_BELOW_BYTES
    }

    /**
     * True if only Android's placeholder would open. TVs without a file picker have one that just
     * shows a message of its own. Android 11+ needs an entry for [intent] under queries in the manifest.
     */
    fun opensPlaceholder(context: Context, intent: Intent): Boolean =
        intent.resolveActivity(context.packageManager)?.packageName?.endsWith(PLACEHOLDER_PACKAGE) == true
}
