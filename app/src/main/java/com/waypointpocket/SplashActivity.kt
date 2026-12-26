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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        val delay = if (Prefs(this).splashEnabled) SPLASH_MS else 0L
        Handler(Looper.getMainLooper()).postDelayed({ route() }, delay)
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