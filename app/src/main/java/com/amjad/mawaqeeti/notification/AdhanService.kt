package com.amjad.mawaqeeti.notification

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media.AudioAttributesCompat
import androidx.media.AudioFocusRequestCompat
import androidx.media.AudioManagerCompat
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.model.AdhanSound

/**
 * Plays the adhan and the reminder sounds.
 *
 * The sound lives in a foreground service, not in a screen, so it plays once and to the
 * end whether the TV shows our screen, another app, or nothing at all.
 */
class AdhanService : Service() {

    private var player: MediaPlayer? = null
    private var playing: PrayerAlert? = null
    private var focusRequest: AudioFocusRequestCompat? = null
    private val audioManager by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            PrayerNotifications.cancel(this)
            stopSelf()
            return START_NOT_STICKY
        }
        val alert = PrayerAlert.from(intent)
        if (alert == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val adhan = playing?.takeIf { it.isAdhan }
        if (adhan != null && !alert.isAdhan) {
            // A reminder for the next prayer must not cut off the adhan. The system still
            // expects startForeground after every start, so show the adhan alert again.
            showForeground(adhan, fullScreen = false)
            return START_NOT_STICKY
        }

        showForeground(alert, intent?.getBooleanExtra(EXTRA_FULL_SCREEN, false) == true)
        play(alert)
        return START_NOT_STICKY
    }

    private fun showForeground(alert: PrayerAlert, fullScreen: Boolean) {
        ServiceCompat.startForeground(
            this,
            PrayerNotifications.NOTIFICATION_ID,
            PrayerNotifications.build(this, alert, fullScreen),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        )
    }

    private fun play(alert: PrayerAlert) {
        releasePlayer()
        if (audioManager.mode != AudioManager.MODE_NORMAL) {
            // In a call, or the phone is ringing: show the alert without sound
            finishPlayback()
            return
        }
        playing = alert
        requestAudioFocus()
        val started = soundsFor(alert).any(::tryPlay)
        if (!started) finishPlayback()
    }

    private fun tryPlay(uri: Uri): Boolean {
        val candidate = MediaPlayer()
        return try {
            candidate.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build()
            )
            candidate.setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
            candidate.setDataSource(this, uri)
            candidate.setOnCompletionListener { finishPlayback() }
            candidate.setOnErrorListener { _, what, extra ->
                Log.e("Mawaqeeti", "Adhan playback error $what/$extra")
                finishPlayback()
                true
            }
            candidate.prepare()
            candidate.start()
            player = candidate
            true
        } catch (e: Exception) {
            Log.e("Mawaqeeti", "Cannot play $uri: ${e.message}")
            candidate.release()
            false
        }
    }

    /** Sounds to try, in order. */
    private fun soundsFor(alert: PrayerAlert): List<Uri> = when (alert.phase) {
        0 -> when (alert.sound) {
            // Falls back to our own adhan if the file cannot be played
            AdhanSound.CUSTOM -> listOf(Uri.fromFile(CustomAdhan.file(this)), raw(R.raw.athan))
            AdhanSound.SHORT -> listOf(raw(R.raw.bill))
            else -> listOf(raw(R.raw.athan))
        }
        15 -> listOf(raw(R.raw.notime))
        60, 30 -> listOf(raw(R.raw.bill))
        // Many TVs have no default notification sound
        else -> listOfNotNull(
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
            raw(R.raw.bill)
        )
    }

    private fun raw(id: Int): Uri = Uri.parse("android.resource://$packageName/$id")

    /** Pauses whatever is playing (YouTube, a film) until the sound ends. */
    private fun requestAudioFocus() {
        abandonAudioFocus()
        val request = AudioFocusRequestCompat.Builder(AudioManagerCompat.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributesCompat.Builder()
                    .setContentType(AudioAttributesCompat.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributesCompat.USAGE_ALARM)
                    .build()
            )
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    // The user started something else: do not play over it
                    AudioManager.AUDIOFOCUS_LOSS -> finishPlayback()
                    // For example a phone call
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> player?.pause()
                    AudioManager.AUDIOFOCUS_GAIN -> player?.start()
                }
            }
            .build()
        focusRequest = request
        AudioManagerCompat.requestAudioFocus(audioManager, request)
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { AudioManagerCompat.abandonAudioFocusRequest(audioManager, it) }
        focusRequest = null
    }

    /** Ends the service but leaves the notification for the user to see. */
    private fun finishPlayback() {
        playing = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        stopSelf()
    }

    private fun releasePlayer() {
        player?.release()
        player = null
        playing = null
    }

    override fun onDestroy() {
        releasePlayer()
        abandonAudioFocus()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_STOP = "com.amjad.mawaqeeti.STOP_ADHAN"
        private const val EXTRA_FULL_SCREEN = "FULL_SCREEN"

        /** @throws IllegalStateException if the system does not allow it right now. */
        fun start(context: Context, alert: PrayerAlert, fullScreen: Boolean) {
            val intent = alert.writeTo(Intent(context, AdhanService::class.java))
                .putExtra(EXTRA_FULL_SCREEN, fullScreen)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AdhanService::class.java))
            PrayerNotifications.cancel(context)
        }

        fun stopIntent(context: Context): Intent =
            Intent(context, AdhanService::class.java).setAction(ACTION_STOP)
    }
}
