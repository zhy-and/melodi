package com.extraordinary.weaves.tendency.playbacks.ads

/** Built from one complete response. Never infer an enabled slot from a shared SDK cache. */
internal class PlaybacksAdConfig(
    private val bannerIds: Set<Long> = PlaybacksAd.bannerIds,
    private val interstitialIds: Set<Long> = PlaybacksAd.interstitialIds
) {
    private val units = mutableMapOf<Long, String>()

    fun record(id: Long, type: String?, unit: String?, enabled: String?, adsStatus: String?) {
        if (id <= 0L) return
        val active = enabled == "0" && adsStatus == "0" && !unit.isNullOrBlank()
        val matches = when (type) {
            "Native" -> id in bannerIds
            "Interstitial" -> id in interstitialIds
            else -> false
        }
        if (active && matches && unit != "1") units[id] = unit.orEmpty().trim()
        else units.remove(id)
    }

    fun banner(id: Long) = if (id in bannerIds) units[id].orEmpty() else ""
    fun interstitial(id: Long) = if (id in interstitialIds) units[id].orEmpty() else ""
}
