package com.filman.player.tv

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.filman.player.core.i18n.ensureDefaultAppLanguage
import com.filman.player.tv.ui.crash.TvCrashReporter
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Named
import coil3.request.crossfade

@HiltAndroidApp
class FilmanTvApp : Application(), SingletonImageLoader.Factory {

    @Inject
    @Named("main")
    lateinit var okHttpClient: OkHttpClient

    override fun onCreate() {
        super.onCreate()
        TvCrashReporter.install(this)
        ensureDefaultAppLanguage()
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .crossfade(true)
            .components {
                add(coil3.network.okhttp.OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
            }
            .build()
    }
}
