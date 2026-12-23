package com.amjad.mawaqeeti.util

import android.Manifest
import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat

/** Permissions the user has to approve, in the order they are asked for. */
enum class AppPermission {
    /** A normal system dialog. Everything below is a switch on a settings page. */
    NOTIFICATIONS,
    EXACT_ALARM,

    /** Lets the adhan screen open over other apps and wake the TV. The most important one on a TV. */
    OVERLAY,

    /** The system opens the adhan screen for us. Only of use when [OVERLAY] is missing. */
    FULL_SCREEN,
    WAKE_SCREEN,

    /** TCL TVs only: lets the system start the app again after it was closed, and after a power cut. */
    AUTO_START
}

/** The single place that knows which permissions are missing and how to ask for them. */
object AppPermissions {

    // Not in the SDK, but declared by the Android settings app. Many TVs do not have the page.
    private const val ACTION_TURN_SCREEN_ON_SETTINGS = "android.settings.TURN_SCREEN_ON_SETTINGS"
    private const val OP_TURN_SCREEN_ON = "android:turn_screen_on"

    // Added to Android by TCL. The first one is for a boot, the second one for the app's own alarms.
    private const val ACTION_TCL_PERMISSIONS = "com.tcl.guard.action.PermissionShield"
    private val AUTO_START_OPS = listOf("android:auto_start", "android:assoc_start")

    /** @param isTv see DataStoreManager.tvMode */
    fun missing(context: Context, isTv: Boolean): List<AppPermission> =
        AppPermission.entries.filter { isMissing(context, it, isTv) }

    private fun isMissing(context: Context, permission: AppPermission, isTv: Boolean): Boolean {
        return when (permission) {
            AppPermission.NOTIFICATIONS -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED

            AppPermission.EXACT_ALARM -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

            AppPermission.OVERLAY -> isTv && !Settings.canDrawOverlays(context)

            AppPermission.FULL_SCREEN -> isTv && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                !Settings.canDrawOverlays(context) &&
                !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

            // Asked only where the page exists. Elsewhere run-on-tv.bat allows it.
            AppPermission.WAKE_SCREEN -> isTv && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                !canWakeScreen(context) &&
                wakeScreenIntent(context).resolveActivity(context.packageManager) != null

            AppPermission.AUTO_START -> isTv && AUTO_START_OPS.any { isOpAllowed(context, it) == false } &&
                Intent(ACTION_TCL_PERMISSIONS).resolveActivity(context.packageManager) != null
        }
    }

    /**
     * Opens the settings page where the user can allow [permission].
     * @return false if this device has no such page.
     */
    fun openSettings(context: Context, permission: AppPermission): Boolean {
        val app = Uri.parse("package:${context.packageName}")
        val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)
        val intents = when (permission) {
            AppPermission.NOTIFICATIONS -> listOf(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
            AppPermission.EXACT_ALARM -> listOf(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app))
            AppPermission.OVERLAY -> listOf(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, app),
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
            )
            AppPermission.FULL_SCREEN -> listOf(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, app))
            AppPermission.WAKE_SCREEN -> listOf(wakeScreenIntent(context))
            AppPermission.AUTO_START -> listOf(Intent(ACTION_TCL_PERMISSIONS))
        }
        // Not every TV has every page, and opening a missing one would crash
        return (intents + appDetails).any { intent ->
            runCatching { context.startActivity(intent) }
                .onFailure { Log.w("Mawaqeeti", "No settings screen for ${intent.action}") }
                .isSuccess
        }
    }

    private fun wakeScreenIntent(context: Context) =
        Intent(ACTION_TURN_SCREEN_ON_SETTINGS, Uri.parse("package:${context.packageName}"))

    private fun canWakeScreen(context: Context): Boolean = isOpAllowed(context, OP_TURN_SCREEN_ON) == true

    /** @return null if this device does not know [op], for which Android throws an exception. */
    @Suppress("DEPRECATION") // its replacement only exists since Android 10
    private fun isOpAllowed(context: Context, op: String): Boolean? = runCatching {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        appOps.checkOpNoThrow(op, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
    }.getOrNull()
}
