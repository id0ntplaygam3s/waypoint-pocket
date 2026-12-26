package com.waypointpocket

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.waypointpocket.core.Prefs

/**
 * The launcher's brief branded beat (docs/decisions.md D12): the
 * circle-W on the app background for a moment, then the real first
 * screen - setup on a first run, the dashboard otherwise. Toggleable
 * in Settings; with the splash off this routes straight through,
 * invisibly (the window background is the same colour as both
 * targets).
 */
class SplashActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Prefs(this).splashEnabled) {
            setContentView(R.layout.activity_splash)
            handler.postDelayed({ route() }, SPLASH_MS)
        } else {
            // No beat to show: route during onCreate and keep the
            // window content-free, so the only frame is the shared
            // background colour and the pass-through stays invisible
            // (D12).
            route()
        }
    }

    override fun onDestroy() {
        // A config change during the beat recreates this activity: the
        // dead instance's pending route must not launch a second first
        // screen on top of the live one.
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun route() {
        val target = if (Prefs(this).serverUrl == null) {
            SetupActivity::class.java
        } else {
            MainActivity::class.java
        }
        startActivity(Intent(this, target))
        finish()
    }

    companion object {
        private const val SPLASH_MS = 450L
    }
}