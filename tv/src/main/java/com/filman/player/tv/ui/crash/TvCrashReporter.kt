package com.filman.player.tv.ui.crash

import android.content.Context
import android.util.Log
import java.io.PrintWriter
import java.io.StringWriter

data class TvCrashInfo(
    val summary: String,
    val stackTrace: String,
    val timestampMillis: Long
)

/**
 * Rejestruje bledy, ktore ubijaja aplikacje na TV.
 *
 * Na telewizorze nie ma zwykle dostepu do logcata, wiec zamiast cichej smierci
 * aplikacja pokazuje ekran awarii z pelnym stack trace'em.
 */
object TvCrashReporter {

    private const val TAG = "FilmanCrash"
    private const val PREFS_NAME = "filman_crash"
    private const val KEY_SUMMARY = "summary"
    private const val KEY_TRACE = "trace"
    private const val KEY_TIMESTAMP = "timestamp"

    @Volatile
    private var isHandlingCrash = false

    fun install(context: Context) {
        val appContext = context.applicationContext
        val current = Thread.getDefaultUncaughtExceptionHandler()
        if (current is TvCrashUncaughtExceptionHandler) {
            return
        }
        Thread.setDefaultUncaughtExceptionHandler(
            TvCrashUncaughtExceptionHandler(appContext, current)
        )
    }

    fun save(context: Context, throwable: Throwable) {
        val summary = buildSummary(throwable)
        val trace = buildStackTrace(throwable)

        Log.e(TAG, summary, throwable)

        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SUMMARY, summary)
                .putString(KEY_TRACE, trace)
                .putLong(KEY_TIMESTAMP, System.currentTimeMillis())
                .apply()
        }
    }

    fun pending(context: Context): TvCrashInfo? {
        return runCatching {
            val prefs = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val summary = prefs.getString(KEY_SUMMARY, null) ?: return null
            val trace = prefs.getString(KEY_TRACE, null).orEmpty()
            val timestamp = prefs.getLong(KEY_TIMESTAMP, 0L)
            TvCrashInfo(summary = summary, stackTrace = trace, timestampMillis = timestamp)
        }.getOrNull()
    }

    fun clear(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
        }
    }

    internal fun beginHandling(): Boolean {
        if (isHandlingCrash) {
            return false
        }
        isHandlingCrash = true
        return true
    }

    private fun buildSummary(throwable: Throwable): String {
        val type = throwable::class.java.name
        val message = throwable.message?.takeIf { it.isNotBlank() }
        return if (message != null) "$type: $message" else type
    }

    private fun buildStackTrace(throwable: Throwable): String {
        val writer = StringWriter()
        PrintWriter(writer).use { printWriter ->
            throwable.printStackTrace(printWriter)
        }
        return writer.toString()
    }
}
