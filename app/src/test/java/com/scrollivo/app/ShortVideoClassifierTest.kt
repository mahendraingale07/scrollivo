package com.scrollivo.app

import com.scrollivo.app.domain.*
import com.scrollivo.app.engine.ShortVideoClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ShortVideoClassifierTest {
    private val c = ShortVideoClassifier()
    private fun session(pkg: String, durSec: Long, reconstructed: Boolean = false) =
        ReconstructedSession(pkg, 0, durSec * 1000, !reconstructed, false, reconstructed, emptySet())

    @Test fun instagramAndYoutubeAreNeverShortVideo() {
        for (pkg in listOf("com.instagram.android", "com.google.android.youtube")) {
            val r = c.classify(session(pkg, 3600))
            assertEquals(ActivityClass.GENERAL_APP_USAGE, r.activityClass)
        }
    }

    @Test fun confirmedIsNeverProducedInV1() {
        for (pkg in Platform.allPackages) for (d in listOf(5L, 30L, 600L)) {
            assertNotEquals(ActivityClass.CONFIRMED_SHORT_VIDEO, c.classify(session(pkg, d)).activityClass)
        }
    }

    @Test fun longTiktokIsProbableMedium() {
        val r = c.classify(session("com.zhiliaoapp.musically", 120))
        assertEquals(ActivityClass.PROBABLE_SHORT_VIDEO, r.activityClass)
        assertEquals(Confidence.MEDIUM, r.confidence)
    }

    @Test fun reconstructedSessionsLoseConfidence() {
        val r = c.classify(session("com.zhiliaoapp.musically", 120, reconstructed = true))
        assertEquals(Confidence.LOW, r.confidence)
    }

    @Test fun briefTiktokOpenIsGeneral() {
        assertEquals(ActivityClass.GENERAL_APP_USAGE, c.classify(session("com.zhiliaoapp.musically", 8)).activityClass)
    }

    @Test fun unknownPackageIsUnknown() {
        val r = c.classify(session("com.other", 60))
        assertEquals(ActivityClass.UNKNOWN, r.activityClass)
        assertEquals(Confidence.NONE, r.confidence)
    }
}
