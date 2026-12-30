package com.extraordinary.weaves.tendency

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackAttributionTest {
    @Test fun organicAndUnknownStayOnLocalHome() {
        assertFalse(PlaybackAttribution.matches(null, null, null))
        assertFalse(PlaybackAttribution.matches("Organic", "other", "0005"))
        assertEquals("other", PlaybackAttribution.source("utm_source=google-play&utm_medium=organic"))
        assertEquals("other", PlaybackAttribution.source(""))
    }

    @Test fun eachConversionSignalCanSelectOnlinePlayback() {
        assertTrue(PlaybackAttribution.matches("Non-organic", null, null))
        assertTrue(PlaybackAttribution.matches(null, "Facebook Ads", null))
        assertTrue(PlaybackAttribution.matches(null, "GoogleAdWords_int", null))
        assertTrue(PlaybackAttribution.matches(null, "GOOGLE", null))
        assertTrue(PlaybackAttribution.matches(null, null, "ad-0006-us"))
    }

    @Test fun installSourceMatchesMelodiPriorityAndCase() {
        assertEquals("facebook", PlaybackAttribution.source("instagram&facebook&gclid"))
        assertEquals("instagram", PlaybackAttribution.source("utm_source=instagram&gclid"))
        assertEquals("gclid", PlaybackAttribution.source("gclid=abc"))
        assertEquals("other", PlaybackAttribution.source("Facebook"))
    }
}
