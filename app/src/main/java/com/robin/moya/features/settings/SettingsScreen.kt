package com.robin.moya.features.settings

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robin.moya.core.ui.theme.MoyaBg
import com.robin.moya.core.ui.theme.MoyaSurface
import com.robin.moya.core.ui.theme.MoyaText
import com.robin.moya.core.ui.theme.MoyaTextDim

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MoyaBg)
            .systemBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MoyaText,
                )
            }
            Text(
                text = "Settings",
                color = MoyaText,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            SettingRow("Language", "বাংলা, English, Banglish: auto detect", "Phase 2")
            SettingRow("Voice", "Bangla and English voice selection", "Phase 2")
            SettingRow("Speech speed", "Normal", "Phase 2")
            SettingRow("Bluetooth", "Headset mic and audio output", "Phase 7")
            SettingRow(
                title = "Notification access",
                subtitle = "Tap to open Android settings and allow Moya",
                badge = null,
                onClick = {
                    context.startActivity(
                        Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                    )
                },
            )
            SettingRow("Memory", "View, edit and delete what Moya remembers", "Phase 6")
            SettingRow(
                "Privacy",
                "Backups off. Notification text is never saved permanently.",
                null,
            )
            SettingRow(
                "API usage",
                "Mock AI only. No internet, no cost. A paid API will never be switched on without your approval.",
                null,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Moya AI v0.1.0 (Phase 1)",
                color = MoyaTextDim,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    badge: String?,
    onClick: (() -> Unit)? = null,
) {
    val base = Modifier
        .fillMaxWidth()
        .padding(top = 10.dp)
        .clip(RoundedCornerShape(18.dp))
        .background(MoyaSurface)
    val clickable = if (onClick != null) base.clickable(onClick = onClick) else base

    Row(
        modifier = clickable.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = MoyaText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, color = MoyaTextDim, fontSize = 13.sp)
        }
        if (badge != null) {
            Text(text = badge, color = MoyaTextDim, fontSize = 12.sp)
        }
    }
}
