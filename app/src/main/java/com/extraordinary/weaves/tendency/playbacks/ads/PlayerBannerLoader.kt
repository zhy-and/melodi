package com.extraordinary.weaves.tendency.playbacks.ads

import com.extraordinary.interstings.studios.services.NativeWeavesListener

internal class PlayerBannerLoader(
    private val canShow: () -> Boolean,
    private val showCached: () -> Boolean,
    private val request: (NativeWeavesListener) -> Unit
) : NativeWeavesListener {
    fun refresh() {
        if (canShow() && !showCached()) request(this)
    }

    override fun nativeIsWeavesSuc(sucFlag: Boolean) {
        // Cache hits can call back synchronously. Try to bind once, never load
        // again here, even if an interstitial has just covered the player.
        if (sucFlag && canShow()) showCached()
    }
}
