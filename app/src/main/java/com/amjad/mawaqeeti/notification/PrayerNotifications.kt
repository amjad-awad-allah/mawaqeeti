package com.amjad.mawaqeeti.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.model.AdhanSound
import com.amjad.mawaqeeti.ui.MainActivity
import com.amjad.mawaqeeti.ui.adhan.AdhanActivity
import com.amjad.mawaqeeti.util.DeviceUtils
import com.amjad.mawaqeeti.util.LocaleUtils

/** What one alarm should show and play. */
data class PrayerAlert(
    val prayerKey: String,
    /** Which alarm rang: minutes before the prayer, 0 for the adhan, or [AlarmPlanner.IQAMA]. */
    val phase: Int,
    /** Real minutes left, which can be less than [phase] if the device woke up late. */
    val minutesLeft: Int,
    val langCode: String,
    /** Used for the adhan. A silent adhan also silences the iqama. */
    val sound: AdhanSound = AdhanSound.FULL,
    /** The reminder before the Friday prayer, which has its own text. */
    val isFriday: Boolean = false
) {
    val isAdhan: Boolean get() = phase == 0
    val isIqama: Boolean get() = phase == AlarmPlanner.IQAMA

    fun writeTo(intent: Intent): Intent = intent
        .putExtra("PRAYER_KEY", prayerKey)
        .putExtra("PHASE", phase)
        .putExtra("MINUTES_LEFT", minutesLeft)
        .putExtra("LANG", langCode)
        .putExtra("SOUND", sound.name)
        .putExtra("FRIDAY", isFriday)

    companion object {
        fun from(intent: Intent?): PrayerAlert? {
            val key = intent?.getStringExtra("PRAYER_KEY") ?: return null
            return PrayerAlert(
                prayerKey = key,
                phase = intent.getIntExtra("PHASE", 0),
                minutesLeft = intent.getIntExtra("MINUTES_LEFT", 0),
                langCode = intent.getStringExtra("LANG") ?: "en",
                sound = AdhanSound.of(intent.getStringExtra("SOUND")),
                isFriday = intent.getBooleanExtra("FRIDAY", false)
            )
        }
    }
}

object PrayerNotifications {
    const val NOTIFICATION_ID = 1001

    // Silent on purpose: AdhanService plays the sound. A channel keeps its sound for
    // good, even if it is deleted and created again, so it cannot follow the setting.
    private const val CHANNEL_ALERTS = "prayer_alerts_silent_v4"

    // Only used if the system refuses to start AdhanService
    private const val CHANNEL_FALLBACK = "prayer_alerts_adhan_fallback_v4"

    private val oldChannels = listOf(
        "prayer_alerts_bill_v3", "prayer_alerts_notime_v3",
        "prayer_alerts_athan_full_v3", "prayer_alerts_default_v3"
    )

    fun post(
        context: Context, alert: PrayerAlert, fullScreen: Boolean, withSound: Boolean = false, again: Boolean = false
    ) {
        manager(context).notify(NOTIFICATION_ID, build(context, alert, fullScreen, withSound, again))
    }

    fun cancel(context: Context) = manager(context).cancel(NOTIFICATION_ID)

    /**
     * @param fullScreen ask the system to open the adhan screen itself. Needed when the
     * app may not open it directly (no "display over other apps" permission).
     * @param withSound let the notification play the adhan. Only for the fallback case.
     * @param again replaces one that is already showing, without popping up or vibrating again.
     */
    fun build(
        context: Context,
        alert: PrayerAlert,
        fullScreen: Boolean,
        withSound: Boolean = false,
        again: Boolean = false
    ): Notification {
        val strings = LocaleUtils.applyLanguage(context, alert.langCode)
        createChannels(context, strings)

        val target = if (alert.isAdhan || alert.isIqama) {
            AdhanActivity.intent(context, alert.prayerKey, alert.isIqama)
        } else {
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openIntent = PendingIntent.getActivity(
            context,
            if (alert.isAdhan) 1 else if (alert.isIqama) 3 else 2,
            target,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            context,
            0,
            AdhanService.stopIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, if (withSound) CHANNEL_FALLBACK else CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title(strings, alert))
            .setContentText(text(strings, alert))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOnlyAlertOnce(again)
            .setContentIntent(openIntent)
            // Dismissing the alert also stops the sound
            .setDeleteIntent(stopIntent)
            .addAction(0, strings.getString(R.string.close_alert), stopIntent)

        if (withSound) builder.setSound(adhanUri(context))
        if (fullScreen) builder.setFullScreenIntent(openIntent, true)
        return builder.build()
    }

    /** @param strings a context in the language of the alert. */
    fun title(strings: Context, alert: PrayerAlert): String {
        val prayerName = LocaleUtils.getPrayerDisplayName(strings, alert.prayerKey)
        return when {
            alert.isAdhan -> strings.getString(R.string.notif_title_now, prayerName)
            alert.isIqama -> strings.getString(R.string.notif_title_iqama, prayerName)
            alert.isFriday -> strings.getString(R.string.notif_title_friday)
            else -> strings.getString(R.string.notif_title_upcoming, prayerName)
        }
    }

    /** @param strings a context in the language of the alert. */
    fun text(strings: Context, alert: PrayerAlert): String = when {
        alert.isAdhan -> strings.getString(R.string.notif_desc_now)
        alert.isIqama -> strings.getString(R.string.iqama_desc)
        else -> strings.resources.getQuantityString(
            if (alert.isFriday) R.plurals.notif_desc_friday else R.plurals.notif_desc_upcoming,
            alert.minutesLeft, alert.minutesLeft.toString()
        )
    }

    private fun createChannels(context: Context, strings: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = manager(context)
        oldChannels.forEach(manager::deleteNotificationChannel)

        val alerts = NotificationChannel(
            CHANNEL_ALERTS, strings.getString(R.string.channel_default), NotificationManager.IMPORTANCE_HIGH
        ).apply { setSound(null, null) }

        val fallback = NotificationChannel(
            CHANNEL_FALLBACK, strings.getString(R.string.channel_adhan_full), NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setSound(
                adhanUri(context),
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build()
            )
        }

        listOf(alerts, fallback).forEach {
            it.description = strings.getString(R.string.channel_desc)
            if (DeviceUtils.isPhone(context)) it.enableVibration(true)
            it.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            manager.createNotificationChannel(it)
        }
    }

    private fun adhanUri(context: Context): Uri =
        Uri.parse("android.resource://${context.packageName}/raw/athan")

    private fun manager(context: Context) =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
}
