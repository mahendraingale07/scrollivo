package com.scrollivo.app.engine

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.scrollivo.app.domain.EventType
import com.scrollivo.app.domain.RawUsageEvent

interface UsageEventSource {
    fun queryEvents(startMs: Long, endMs: Long): List<RawUsageEvent>
}

class AndroidUsageEventSource(context: Context) : UsageEventSource {
    private val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    override fun queryEvents(startMs: Long, endMs: Long): List<RawUsageEvent> {
        val out = mutableListOf<RawUsageEvent>()
        val events = usm.queryEvents(startMs, endMs) ?: return out
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            val type = map(e.eventType) ?: continue
            out += RawUsageEvent(e.packageName ?: "", e.className, e.timeStamp, type)
        }
        return out
    }

    // Raw ints: ACTIVITY_RESUMED/PAUSED share values 1/2 with the deprecated MOVE_TO_* constants,
    // which keeps API 26-28 working. Others are documented UsageEvents.Event constants.
    private fun map(type: Int): EventType? = when (type) {
        1 -> EventType.ACTIVITY_RESUMED
        2 -> EventType.ACTIVITY_PAUSED
        23 -> EventType.ACTIVITY_STOPPED
        16 -> EventType.SCREEN_OFF
        17 -> EventType.KEYGUARD_SHOWN
        26 -> EventType.DEVICE_SHUTDOWN
        27 -> EventType.DEVICE_STARTUP
        else -> null
    }
}
