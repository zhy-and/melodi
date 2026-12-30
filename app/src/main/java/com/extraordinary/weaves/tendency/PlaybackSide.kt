package com.extraordinary.weaves.tendency

import android.content.Context
import android.content.Intent
import com.appsflyer.AppsFlyerConversionListener
import com.extraordinary.weaves.tendency.online.second.view.MelodiSecMainPage
import com.extraordinary.weaves.tendency.runtime.NotificationToolbarService
import com.extraordinary.weaves.tendency.widget.MusicPlayerAppWidgetProvider
import com.tencent.mmkv.MMKV

/** Playback attribution is independent of the push/remote-config cohort. */
internal object PlaybackSide : AppsFlyerConversionListener {
    private const val ONLINE = "is_non_organic"

    val isOnline: Boolean
        get() = MMKV.defaultMMKV().getBoolean(ONLINE, false)

    fun home(context: Context): Intent =
        Intent(context, if (isOnline) MelodiSecMainPage::class.java else HomeActivity::class.java)

    fun recordReferrer(referrer: String) {
//        //todo 记得删掉 临时去b面
//        selectOnline()
//        //todo
        if (referrer.isEmpty()) return
        val source = PlaybackAttribution.source(referrer)
        MMKV.defaultMMKV().putString("google_refer_source", source)
        if (source != "other") selectOnline()
    }

    override fun onConversionDataSuccess(data: Map<String, Any>) {
        val status = data["af_status"] as? String
        val source = data["media_source"] as? String
        val campaign = data["campaign"] as? String
        MMKV.defaultMMKV().apply {
            putString("af_status", status)
            putString("af_media_source", source)
            putString("af_campaign", campaign)
        }
        if (PlaybackAttribution.matches(status, source, campaign)) selectOnline()
    }

    @Synchronized
    private fun selectOnline() {
        if (isOnline) return
        MMKV.defaultMMKV().putBoolean(ONLINE, true)
        // Refresh outstanding shortcuts that were created before attribution arrived.
        com.extraordinary.weaves.tendency.application.GlobalMusApp.instance?.let {
            MusicPlayerAppWidgetProvider.refreshAll(it)
            NotificationToolbarService.refreshIfRunning(it)
        }
    }

    override fun onConversionDataFail(errorMessage: String?) = Unit
    override fun onAppOpenAttribution(data: MutableMap<String, String>?) = Unit
    override fun onAttributionFailure(errorMessage: String?) = Unit
}

internal object PlaybackAttribution {
    fun source(referrer: String): String =
        listOf("facebook", "instagram", "gclid").firstOrNull { it in referrer } ?: "other"

    fun matches(status: String?, source: String?, campaign: String?): Boolean =
        status == "Non-organic" ||
            source?.contains("facebook", ignoreCase = true) == true ||
            source?.contains("google", ignoreCase = true) == true ||
            campaign?.contains("0006") == true
}
