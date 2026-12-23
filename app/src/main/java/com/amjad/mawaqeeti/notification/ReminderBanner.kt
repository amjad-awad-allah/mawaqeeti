package com.amjad.mawaqeeti.notification

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.compose.ui.graphics.toArgb
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.ui.theme.Panel
import com.amjad.mawaqeeti.util.LocaleUtils

/**
 * A short message on top of whatever the TV shows, because TVs do not pop up notifications.
 *
 * It takes no focus, so the remote control still belongs to the app below.
 */
object ReminderBanner {
    private const val SHOWN_MS = 10_000L
    private val handler = Handler(Looper.getMainLooper())

    fun show(context: Context, alert: PrayerAlert) {
        val strings = LocaleUtils.applyLanguage(context.applicationContext, alert.langCode)
        val title = PrayerNotifications.title(strings, alert)
        val text = PrayerNotifications.text(strings, alert)
        handler.post {
            try {
                showWindow(strings, title, text)
            } catch (e: Exception) {
                // No "display over other apps" permission. A toast is smaller and shorter
                Log.w("Mawaqeeti", "No banner, using a toast: ${e.message}")
                Toast.makeText(strings, "$title\n$text", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showWindow(context: Context, title: String, text: String) {
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val view = banner(context, title, text)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = context.dp(32)
            windowAnimations = android.R.style.Animation_Toast
        }
        windowManager.addView(view, params)
        handler.postDelayed({ windowManager.removeView(view) }, SHOWN_MS)
    }

    private fun banner(context: Context, title: String, text: String): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutDirection = resources.configuration.layoutDirection
        setPadding(context.dp(32), context.dp(16), context.dp(32), context.dp(16))
        background = GradientDrawable().apply {
            setColor(Panel.copy(alpha = 0.95f).toArgb())
            setStroke(context.dp(2), Accent.toArgb())
            cornerRadius = context.dp(20).toFloat()
        }
        addView(line(context, title, 24f, Accent.toArgb()).apply { typeface = Typeface.DEFAULT_BOLD })
        addView(line(context, text, 18f, Color.WHITE))
    }

    private fun line(context: Context, value: String, size: Float, color: Int) = TextView(context).apply {
        text = value
        textSize = size
        setTextColor(color)
    }

    private fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
