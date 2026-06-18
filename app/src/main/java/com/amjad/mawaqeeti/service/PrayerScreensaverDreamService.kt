package com.amjad.mawaqeeti.service

import android.content.Intent
import android.service.dreams.DreamService
import com.amjad.mawaqeeti.ui.MainActivity

class PrayerScreensaverDreamService : DreamService() {

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        
        // Configure screensaver window settings
        isInteractive = false // TV remote keypresses should exit sleep/screensaver
        isFullscreen = true
        
        // Launch MainActivity with screensaver destination
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra("START_DESTINATION", "dashboard")
        }
        startActivity(intent)
        
        // Dismiss dream wrapper so main dashboard activity takes full control
        finish()
    }
}
