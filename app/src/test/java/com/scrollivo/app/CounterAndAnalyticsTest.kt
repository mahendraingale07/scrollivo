package com.scrollivo.app

import com.scrollivo.app.domain.ActivityClass
import com.scrollivo.app.domain.Platform
import com.scrollivo.app.domain.SessionSlice
import com.scrollivo.app.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CounterAndAnalyticsTest {
    private val ig = "com.instagram.android"
    private val tt = "com.zhiliaoapp.musically"
    private val min = 60_000L

    // ---- ShortVideoCounter
    @Test fun firstFeedScrollCountsTwo() = assertEquals(2, ShortVideoCounter().onFeedScroll(ig, 1000))

    @Test fun burstOfEventsFromOneSwipeCountsOnce() {
        val c = ShortVideoCounter()
        c.onFeedScroll(ig, 1000)
        assertEquals(0, c.onFeedScroll(ig, 1100))
        assertEquals(0, c.onFeedScroll(ig, 1300))
        assertEquals(1, c.onFeedScroll(ig, 2000))
    }

    @Test fun switchingAppsStartsNewVisit() {
        val c = ShortVideoCounter()
        c.onFeedScroll(ig, 1000)
        assertEquals(2, c.onFeedScroll(tt, 5000))
    }

    @Test fun resetStartsNewVisit() {
        val c = ShortVideoCounter()
        c.onFeedScroll(ig, 1000); c.reset()
        assertEquals(2, c.onFeedScroll(ig, 9000))
    }

    // ---- FeedRules
    @Test fun instagramMatchesKnownIdOnly() {
        assertTrue(FeedRules.isShortFeedScroll(Platform.INSTAGRAM, listOf("com.instagram.android:id/clips_viewer_view_pager"), emptyList()))
        assertFalse(FeedRules.isShortFeedScroll(Platform.INSTAGRAM, listOf("com.instagram.android:id/feed_list"), listOf("RecyclerView")))
        assertFalse(FeedRules.isShortFeedScroll(Platform.INSTAGRAM, listOf(null), emptyList()))
    }

    @Test fun youtubeScrollEventAloneIsNotEnoughToIdentifyShorts() =
        assertFalse(FeedRules.isShortFeedScroll(Platform.YOUTUBE, listOf("com.google.android.youtube:id/reel_recycler"), emptyList()))

    @Test fun tiktokMatchesPagerClass() {
        assertTrue(FeedRules.isShortFeedScroll(Platform.TIKTOK, emptyList(), listOf("androidx.viewpager.widget.ViewPager")))
        assertFalse(FeedRules.isShortFeedScroll(Platform.TIKTOK, emptyList(), listOf("android.widget.FrameLayout")))
    }

    // ---- UsageAnalytics
    @Test fun nightSessionAcrossMidnightIsSplitIntoDaysAndAllNight() {
        val utc = ZoneId.of("UTC")
        val s = SessionSlice(ig, Instant.parse("2026-06-10T23:30:00Z").toEpochMilli(), Instant.parse("2026-06-11T00:30:00Z").toEpochMilli(), ActivityClass.GENERAL_APP_USAGE)
        val stats = UsageAnalytics.compute(listOf(s), LocalDate.of(2026, 6, 11), 2, utc)
        assertEquals(listOf(30 * min, 30 * min), stats.dailyMs)
        assertEquals(60 * min, stats.totalMs)
        assertEquals(60 * min, stats.dayPartMs[DayPart.NIGHT])
        assertEquals("Night Drifter", UsageAnalytics.pattern(stats)?.name)
    }

    @Test fun averageAndLongestSession() {
        val utc = ZoneId.of("UTC")
        val base = Instant.parse("2026-06-10T10:00:00Z").toEpochMilli()
        val sessions = listOf(
            SessionSlice(ig, base, base + 10 * min, ActivityClass.GENERAL_APP_USAGE),
            SessionSlice(ig, base + 60 * min, base + 80 * min, ActivityClass.GENERAL_APP_USAGE)
        )
        val stats = UsageAnalytics.compute(sessions, LocalDate.of(2026, 6, 10), 1, utc)
        assertEquals(2, stats.sessionCount)
        assertEquals(15 * min, stats.avgSessionMs)
        assertEquals(20 * min, stats.longestSessionMs)
        assertEquals(30 * min, stats.dayPartMs[DayPart.MORNING])
    }

    @Test fun tooLittleDataGivesNoPattern() {
        val utc = ZoneId.of("UTC")
        val base = Instant.parse("2026-06-10T23:00:00Z").toEpochMilli()
        val stats = UsageAnalytics.compute(listOf(SessionSlice(ig, base, base + 5 * min, ActivityClass.GENERAL_APP_USAGE)), LocalDate.of(2026, 6, 10), 1, utc)
        assertNull(UsageAnalytics.pattern(stats))
    }
}
