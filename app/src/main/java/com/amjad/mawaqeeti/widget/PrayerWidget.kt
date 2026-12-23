package com.amjad.mawaqeeti.widget

import android.content.Context
import android.widget.RemoteViews
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.glance.*
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.compose.ui.graphics.Color as ComposeColor
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.model.Timings
import com.amjad.mawaqeeti.data.model.PrayerTime
import com.amjad.mawaqeeti.util.PrayerCalculator
import com.amjad.mawaqeeti.notification.PrayerAlarmEntryPoint
import com.google.gson.Gson
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.Duration

class PrayerWidget : GlanceAppWidget() {
    companion object {
        val IS_LOADING = booleanPreferencesKey("is_loading")
        val IS_P_PENDING = booleanPreferencesKey("is_praying_pending")
    }

    override val stateDefinition: GlanceStateDefinition<Preferences> = PreferencesGlanceStateDefinition
    
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dataStore = DataStoreManager(context)
        val langCode = dataStore.languageCode.first()
        val localizedContext = com.amjad.mawaqeeti.util.LocaleUtils.applyLanguage(context, langCode)
        provideContent {
            val prayerTimesJson = dataStore.prayerTimesJson.collectAsState(initial = "").value ?: ""
            val prayerStates = dataStore.prayerStates.collectAsState(initial = emptyMap()).value
            val nextDayFajr = dataStore.nextDayFajrTime.collectAsState(initial = null).value
            val offsets = dataStore.prayerOffsets.collectAsState(initial = emptyMap()).value
            
            val prefs = currentState<Preferences>()
            val isLoading = prefs[IS_LOADING] ?: false
            val isPending = prefs[IS_P_PENDING] ?: false
            
            WidgetContent(
                localizedContext, 
                prayerTimesJson, prayerStates, offsets, nextDayFajr,
                isLoading, isPending
            )
        }
    }

    @Composable
    private fun WidgetContent(
        context: Context, 
        prayerTimesJson: String, 
        prayerStates: Map<String, Boolean>,
        offsets: Map<String, Int>,
        nextDayFajr: String?,
        isLoading: Boolean,
        isPending: Boolean
    ) {
        var nextPrayer: PrayerTime? = null
        var activePrayer: PrayerTime? = null
        var targetTimeMillis: Long = 0
        
        if (prayerTimesJson.isNotEmpty()) {
            try {
                val gson = Gson()
                val timings = gson.fromJson(prayerTimesJson, Timings::class.java)
                // Use PrayerMapper — English keys, no duplicated Arabic lists
                val prayerList = com.amjad.mawaqeeti.util.PrayerMapper.build(timings, offsets, prayerStates)
                val tomorrowFajr = nextDayFajr?.let {
                    PrayerCalculator.applyOffsets(it, offsets["Fajr"] ?: 0)
                }
                val result = PrayerCalculator.findNextPrayer(prayerList, tomorrowFajr)
                val next = result.first
                val isNextDay = result.second
                
                nextPrayer = next
                activePrayer = PrayerCalculator.findActivePrayer(prayerList)
                
                val prayerTime = LocalTime.parse(next.time, DateTimeFormatter.ofPattern("HH:mm"))
                var nextPrayerDateTime = java.time.LocalDateTime.now()
                    .withHour(prayerTime.hour)
                    .withMinute(prayerTime.minute)
                    .withSecond(0)
                
                if (isNextDay) { // Tomorrow
                    nextPrayerDateTime = nextPrayerDateTime.plusDays(1)
                }
                
                val duration = Duration.between(java.time.LocalDateTime.now(), nextPrayerDateTime)
                targetTimeMillis = SystemClock.elapsedRealtime() + duration.toMillis()
            } catch (e: Exception) { }
        }

        val isPrayed = activePrayer?.isPrayed ?: false
        val canShowButton = activePrayer != null && !isPrayed

        // UI Config
        val white = ComposeColor.White
        val auraGreen = ComposeColor(0xFF64FFDA)
        val glassBg = ComposeColor.Black.copy(alpha = 0.5f)
        
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(16.dp)
                .background(ImageProvider(R.drawable.bg))
                .clickable(actionRunCallback<RefreshActionCallback>())
        ) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(glassBg)
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Text(
                    text = nextPrayer?.let {
                        com.amjad.mawaqeeti.util.LocaleUtils.getPrayerDisplayName(context, it.key)
                    } ?: "---",
                    style = TextStyle(color = ColorProvider(auraGreen), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                )

                Spacer(modifier = GlanceModifier.height(4.dp))

                // LIVE CHRONOMETER (The Countdown)
                if (targetTimeMillis > SystemClock.elapsedRealtime()) {
                    Box(modifier = GlanceModifier.wrapContentSize()) {
                        AndroidRemoteViews(
                            remoteViews = RemoteViews(context.packageName, R.layout.widget_countdown_layout).apply {
                                setChronometer(R.id.chronometer, targetTimeMillis, null, true)
                            },
                            containerViewId = R.id.countdown_container,
                            content = {}
                        )
                    }
                } else {
                    Text(
                        text = "00:00:00",
                        style = TextStyle(color = ColorProvider(white), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    )
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                // Done Button
                if (canShowButton) {
                    Button(
                        text = if (isPending) context.getString(R.string.loading_widget) else context.getString(R.string.prayed_button),
                        onClick = actionRunCallback<PrayedActionCallback>(),
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = ColorProvider(auraGreen),
                            contentColor = ColorProvider(ComposeColor(0xFF0D1B2A))
                        ),
                        modifier = GlanceModifier.height(36.dp).fillMaxWidth().cornerRadius(12.dp)
                    )
                } else if (isPrayed) {
                    Text(
                        text = context.getString(R.string.praised_widget),
                        style = TextStyle(color = ColorProvider(auraGreen), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    )
                }

                if (isLoading) {
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    CircularProgressIndicator(modifier = GlanceModifier.size(12.dp), color = ColorProvider(white))
                }
            }
        }
    }
}

class RefreshActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, glanceId) { it[PrayerWidget.IS_LOADING] = true }
        PrayerWidget().update(context, glanceId)
        delay(600)
        updateAppWidgetState(context, glanceId) { it[PrayerWidget.IS_LOADING] = false }
        PrayerWidget().update(context, glanceId)
    }
}

class PrayedActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val dataStore = DataStoreManager(context)
        updateAppWidgetState(context, glanceId) { it[PrayerWidget.IS_P_PENDING] = true }
        PrayerWidget().update(context, glanceId)
        val json = dataStore.prayerTimesJson.first()
        if (json != null) {
            val timings = Gson().fromJson(json, Timings::class.java)
            val states = dataStore.prayerStates.first()
            // Use PrayerMapper — English keys, no duplicated Arabic lists
            val prayerList = com.amjad.mawaqeeti.util.PrayerMapper.build(timings, dataStore.prayerOffsets.first(), states)
            PrayerCalculator.findActivePrayer(prayerList)?.let { active ->
                // active.key is already the English key ("Fajr", "Dhuhr", etc.)
                // No reverse Arabic→English mapping needed
                dataStore.setPrayerPrayed(active.key, true)
                EntryPointAccessors
                    .fromApplication(context.applicationContext, PrayerAlarmEntryPoint::class.java)
                    .prayerAlarmManager()
                    .rescheduleFromCache()
            }
        }
        updateAppWidgetState(context, glanceId) { it[PrayerWidget.IS_P_PENDING] = false }
        val manager = GlanceAppWidgetManager(context)
        manager.getGlanceIds(PrayerWidget::class.java).forEach { PrayerWidget().update(context, it) }
    }
}
