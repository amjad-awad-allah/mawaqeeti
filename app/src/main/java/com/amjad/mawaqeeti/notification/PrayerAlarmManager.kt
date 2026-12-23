package com.amjad.mawaqeeti.notification

import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.model.Timings
import com.amjad.mawaqeeti.data.repository.PrayerRepository
import com.amjad.mawaqeeti.util.PrayerCalculator
import com.amjad.mawaqeeti.util.PrayerMapper
import com.google.gson.Gson
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The single place that decides when alarms are (re)scheduled.
 *
 * Called on app launch, boot, clock changes, setting changes, every time an alarm
 * fires, and from [PrayerRefreshWorker]. This keeps alarms going for good without
 * anyone having to open the app.
 */
@Singleton
class PrayerAlarmManager @Inject constructor(
    private val dataStore: DataStoreManager,
    private val repository: PrayerRepository,
    private val scheduler: NotificationScheduler,
    private val gson: Gson
) {
    private val mutex = Mutex()

    /** Reschedules everything from stored times. Needs no network. */
    suspend fun rescheduleFromCache() = mutex.withLock {
        val json = dataStore.prayerTimesJson.first() ?: return@withLock
        val now = LocalDateTime.now()
        val storedForToday = dataStore.lastUpdateDate.first() == now.toLocalDate().toString()

        val offsets = dataStore.prayerOffsets.first()
        // "Prayed" marks belong to the day the times were fetched for. If today's refresh
        // has not worked yet, ignore them rather than skip an adhan.
        val states = if (storedForToday) dataStore.prayerStates.first() else emptyMap()
        val nextDayFajr = dataStore.nextDayFajrTime.first()
        val tomorrowFajr = if (storedForToday) nextDayFajr else null

        val timings = AlarmPlanner.timingsForToday(
            stored = gson.fromJson(json, Timings::class.java),
            nextDayFajr = nextDayFajr,
            storedForToday = storedForToday
        )
        scheduler.schedule(
            AlarmPlanner.plan(
                prayers = PrayerMapper.build(timings, offsets, states),
                now = now,
                tomorrowFajr = tomorrowFajr?.let {
                    PrayerCalculator.applyOffsets(it, offsets["Fajr"] ?: 0)
                },
                iqamaMinutes = dataStore.iqamaMinutes.first()
            ),
            guardLanguage = dataStore.languageCode.first()
                .takeIf { dataStore.tvMode.first() && dataStore.notificationsEnabled.first() }
        )
    }

    /**
     * Fetches new times if needed, then reschedules (from old times if the fetch failed).
     * @return true if the stored times are right for today and the selected city.
     */
    suspend fun refreshAndReschedule(): Boolean {
        val fresh = repository.refreshPrayerTimesIfNecessary()
        rescheduleFromCache()
        return fresh
    }
}

/** For classes Hilt cannot inject directly, such as workers and widget callbacks. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PrayerAlarmEntryPoint {
    fun prayerAlarmManager(): PrayerAlarmManager
}
