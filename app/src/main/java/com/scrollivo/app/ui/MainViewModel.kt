package com.scrollivo.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.scrollivo.app.ScrollivoApp
import com.scrollivo.app.data.CounterAccess
import com.scrollivo.app.data.SessionEntity
import com.scrollivo.app.data.SettingsState
import com.scrollivo.app.data.UsageAccess
import com.scrollivo.app.data.ShortCountEntity
import com.scrollivo.app.domain.ActivityClass
import com.scrollivo.app.domain.DailySummary
import com.scrollivo.app.domain.Platform
import com.scrollivo.app.domain.SessionSlice
import com.scrollivo.app.engine.DayBoundaries
import com.scrollivo.app.engine.RangeStats
import com.scrollivo.app.engine.TrackingCoordinator
import com.scrollivo.app.engine.UsageAnalytics
import com.scrollivo.app.service.CounterControl
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as ScrollivoApp).container
    private val sessionDao = container.db.sessionDao()
    private val countDao = container.db.countDao()
    private val zone: ZoneId get() = ZoneId.systemDefault()

    val settings: StateFlow<SettingsState> = container.settings.state

    private val _hasUsageAccess = MutableStateFlow(UsageAccess.isGranted(app))
    val hasUsageAccess: StateFlow<Boolean> = _hasUsageAccess

    private val _counterEnabled = MutableStateFlow(CounterAccess.isEnabled(app))
    val counterEnabled: StateFlow<Boolean> = _counterEnabled

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val today = MutableStateFlow(LocalDate.now())
    val rangeDays = MutableStateFlow(1)  // FIXED: Changed from 7 to 1 for Today initial view

    private fun startMs(d: LocalDate) = DayBoundaries.startOfDayMs(d, zone)

    private val todaySessions: Flow<List<SessionSlice>> =
        combine(today, settings.map { it.enabledPackages() }.distinctUntilChanged()) { d, pk -> d to pk }
            .flatMapLatest { (d, pk) ->
                sessionDao.observeBetween(startMs(d), startMs(d.plusDays(1)))
                    .map { rows -> rows.filter { it.packageName in pk }.map { it.toSlice() } }
            }

    val todaySummary: StateFlow<DailySummary?> = combine(todaySessions, today) { list, d ->
        if (list.isEmpty()) null else DailySummary.from(list, startMs(d), startMs(d.plusDays(1)))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** 6 activity bars for the Home screen chart. */
    val dailyActivity: StateFlow<List<Float>> = todaySessions.map { list ->
        val buckets = FloatArray(6)
        val dayStart = startMs(today.value)
        list.forEach { s ->
            val start = maxOf(s.startMs, dayStart)
            val end = s.endMs
            if (end > start) {
                val idx = ((start - dayStart) / (4 * 3600_000L)).toInt().coerceIn(0, 5)
                buckets[idx] += (end - start).toFloat()
            }
        }
        val max = buckets.maxOrNull()?.takeIf { it > 0 } ?: 1f
        buckets.map { it / max }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), List(6) { 0f })

    val todayCounts: StateFlow<Map<Platform, Int>> = today
        .flatMapLatest { countDao.observeDay(it.toString()) }
        .map { rows -> rows.mapNotNull { r -> Platform.entries.firstOrNull { it.name == r.platform }?.let { it to r.count } }.toMap() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** One insight derived from real data: which app was opened most today. */
    val insight: StateFlow<String?> = todaySessions.map { list ->
        val top = list.mapNotNull { s -> Platform.fromPackage(s.packageName) }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }
        when {
            top == null -> null
            top.value == 1 -> "You opened ${top.key.displayName} once today."
            else -> "You opened ${top.key.displayName} ${top.value} times today."
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val rangeStats: StateFlow<RangeStats?> =
        combine(rangeDays, today, settings.map { it.enabledPackages() }.distinctUntilChanged()) { n, d, pk -> Triple(n, d, pk) }
            .flatMapLatest { (n, d, pk) ->
                sessionDao.observeBetween(startMs(d.minusDays(n - 1L)), startMs(d.plusDays(1))).map { rows ->
                    val list = rows.filter { it.packageName in pk }.map { it.toSlice() }
                    if (list.isEmpty()) null else UsageAnalytics.compute(list, d, n, zone)
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val rangeCounts: StateFlow<Map<Platform, Int>> =
        combine(rangeDays, today) { n, d -> d.minusDays(n - 1L) to d }
            .flatMapLatest { (start, end) ->
                countDao.observeBetween(start.toString(), end.toString())
            }
            .map { rows: List<ShortCountEntity> ->
                rows.groupBy { it.platform }.mapNotNull { (name, list) ->
                    Platform.entries.firstOrNull { it.name == name }?.let { it to list.sumOf { r: ShortCountEntity -> r.count } }
                }.toMap()
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val recentSessions: StateFlow<List<SessionEntity>> = sessionDao.observeRecent(20)  // last 20 video-session records
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun update(block: (SettingsState) -> SettingsState) = container.settings.update(block)

    /** Re-reads real permission/service state (e.g. after returning from Settings) and syncs if allowed. */
    fun refresh() {
        _hasUsageAccess.value = UsageAccess.isGranted(getApplication())
        _counterEnabled.value = CounterAccess.isEnabled(getApplication())
        today.value = LocalDate.now() // midnight rollover while the app stayed alive
        if (_hasUsageAccess.value) viewModelScope.launch {
            try {
                container.coordinator.sync(System.currentTimeMillis())
                _error.value = null
            } catch (e: Exception) {
                _error.value = "Couldn't read usage data. Check Usage Access in Profile to start recording again."
            }
        }
    }

    /** Deletes Scrollivo's own records. Android's own usage history is untouched; sync restarts from now. */
    fun deleteAllData() = viewModelScope.launch {
        sessionDao.deleteAll()
        countDao.deleteAll()
        container.prefs.edit().putLong(TrackingCoordinator.KEY_LAST_SYNC, System.currentTimeMillis()).apply()
        CounterControl.requestReset()
    }

    private fun SessionEntity.toSlice() = SessionSlice(packageName, startMs, endMs, ActivityClass.valueOf(activityClass))
}