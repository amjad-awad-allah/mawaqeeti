package com.amjad.mawaqeeti.notification

import android.content.Context
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.repository.PrayerRepository
import com.amjad.mawaqeeti.util.DeviceUtils
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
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
    @ApplicationContext private val context: Context
) {
    private val mutex = Mutex()

    /** Reschedules everything from stored times. Needs no network. */
    suspend fun rescheduleFromCache() = mutex.withLock {
        val now = LocalDateTime.now()
        val times = dataStore.storedTimes.first().on(now.toLocalDate()) ?: return@withLock
        // A phone wakes for its alarms by itself, so it needs no guard
        val isPhone = DeviceUtils.isPhone(context)
        val plan = AlarmPlanner.plan(times.prayers, now, times.tomorrowFajr, dataStore.iqamaMinutes.first())
        scheduler.schedule(
            if (isPhone) plan.filterNot { it.minutesBefore == AlarmPlanner.GUARD } else plan,
            guardLanguage = dataStore.languageCode.first()
                .takeIf { !isPhone && dataStore.notificationsEnabled.first() }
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

/** For classes Hilt cannot inject directly, such as workers. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PrayerAlarmEntryPoint {
    fun prayerAlarmManager(): PrayerAlarmManager
}
