package com.extraordinary.weaves.tendency.playbacks.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybacksAdTest {
    @Test fun onlyAlbumAndReleasesShareANativeSlot() {
        val slots = PlaybacksAd.entries
        assertEquals(13, slots.count { it.format == PlaybacksAd.Format.BANNER })
        assertEquals(12, slots.count { it.format == PlaybacksAd.Format.INTERSTITIAL })
        assertEquals(4, slots.count { it.format == PlaybacksAd.Format.RETURN })
        assertEquals(29, slots.size) // 13 native views (12 IDs), 12 entries and 4 returns
        assertTrue(PlaybacksAd.bannerIds.intersect(PlaybacksAd.interstitialIds).isEmpty())
        assertTrue(slots.all { it.requestId > 0 })
        assertEquals(12, PlaybacksAd.bannerIds.size)
        assertEquals(16, PlaybacksAd.interstitialIds.size)
        assertEquals(PlaybacksAd.ALBUM_BANNER.requestId, PlaybacksAd.RELEASES_BANNER.requestId)
        for (banner in slots.filter { it.format == PlaybacksAd.Format.BANNER && it != PlaybacksAd.HOME_BANNER }) {
            val entry = PlaybacksAd.valueOf(banner.name.removeSuffix("_BANNER") + "_INTER")
            assertTrue(entry.requestId in PlaybacksAd.interstitialIds)
        }
    }

    @Test fun homeTriesAssignedReturnGroupsInOrderBeforeFallingThrough() {
        val groups = listOf(PlaybacksAd.RETURN_ONE, PlaybacksAd.RETURN_TWO, PlaybacksAd.RETURN_THREE, PlaybacksAd.RETURN_FOUR)
        for (remaining in 0..groups.size) {
            val visited = mutableListOf<Long>()
            val result = PlaybacksAd.firstAvailableReturn {
                visited.add(it)
                visited.size <= remaining
            }
            assertEquals(groups.getOrNull(remaining), result)
            assertEquals(groups.take(remaining + 1).map { it.requestId }, visited)
        }
    }

    @Test fun backGroupsMatchThePageTriggers() {
        val pages = mapOf(
            PlaybacksAd.RETURN_ONE to listOf("MainPlayer"),
            PlaybacksAd.RETURN_TWO to listOf("MelodiSecMdDetailPage", "MelodiReDetailPage",
                "MelodiSecAlbumDetailPage", "MelodiSecPyDetailView"),
            PlaybacksAd.RETURN_THREE to listOf("SecPlayDlView", "MelodiSecArtistDetailPage", "ArtistMoreInfoView"),
            PlaybacksAd.RETURN_FOUR to listOf("MusicSearchHistoryActivity", "MusicSearchActivity",
                "MelodiSecFavPage", "HistoryView")
        )
        pages.forEach { (ad, names) -> names.forEach { assertEquals(ad, PlaybacksAd.pageReturn(it)) } }
        listOf("MelodiSecMainPage", "SecPlayer", "SpecialAbout", "Privacys").forEach {
            assertNull(PlaybacksAd.pageReturn(it))
        }
    }
}
