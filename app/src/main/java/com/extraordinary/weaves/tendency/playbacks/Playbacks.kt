package com.extraordinary.weaves.tendency.playbacks

import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.edit
import coil.ImageLoader
import coil.disk.DiskCache
import com.extraordinary.weaves.tendency.playbacks.cons.ContentCountryKey
import com.extraordinary.weaves.tendency.playbacks.cons.ContentLanguageKey
import com.extraordinary.weaves.tendency.playbacks.cons.CountryCodeToName
import com.extraordinary.weaves.tendency.playbacks.cons.InnerTubeCookieKey
import com.extraordinary.weaves.tendency.playbacks.cons.LanguageCodeToName
import com.extraordinary.weaves.tendency.playbacks.cons.MaxImageCacheSizeKey
import com.extraordinary.weaves.tendency.playbacks.cons.ProxyEnabledKey
import com.extraordinary.weaves.tendency.playbacks.cons.ProxyTypeKey
import com.extraordinary.weaves.tendency.playbacks.cons.ProxyUrlKey
import com.extraordinary.weaves.tendency.playbacks.cons.SYSTEM_DEFAULT
import com.extraordinary.weaves.tendency.playbacks.cons.UseLoginForBrowse
import com.extraordinary.weaves.tendency.playbacks.cons.VisitorDataKey
import com.extraordinary.weaves.tendency.playbacks.extensions.toEnum
import com.extraordinary.weaves.tendency.playbacks.extensions.toInetSocketAddress
import com.extraordinary.weaves.tendency.playbacks.utils.dataStore
import com.extraordinary.weaves.tendency.playbacks.utils.get
import com.zionhuang.innertube.MelodiMusicBe
import com.zionhuang.innertube.models.YouTubeLocale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.net.Proxy
import java.util.Locale

fun Context.newPlaybacksImageLoader() = ImageLoader.Builder(this)
    .crossfade(true)
    .respectCacheHeaders(false)
    .allowHardware(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
    .diskCache(
        DiskCache.Builder()
            .directory(cacheDir.resolve("coil"))
            .maxSizeBytes((dataStore[MaxImageCacheSizeKey] ?: 512) * 1024 * 1024L)
            .build()
    )
    .build()

/** Initialise the playback client once, including when Android restores the playback service. */
object Playbacks {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    @Synchronized
    fun start(context: Context) {
        if (started) return
        started = true
        context.applicationContext.configure()
    }

    private fun Context.configure() {
        val locale = Locale.getDefault()
        val languageTag = locale.toLanguageTag().replace("-Hant", "") // replace zh-Hant-* to zh-*
        MelodiMusicBe.locale = YouTubeLocale(
            gl = dataStore[ContentCountryKey]?.takeIf { it != SYSTEM_DEFAULT }
                ?: locale.country.takeIf { it in CountryCodeToName }
                ?: "US",
            hl = dataStore[ContentLanguageKey]?.takeIf { it != SYSTEM_DEFAULT }
                ?: locale.language.takeIf { it in LanguageCodeToName }
                ?: languageTag.takeIf { it in LanguageCodeToName }
                ?: "en"
        )
//        if (languageTag == "zh-TW") {
//            KuGou.useTraditionalChinese = true
//        }

        if (dataStore[ProxyEnabledKey] == true) {
            try {
                MelodiMusicBe.proxy = Proxy(
                    dataStore[ProxyTypeKey].toEnum(defaultValue = Proxy.Type.HTTP),
                    dataStore[ProxyUrlKey]!!.toInetSocketAddress()
                )
            } catch (e: Exception) {
//                Toast.makeText(this, "Failed to parse proxy url.", LENGTH_SHORT).show()
//                reportException(e)
            }
        }

        if (dataStore[UseLoginForBrowse] == true) {
            MelodiMusicBe.useLoginForBrowse = true
        }

        scope.launch {
            dataStore.data
                .map { it[VisitorDataKey] }
                .distinctUntilChanged()
                .collect { visitorData ->
                    MelodiMusicBe.visitorData = visitorData
                        ?.takeIf { it != "null" } // Previously visitorData was sometimes saved as "null" due to a bug
                        ?: MelodiMusicBe.visitorData().getOrNull()?.also { newVisitorData ->
                            dataStore.edit { settings ->
                                settings[VisitorDataKey] = newVisitorData
                            }
                        } ?: MelodiMusicBe.DEFAULT_VISITOR_DATA
                }
        }
        scope.launch {
            dataStore.data
                .map { it[InnerTubeCookieKey] }
                .distinctUntilChanged()
                .collect { cookie ->
                    MelodiMusicBe.cookie = cookie
                }
        }
    }
}
