package com.robin.moya

import android.Manifest
import android.app.KeyguardManager
import android.content.Intent
import android.view.WindowManager
import android.content.pm.PackageManager
import android.graphics.Color
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.robin.moya.data.preferences.BubblePrefs
import com.robin.moya.services.bubble.BubbleService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.robin.moya.core.navigation.MoyaNavHost
import com.robin.moya.core.ui.theme.MoyaTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_UNLOCK = "moya_unlock"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        handleUnlock(intent)
        setContent {
            MoyaTheme {
                MoyaNavHost()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Bring the floating bubble back after the process was killed, if the person wants it.
        val micOk = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (BubblePrefs(this).enabled && micOk && Settings.canDrawOverlays(this) && !BubbleService.running) {
            BubbleService.start(this)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleUnlock(intent)
    }

    /** Wake the screen and show the phone's own unlock prompt. We never see or store the PIN. */
    private fun handleUnlock(intent: Intent?) {
        val i = intent ?: return
        if (!i.getBooleanExtra(EXTRA_UNLOCK, false)) return
        i.removeExtra(EXTRA_UNLOCK)
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        val km = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        if (!km.isKeyguardLocked) {
            moveTaskToBack(true)
            return
        }
        km.requestDismissKeyguard(
            this,
            object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() {
                    moveTaskToBack(true)
                }
            },
        )
    }
}
