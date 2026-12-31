package com.extraordinary.weaves.tendency.playbacks.ads

import com.extraordinary.interstings.studios.services.NativeWeavesListener
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerBannerLoaderTest {
    @Test fun interstitialKeepsCachedBannerUntilPlayerResumes() {
        var blocked = true
        var displays = 0
        val loader = PlayerBannerLoader(
            canShow = { !blocked },
            showCached = { displays++; true },
            request = { error("A cached banner should not require another request") }
        )
        loader.refresh()
        assertEquals(0, displays)
        blocked = false
        loader.refresh()
        assertEquals(1, displays)
    }

    @Test fun synchronousCacheHitCannotReenterTheLoadPath() {
        var requests = 0
        var attempts = 0
        val loader = PlayerBannerLoader(
            canShow = { true },
            showCached = { attempts++; false },
            request = {
                assertEquals(1, ++requests)
                it.nativeIsWeavesSuc(true)
            }
        )
        loader.refresh()
        assertEquals(2, attempts)
        assertEquals(1, requests)
    }

    @Test fun lateSuccessWhilePausedWaitsForTheNextRefresh() {
        var resumed = true
        var ready = false
        var attempts = 0
        lateinit var callback: NativeWeavesListener
        val loader = PlayerBannerLoader(
            canShow = { resumed },
            showCached = { attempts++; ready },
            request = { callback = it }
        )
        loader.refresh()
        resumed = false
        ready = true
        callback.nativeIsWeavesSuc(true)
        assertEquals(1, attempts)
        resumed = true
        loader.refresh()
        assertEquals(2, attempts)
    }
}
