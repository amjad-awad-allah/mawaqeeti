package com.amjad.mawaqeeti.util

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.local.DataStoreManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.format.DateTimeFormatter
import java.util.Locale

object LocaleUtils {

    /**
     * The app's language until the user chooses one: that of the device, or English if the app
     * does not have it. Not Locale.getDefault(), which [applyLanguage] changes.
     */
    fun deviceLanguage(): String {
        val device = Resources.getSystem().configuration.locales[0].language
        return if (device == "ar") "ar" else "en"
    }

    /**
     * Applies the given language code ("en" or "ar") to the context.
     * Also sets the correct layout direction (LTR for English, RTL for Arabic), and picks the texts for
     * phones (values-finger) or TVs by [DeviceUtils.isPhone] and not by what the touchscreen says.
     */
    fun applyLanguage(context: Context, languageCode: String): Context {
        val locale = Locale(languageCode)
        Locale.setDefault(locale)

        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        config.touchscreen =
            if (DeviceUtils.isPhone(context)) Configuration.TOUCHSCREEN_FINGER else Configuration.TOUCHSCREEN_NOTOUCH

        return context.createConfigurationContext(config)
    }

    /**
     * For Activity.attachBaseContext(). It has to wait for the setting, because the language must
     * be known before the first view exists. That is a small file, and only read once.
     */
    fun applyChosenLanguage(context: Context): Context =
        applyLanguage(context, runBlocking { DataStoreManager(context).languageCode.first() })

    /**
     * Returns the display name for a prayer given its English key and the current language code.
     * This keeps all data-layer keys in English ("Fajr", "Dhuhr", etc.)
     * while the UI shows the correct localized name.
     */
    fun getPrayerDisplayName(context: Context, englishKey: String): String {
        return when (englishKey) {
            "Fajr"    -> context.getString(R.string.prayer_fajr)
            "Dhuhr"   -> context.getString(R.string.prayer_dhuhr)
            "Asr"     -> context.getString(R.string.prayer_asr)
            "Maghrib" -> context.getString(R.string.prayer_maghrib)
            "Isha"    -> context.getString(R.string.prayer_isha)
            else      -> englishKey
        }
    }

    /** Like "Wednesday, 23 December 2026", with the comma of the language. */
    fun dateFormatter(locale: Locale): DateTimeFormatter {
        val comma = if (locale.language == "ar") "،" else ","
        return DateTimeFormatter.ofPattern("EEEE$comma d MMMM yyyy", locale)
    }

    /** The sign of an adjustment. The mark in front keeps it left of the number in Arabic too: -2, not 2-. */
    fun sign(minutes: Int): String = when {
        minutes > 0 -> "\u200E+"
        minutes < 0 -> "\u200E-"
        else -> ""
    }

    /**
     * Restarts the app's main activity to immediately apply the new language.
     */
    fun restartApp(context: Context) {
        val intent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)
        intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
    }
}
