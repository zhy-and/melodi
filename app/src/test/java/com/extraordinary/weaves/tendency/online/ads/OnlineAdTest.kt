package com.extraordinary.weaves.tendency.online.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineAdTest {
    @Test fun onlyAlbumAndReleasesShareANativeSlot() {
        val slots = OnlineAd.entries
        assertEquals(13, slots.count { it.format == OnlineAd.Format.BANNER })
        assertEquals(12, slots.count { it.format == OnlineAd.Format.INTERSTITIAL })
        assertEquals(4, slots.count { it.format == OnlineAd.Format.RETURN })
        assertEquals(29, slots.size) // 13 native views (12 IDs), 12 entries and 4 returns
        assertTrue(OnlineAd.bannerIds.intersect(OnlineAd.interstitialIds).isEmpty())
        assertTrue(slots.all { it.requestId > 0 })
        assertEquals(12, OnlineAd.bannerIds.size)
        assertEquals(16, OnlineAd.interstitialIds.size)
        assertEquals(OnlineAd.ALBUM_BANNER.requestId, OnlineAd.RELEASES_BANNER.requestId)
        for (banner in slots.filter { it.format == OnlineAd.Format.BANNER && it != OnlineAd.HOME_BANNER }) {
            val entry = OnlineAd.valueOf(banner.name.removeSuffix("_BANNER") + "_INTER")
            assertTrue(entry.requestId in OnlineAd.interstitialIds)
        }
    }

    @Test fun homeTriesAssignedReturnGroupsInOrderBeforeFallingThrough() {
        val groups = listOf(OnlineAd.RETURN_ONE, OnlineAd.RETURN_TWO, OnlineAd.RETURN_THREE, OnlineAd.RETURN_FOUR)
        for (remaining in 0..groups.size) {
            val visited = mutableListOf<Long>()
            val result = OnlineAd.firstAvailableReturn {
                visited.add(it)
                visited.size <= remaining
            }
            assertEquals(groups.getOrNull(remaining), result)
            assertEquals(groups.take(remaining + 1).map { it.requestId }, visited)
        }
    }

    @Test fun backGroupsMatchThePageTriggers() {
        val pages = mapOf(
            OnlineAd.RETURN_ONE to listOf("MainPlayer"),
            OnlineAd.RETURN_TWO to listOf("MelodiSecMdDetailPage", "MelodiReDetailPage",
                "MelodiSecAlbumDetailPage", "MelodiSecPyDetailView"),
            OnlineAd.RETURN_THREE to listOf("SecPlayDlView", "MelodiSecArtistDetailPage", "ArtistMoreInfoView"),
            OnlineAd.RETURN_FOUR to listOf("MusicSearchHistoryActivity", "MusicSearchActivity",
                "MelodiSecFavPage", "HistoryView")
        )
        pages.forEach { (ad, names) -> names.forEach { assertEquals(ad, OnlineAd.pageReturn(it)) } }
        listOf("MelodiSecMainPage", "SecPlayer", "SpecialAbout", "Privacys").forEach {
            assertNull(OnlineAd.pageReturn(it))
        }
    }
}
