package com.scrollivo.app

import com.scrollivo.app.domain.Platform
import com.scrollivo.app.engine.PlatformPresentation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlatformPresentationTest {
    private val allPlatforms = Platform.entries

    @Test fun registryDefinesAllFiveSupportedAppsAndFeedNames() {
        assertEquals(
            setOf(Platform.INSTAGRAM, Platform.YOUTUBE, Platform.TIKTOK, Platform.SNAPCHAT, Platform.FACEBOOK),
            Platform.entries.toSet()
        )
        assertEquals("Instagram Reels", Platform.INSTAGRAM.feedName)
        assertEquals("YouTube Shorts", Platform.YOUTUBE.feedName)
        assertEquals("Snapchat Spotlight", Platform.SNAPCHAT.feedName)
        assertTrue(Platform.FACEBOOK.packages.contains("com.facebook.katana"))
        assertTrue(Platform.TIKTOK.packages.contains("com.zhiliaoapp.musically"))
    }

    @Test fun installedPackageMatchingExcludesUnavailablePlatformsAndSupportsTikTokVariant() {
        val installed = Platform.installedPackages(
            setOf("com.instagram.android", "com.ss.android.ugc.trill", "com.snapchat.android")
        )

        assertEquals(setOf(Platform.INSTAGRAM, Platform.TIKTOK, Platform.SNAPCHAT), installed.keys)
        assertEquals(setOf("com.ss.android.ugc.trill"), installed[Platform.TIKTOK])
        assertFalse(Platform.FACEBOOK in installed)
        assertFalse(Platform.YOUTUBE in installed)
    }

    @Test fun homeShowsEligibleZeroCountsAndSortsByCountThenName() {
        val result = PlatformPresentation.home(
            installedPlatforms = allPlatforms,
            enabledPlatforms = allPlatforms.filter { it != Platform.FACEBOOK },
            counts = mapOf(
                Platform.INSTAGRAM to 8,
                Platform.YOUTUBE to 8,
                Platform.SNAPCHAT to 2,
                Platform.TIKTOK to 0,
                Platform.FACEBOOK to 99
            )
        )

        assertEquals(
            listOf(Platform.INSTAGRAM, Platform.YOUTUBE, Platform.SNAPCHAT, Platform.TIKTOK),
            result.map { it.platform }
        )
        assertEquals(0, result.last().count)
        assertFalse(result.any { it.platform == Platform.FACEBOOK })
    }

    @Test fun popupContainsOnlyInstalledEnabledPositiveCountsInDescendingOrder() {
        val installed = listOf(Platform.INSTAGRAM, Platform.YOUTUBE, Platform.SNAPCHAT, Platform.FACEBOOK)
        val enabled = listOf(Platform.INSTAGRAM, Platform.YOUTUBE, Platform.SNAPCHAT)
        val result = PlatformPresentation.popup(
            installedPlatforms = installed,
            enabledPlatforms = enabled,
            counts = mapOf(
                Platform.INSTAGRAM to 12,
                Platform.YOUTUBE to 5,
                Platform.SNAPCHAT to 0,
                Platform.FACEBOOK to 3,
                Platform.TIKTOK to 22
            )
        )

        assertEquals(listOf(Platform.INSTAGRAM, Platform.YOUTUBE), result.map { it.platform })
        assertEquals(listOf(12, 5), result.map { it.count })
    }

    @Test fun popupAutomaticallyReflectsNewPlatformCountsAndCombinedTotalUsesEligiblePlatforms() {
        val installed = listOf(Platform.INSTAGRAM, Platform.YOUTUBE, Platform.SNAPCHAT)
        val enabled = installed
        val firstCounts = mapOf(Platform.INSTAGRAM to 12, Platform.YOUTUBE to 5)
        val updatedCounts = firstCounts + (Platform.SNAPCHAT to 3)

        assertEquals(
            listOf(Platform.INSTAGRAM, Platform.YOUTUBE),
            PlatformPresentation.popup(installed, enabled, firstCounts).map { it.platform }
        )
        assertEquals(
            listOf(Platform.INSTAGRAM, Platform.YOUTUBE, Platform.SNAPCHAT),
            PlatformPresentation.popup(installed, enabled, updatedCounts).map { it.platform }
        )
        assertEquals(20, PlatformPresentation.total(installed, enabled, updatedCounts))
    }
}
