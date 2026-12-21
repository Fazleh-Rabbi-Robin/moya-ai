package com.robin.moya

import android.Manifest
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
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
}
