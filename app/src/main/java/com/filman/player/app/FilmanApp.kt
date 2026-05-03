package com.filman.player.app

import android.app.Application
import com.filman.player.core.i18n.ensureDefaultAppLanguage
import com.google.android.gms.cast.framework.CastContext
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class FilmanApp : Application() {

    override fun onCreate() {
        super.onCreate()
        ensureDefaultAppLanguage()
        runCatching {
            CastContext.getSharedInstance(this)
        }
    }
}
