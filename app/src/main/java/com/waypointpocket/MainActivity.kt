package com.waypointpocket

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * Skeleton entry point - the WebView dashboard screen lands in the next PR
 * (see .opencode/plan.md). Kept launchable so the build is testable on CI.
 */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val label = TextView(this)
        label.text = getString(R.string.app_name)
        setContentView(label)
    }
}