package com.amjad.mawaqeeti.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.ui.MainActivity
import com.amjad.mawaqeeti.util.LocaleUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Receives alarm broadcasts for each prayer phase (60, 30, 15, 5, 0 min before).
 *
 * CRITICAL FIXES applied:
 *  1. WakeLock is ALWAYS released in a `finally` block — no battery leak.
 *  2. `runBlocking` replaced with `goAsync()` + coroutine — no ANR risk.
 *  3. Notification channel is deleted and recreated when sound setting changes
 *     (Android 8+ ignores updates to an existing channel's sound).
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prayerKey      = intent.getStringExtra("PRAYER_KEY") ?: return
        val minutesBefore  = intent.getIntExtra("MINUTES_BEFORE", 0)
        val scheduledTime  = intent.getLongExtra("SCHEDULED_TIME", 0L)

        // Prevent stacking of stale alarms after TV boot / time sync
        if (scheduledTime != 0L && System.currentTimeMillis() - scheduledTime > 10 * 60 * 1000) {
            return
        }

        // Acquire WakeLock to keep CPU alive long enough to post the notification
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "Mawaqeeti:AlarmWakeLock"
        )?.apply { acquire(10 * 1000L) }

        // goAsync() tells the system the BroadcastReceiver is doing async work.
        // Without this, the process may be killed before the coroutine completes.
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dataStore = DataStoreManager(context)
                val soundEnabled        = dataStore.adhanEnabled.first()
                val notificationEnabled = dataStore.notificationsEnabled.first()
                val langCode            = dataStore.languageCode.first()

                if (notificationEnabled) {
                    showNotification(context, prayerKey, minutesBefore, soundEnabled, langCode)
                }
            } finally {
                // ALWAYS release WakeLock — even if an exception is thrown above
                if (wakeLock?.isHeld == true) wakeLock.release()
                // Signal to the OS that async work is complete
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(
        context: Context,
        prayerKey: String,
        minutesBefore: Int,
        soundEnabled: Boolean,
        langCode: String
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Apply language to create a localized context for loading string resources
        val localizedContext = LocaleUtils.applyLanguage(context, langCode)

        // Resolve sound URI and channel info based on alert phase
        val (soundUri, channelId, channelName) = when (minutesBefore) {
            60, 30 -> Triple(
                Uri.parse("android.resource://${context.packageName}/raw/bill"),
                "prayer_alerts_bill_v3",
                localizedContext.getString(R.string.channel_hour_half)
            )
            15 -> Triple(
                Uri.parse("android.resource://${context.packageName}/raw/notime"),
                "prayer_alerts_notime_v3",
                localizedContext.getString(R.string.channel_15_mins)
            )
            0 -> Triple(
                Uri.parse("android.resource://${context.packageName}/raw/athan"),
                "prayer_alerts_athan_full_v3",
                localizedContext.getString(R.string.channel_adhan_full)
            )
            else -> Triple(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                "prayer_alerts_default_v3",
                localizedContext.getString(R.string.channel_default)
            )
        }

        val finalSoundUri: Uri? = if (soundEnabled) soundUri else null

        // Android 8+ notification channels cache their sound at creation time.
        // The only way to update the sound is to delete the channel and recreate it.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            notificationManager.deleteNotificationChannel(channelId)

            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_ALARM)
                .build()

            val channel = NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_HIGH).apply {
                description = localizedContext.getString(R.string.channel_desc)
                enableLights(true)
                setLightColor(android.graphics.Color.GREEN)
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                if (finalSoundUri != null) {
                    setSound(finalSoundUri, audioAttributes)
                } else {
                    setSound(null, null)
                }
            }
            notificationManager.createNotificationChannel(channel)
        }

        val mainIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            // Pass English key — UI layer will localize it on the destination screen
            putExtra("START_DESTINATION", "adhan_reminder/$prayerKey")
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            generateRequestCode(prayerKey, minutesBefore),
            mainIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Resolve localized prayer name for notification text using localized resources
        val localizedName = LocaleUtils.getPrayerDisplayName(localizedContext, prayerKey)

        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTV = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(context.applicationInfo.icon)
            .setContentTitle(
                if (minutesBefore == 0) localizedContext.getString(R.string.notif_title_now, localizedName)
                else localizedContext.getString(R.string.notif_title_upcoming, localizedName)
            )
            .setContentText(
                if (minutesBefore == 0) localizedContext.getString(R.string.notif_desc_now)
                else localizedContext.getString(R.string.notif_desc_upcoming, minutesBefore)
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (finalSoundUri != null) {
            builder.setSound(finalSoundUri)
        }

        // Full-screen intent only on TV for the actual Adhan time (minutesBefore == 0)
        if (isTV && minutesBefore == 0) {
            android.util.Log.d("Mawaqeeti", "Launching Full Screen Adhan for $prayerKey")
            try {
                mainIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                context.startActivity(mainIntent)
                android.util.Log.d("Mawaqeeti", "startActivity called successfully")
            } catch (e: Exception) {
                android.util.Log.e("Mawaqeeti", "CRITICAL: Failed to start activity: ${e.message}")
            }
            builder.setFullScreenIntent(pendingIntent, true)
        }

        notificationManager.notify(generateRequestCode(prayerKey, minutesBefore), builder.build())
    }

    /**
     * Generates a unique request code per prayer + phase.
     * Uses the stable English key — consistent with [NotificationScheduler].
     */
    private fun generateRequestCode(prayerKey: String, minutesBefore: Int): Int {
        return (prayerKey.hashCode() * 31 + minutesBefore).let { if (it < 0) -it else it }
    }
}
