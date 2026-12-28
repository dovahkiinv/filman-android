package com.filman.player.tv.ui.crash

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log

internal class TvCrashUncaughtExceptionHandler(
    private val context: Context,
    private val previousHandler: Thread.UncaughtExceptionHandler?
) : Thread.UncaughtExceptionHandler {

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        if (!TvCrashReporter.beginHandling()) {
            previousHandler?.uncaughtException(thread, throwable)
            return
        }

        TvCrashReporter.save(context, throwable)

        // Pokazujemy ekran awarii zamiast natychmiastowego ubicia procesu,
        // zeby uzytkownik mogl zobaczyc stack trace bez dostepu do logcata.
        runCatching {
            Handler(Looper.getMainLooper()).post {
                runCatching {
                    context.startActivity(
                        Intent(context, TvCrashActivity::class.java).apply {
                            addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                            )
                        }
                    )
                }.onFailure { error ->
                    Log.e("FilmanCrash", "Nie mozna uruchomic ekranu awarii", error)
                }
            }
        }

        Log.e("FilmanCrash", "Aplikacja TV przekazuje sterowanie do ekranu awarii", throwable)
    }
}
