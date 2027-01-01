package com.amjad.mawaqeeti.notification

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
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
    private var pausedForFocus = false
    /** The alert whose notification asked the system to open the adhan screen. */
    private var shownFullScreen: PrayerAlert? = null
    private val audioManager by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val powerManager by lazy { getSystemService(Context.POWER_SERVICE) as PowerManager }
    private val handler = Handler(Looper.getMainLooper())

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
        if (adhan != null && !alert.isAdhan && !alert.isIqama) {
            // A reminder for the next prayer must not cut off the adhan. The system still
            // expects startForeground after every start, so show the adhan alert again.
            showForeground(adhan, fullScreen = false)
            return START_NOT_STICKY
        }

        showForeground(alert, intent?.getBooleanExtra(EXTRA_FULL_SCREEN, false) == true)
        play(alert, tvWakesUp = intent?.getBooleanExtra(EXTRA_TV_WAKES_UP, false) == true)
        return START_NOT_STICKY
    }

    private fun showForeground(alert: PrayerAlert, fullScreen: Boolean) {
        ServiceCompat.startForeground(
            this,
            PrayerNotifications.NOTIFICATION_ID,
            PrayerNotifications.build(this, alert, fullScreen),
            // The type for alarm apps, as in WakeGuardService. It only exists since Android 14
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
            } else 0
        )
        shownFullScreen = alert.takeIf { fullScreen }
    }

    private fun play(alert: PrayerAlert, tvWakesUp: Boolean) {
        releasePlayer()
        if (audioManager.mode != AudioManager.MODE_NORMAL) {
            // In a video call: show the alert without sound
            finishPlayback()
            return
        }
        playing = alert
        isPlaying = true
        requestAudioFocus()
        if (tvWakesUp) startOnceScreenIsOn(alert, SCREEN_CHECKS) else startPlayer(alert)
    }

    /**
     * A TV that is waking up has no sound yet, and the Google app on TVs pauses every player that
     * starts while the screen is still off (seen on a TCL with Android 12).
     */
    private fun startOnceScreenIsOn(alert: PrayerAlert, checksLeft: Int) {
        if (powerManager.isInteractive || checksLeft == 0) {
            handler.postDelayed({ startPlayer(alert) }, SCREEN_SETTLE_MS)
        } else {
            handler.postDelayed({ startOnceScreenIsOn(alert, checksLeft - 1) }, SCREEN_CHECK_MS)
        }
    }

    private fun startPlayer(alert: PrayerAlert) {
        val started = soundsFor(alert).any(::tryPlay)
        if (!started) {
            finishPlayback()
            return
        }
        watchPlayer(secondsStopped = 0)
    }

    /**
     * Plays on if the TV has paused the player, because it does not do so itself. A sound that
     * stays stopped for a minute has had its time, and must not come back later by surprise.
     */
    private fun watchPlayer(secondsStopped: Int) {
        handler.postDelayed({
            val player = player ?: return@postDelayed
            val stopped = if (player.isPlaying) 0 else secondsStopped + 1
            if (stopped > MAX_SECONDS_STOPPED) {
                finishPlayback()
                return@postDelayed
            }
            // Not in the first second: a sound that has just ended is stopped too
            if (stopped > 1 && !pausedForFocus && powerManager.isInteractive) player.start()
            watchPlayer(stopped)
        }, 1_000L)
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
            if (!pausedForFocus) candidate.start()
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
        // A chime of its own, so that nobody takes it for the adhan or a reminder
        AlarmPlanner.IQAMA -> listOfNotNull(IqamaChime.file(this)?.let(Uri::fromFile), raw(R.raw.bill))
        else -> listOf(raw(R.raw.bill))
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
                    // For example a question to the voice assistant
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                        pausedForFocus = true
                        player?.pause()
                    }
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        pausedForFocus = false
                        player?.start()
                    }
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
        val alert = shownFullScreen.takeIf { player != null }
        releasePlayer()
        if (alert == null) {
            leaveForeground()
            return
        }
        // Leaving the foreground shows the notification to the system once more, which would open the
        // adhan screen a second time, now without sound. So it first gets one that does not open it
        PrayerNotifications.post(this, alert, fullScreen = false, again = true)
        handler.postDelayed(::leaveForeground, NOTIFICATION_SETTLE_MS)
    }

    private fun leaveForeground() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        stopSelf()
    }

    private fun releasePlayer() {
        handler.removeCallbacksAndMessages(null)
        pausedForFocus = false
        player?.release()
        player = null
        playing = null
        isPlaying = false
    }

    override fun onDestroy() {
        releasePlayer()
        abandonAudioFocus()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_STOP = "com.amjad.mawaqeeti.STOP_ADHAN"
        private const val EXTRA_FULL_SCREEN = "FULL_SCREEN"
        private const val EXTRA_TV_WAKES_UP = "TV_WAKES_UP"
        private const val SCREEN_CHECK_MS = 250L
        private const val SCREEN_CHECKS = 20
        private const val SCREEN_SETTLE_MS = 2_000L
        private const val MAX_SECONDS_STOPPED = 60
        private const val NOTIFICATION_SETTLE_MS = 1_000L

        /** From the start of a sound to its end, also while it is paused for something else. */
        @Volatile
        var isPlaying = false
            private set

        /**
         * @param tvWakesUp true if the screen was off and is being turned on for this alert.
         * @throws IllegalStateException if the system does not allow it right now.
         */
        fun start(context: Context, alert: PrayerAlert, fullScreen: Boolean, tvWakesUp: Boolean = false) {
            val intent = alert.writeTo(Intent(context, AdhanService::class.java))
                .putExtra(EXTRA_FULL_SCREEN, fullScreen)
                .putExtra(EXTRA_TV_WAKES_UP, tvWakesUp)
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
