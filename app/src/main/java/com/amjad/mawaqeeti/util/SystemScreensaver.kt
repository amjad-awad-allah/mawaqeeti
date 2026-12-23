package com.amjad.mawaqeeti.util

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import com.amjad.mawaqeeti.service.PrayerScreensaverDreamService

/**
 * Makes this app the TV's screensaver without the settings page, which many TVs leave out.
 * That needs a permission only a computer can give: run-on-tv.bat does.
 */
object SystemScreensaver {
    private const val COMPONENTS = "screensaver_components"
    private const val ENABLED = "screensaver_enabled"
    private const val ON_SLEEP = "screensaver_activate_on_sleep"
    private val keys = listOf(COMPONENTS, ENABLED, ON_SLEEP)

    fun canSet(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun isOurs(context: Context): Boolean {
        val chosen = read(context, COMPONENTS).orEmpty().split(',').mapNotNull(ComponentName::unflattenFromString)
        return component(context) in chosen && read(context, ENABLED) != "0"
    }

    /** Turning it off brings back the screensaver that was there before. @return false if refused. */
    fun set(context: Context, ours: Boolean): Boolean = runCatching {
        val before = context.getSharedPreferences("screensaver_before", Context.MODE_PRIVATE)
        if (ours) {
            if (!isOurs(context)) {
                before.edit().apply { keys.forEach { putString(it, read(context, it)) } }.apply()
            }
            write(context, COMPONENTS, component(context).flattenToString())
            write(context, ENABLED, "1")
            write(context, ON_SLEEP, "1")
        } else {
            keys.forEach { write(context, it, before.getString(it, null)) }
        }
        isOurs(context) == ours
    }.onFailure { Log.w("Mawaqeeti", "Could not set the screensaver: ${it.message}") }.getOrDefault(false)

    /** Starts the chosen screensaver at once, to try it. @return false if this TV cannot. */
    fun showNow(context: Context): Boolean = open(
        context, Intent(Intent.ACTION_MAIN).setClassName("com.android.systemui", "com.android.systemui.Somnambulator")
    )

    /** @return false on TVs that have no such page. */
    fun openSettings(context: Context): Boolean =
        open(context, Intent(Settings.ACTION_DREAM_SETTINGS)) || open(
            context,
            Intent().setClassName(
                "com.android.tv.settings", "com.android.tv.settings.device.display.daydream.DaydreamActivity"
            )
        )

    private fun open(context: Context, intent: Intent) =
        runCatching { context.startActivity(intent) }.isSuccess

    private fun component(context: Context) = ComponentName(context, PrayerScreensaverDreamService::class.java)

    // Newer Android versions may refuse to read a hidden setting
    private fun read(context: Context, key: String): String? =
        runCatching { Settings.Secure.getString(context.contentResolver, key) }.getOrNull()

    private fun write(context: Context, key: String, value: String?) {
        Settings.Secure.putString(context.contentResolver, key, value)
    }
}
