package com.extraordinary.weaves.tendency.playbacks.ads

// Album details and new releases share one native scenario.
private const val ALBUM_NATIVE_ID = 2137821395553566721L

internal enum class PlaybacksAd(val format: Format, val requestId: Long) {
    HOME_BANNER(Format.BANNER, 2137821395650035713L),
    SEARCH_HISTORY_BANNER(Format.BANNER, 2137821395679395842L),
    SEARCH_RESULTS_BANNER(Format.BANNER, 2137821395616481281L),
    ARTIST_MORE_BANNER(Format.BANNER, 2137821395582926850L),
    PLAYLIST_BANNER(Format.BANNER, 2137821395515817986L),
    RELEASES_BANNER(Format.BANNER, ALBUM_NATIVE_ID),
    ALBUM_BANNER(Format.BANNER, ALBUM_NATIVE_ID),
    MOOD_BANNER(Format.BANNER, 2137821395708755969L),
    ARTIST_BANNER(Format.BANNER, 2137822328459051010L),
    QUEUE_BANNER(Format.BANNER, 2137822328488411138L),
    PLAYER_BANNER(Format.BANNER, 2137822328425496578L),
    HISTORY_BANNER(Format.BANNER, 2137822328396136450L),
    FAVORITES_BANNER(Format.BANNER, 2137822328517771266L),

    SEARCH_HISTORY_INTER(Format.INTERSTITIAL, 2137823165176561665L),
    SEARCH_RESULTS_INTER(Format.INTERSTITIAL, 2137823165205921793L),
    ARTIST_MORE_INTER(Format.INTERSTITIAL, 2137823165264642049L),
    PLAYLIST_INTER(Format.INTERSTITIAL, 2137823165344333826L),
    RELEASES_INTER(Format.INTERSTITIAL, 2137823165143007233L),
    ALBUM_INTER(Format.INTERSTITIAL, 2137823165319168001L),
    MOOD_INTER(Format.INTERSTITIAL, 2137823165289807873L),
    ARTIST_INTER(Format.INTERSTITIAL, 2137823165235281921L),
    QUEUE_INTER(Format.INTERSTITIAL, 2137825998605328386L),
    PLAYER_INTER(Format.INTERSTITIAL, 2137825998634688514L),
    HISTORY_INTER(Format.INTERSTITIAL, 2137825998680825858L),
    FAVORITES_INTER(Format.INTERSTITIAL, 2137825998752129026L),

    RETURN_ONE(Format.RETURN, 2137825998571773953L),
    RETURN_TWO(Format.RETURN, 2137825998731157506L),
    RETURN_THREE(Format.RETURN, 2137825998705991681L),
    RETURN_FOUR(Format.RETURN, 2137825998659854337L);

    enum class Format { BANNER, INTERSTITIAL, RETURN }

    companion object {
        val bannerIds: Set<Long> = entries.filter { it.format == Format.BANNER }.mapTo(mutableSetOf()) { it.requestId }
        val interstitialIds: Set<Long> = entries.filter {
            it.format == Format.INTERSTITIAL || it.format == Format.RETURN
        }.mapTo(mutableSetOf()) { it.requestId }

        private val returns = entries.filter { it.format == Format.RETURN }

        fun firstAvailableReturn(isLimited: (Long) -> Boolean): PlaybacksAd? =
            returns.firstOrNull { !isLimited(it.requestId) }

        fun pageReturn(page: String): PlaybacksAd? = when (page) {
            // Minty reserves this group for MainPlayer. SecPlayer only has an entry ad.
            "MainPlayer" -> RETURN_ONE
            "MelodiSecMdDetailPage", "MelodiReDetailPage",
            "MelodiSecAlbumDetailPage", "MelodiSecPyDetailView" -> RETURN_TWO
            "SecPlayDlView", "MelodiSecArtistDetailPage", "ArtistMoreInfoView" -> RETURN_THREE
            "MusicSearchHistoryActivity", "MusicSearchActivity",
            "MelodiSecFavPage", "HistoryView" -> RETURN_FOUR
            else -> null
        }
    }
}
