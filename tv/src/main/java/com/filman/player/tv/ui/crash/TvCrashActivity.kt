package com.filman.player.tv.ui.crash

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.filman.player.core.presentation.theme.FilmanTheme
import com.filman.player.tv.MainActivity

/**
 * Ekran awarii - pokazuje stack trace bledu, ktory ubil aplikacje.
 * Uzywany wtedy, gdy nie mamy dostepu do logcata (telewizor).
 */
class TvCrashActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val crash = TvCrashReporter.pending(this)
        if (crash == null) {
            finish()
            return
        }

        setContent {
            FilmanTheme {
                TvCrashScreen(
                    crash = crash,
                    onRestart = {
                        TvCrashReporter.clear(this)
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                        Intent.FLAG_ACTIVITY_CLEAR_TASK
                                )
                            }
                        )
                        finish()
                    },
                    onClose = {
                        TvCrashReporter.clear(this)
                        finishAffinity()
                    }
                )
            }
        }
    }
}
