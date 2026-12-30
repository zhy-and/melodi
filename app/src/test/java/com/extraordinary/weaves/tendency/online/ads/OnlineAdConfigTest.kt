package com.extraordinary.weaves.tendency.online.ads

import com.extraordinary.interstings.studios.utils.*
import com.extraordinary.interstings.studios.goodads.shouldPreferTopOn
import org.junit.Assert.*
import org.junit.Test

class OnlineAdConfigTest {
    private fun fixture() = OnlineAdConfig(setOf(101L, 102L), setOf(201L, 202L))

    @Test fun eachAssignedScenarioRequiresItsOwnEnabledConfig() {
        for (slot in OnlineAd.entries) {
            val config = OnlineAdConfig()
            val id = slot.requestId
            val native = slot.format == OnlineAd.Format.BANNER
            val type = if (native) "Native" else "Interstitial"
            fun unit() = if (native) config.banner(id) else config.interstitial(id)
            assertEquals("", unit())
            config.record(id, type, slot.name, "0", "0")
            assertEquals(slot.name, unit())
            for (other in OnlineAd.entries.filter { it.requestId != id }) {
                assertEquals("", config.banner(other.requestId))
                assertEquals("", config.interstitial(other.requestId))
            }
            config.record(id, type, slot.name, "1", "0")
            assertEquals("", unit())
        }
    }

    @Test fun topOnPreferenceFollowsTheAdMobImpressionThreshold() {
        assertFalse(shouldPreferTopOn(0, 5))
        assertFalse(shouldPreferTopOn(2, 1))
        assertTrue(shouldPreferTopOn(2, 2))
        assertTrue(shouldPreferTopOn(2, 3))
        assertTrue(shouldPreferTopOn(999, 0))
    }

    @Test fun localConfigCannotEnableAnOnlinePlacement() {
        val config = OnlineAdConfig()
        config.record(homeBanner(), "Native", "local", "0", "0")
        config.record(playViewsInter(), "Interstitial", "local", "0", "0")
        config.record(homeTopOnInter(), "Interstitial", "1", "0", "0")
        config.record(0L, "Interstitial", "1", "0", "0")
        assertEquals("", config.banner(homeBanner()))
        assertEquals("", config.interstitial(playViewsInter()))
        assertEquals("", config.interstitial(homeTopOnInter()))
    }

    @Test fun aUnitRequiresAnEnabledMatchingRowInTheLatestResponse() {
        val config = fixture()
        config.record(201L, "Interstitial", "play", "0", "0")
        config.record(101L, "Native", "home", "0", "0")
        assertEquals("play", config.interstitial(201L))
        assertEquals("home", config.banner(101L))
        assertEquals("", config.banner(102L))
        assertEquals("", config.interstitial(202L))
        assertEquals("", config.interstitial(101L))
        assertEquals("", fixture().interstitial(201L))
        config.record(201L, "Interstitial", "play", "1", "0")
        config.record(101L, "Native", "home", "0", "1")
        assertEquals("", config.interstitial(201L))
        assertEquals("", config.banner(101L))
    }

    @Test fun malformedOrUnassignedUnitsCannotEnableAds() {
        val config = fixture()
        config.record(201L, "Interstitial", " ", "0", "0")
        config.record(202L, "Native", "wrong-type", "0", "0")
        config.record(101L, "Native", null, "0", "0")
        config.record(102L, "Native", "player", null, "0")
        config.record(0L, "Interstitial", "unassigned", "0", "0")
        assertEquals("", config.interstitial(201L))
        assertEquals("", config.interstitial(202L))
        assertEquals("", config.banner(101L))
        assertEquals("", config.banner(102L))
        assertEquals("", config.interstitial(0L))
    }

    @Test fun localHomeTopOnSwitchDoesNotAffectOnlineInterstitials() {
        val config = fixture()
        config.record(201L, "Interstitial", "player", "0", "0")
        for (status in listOf("0", "1")) {
            config.record(homeTopOnInter(), "Interstitial", "1", status, "0")
            assertEquals("", config.interstitial(homeTopOnInter()))
            assertEquals("player", config.interstitial(201L))
            assertTrue(shouldPreferTopOn(999, 0))
        }
    }
}
