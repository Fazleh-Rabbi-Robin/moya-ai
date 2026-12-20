package com.robin.moya.features.home

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.lifecycle.viewmodel.compose.viewModel
import com.robin.moya.core.permissions.rememberPermissionStatus
import com.robin.moya.core.ui.theme.MoyaBg
import com.robin.moya.core.ui.theme.MoyaOk
import com.robin.moya.core.ui.theme.MoyaSurface
import com.robin.moya.core.ui.theme.MoyaSurfaceHigh
import com.robin.moya.core.ui.theme.MoyaText
import com.robin.moya.core.ui.theme.MoyaTextDim
import com.robin.moya.core.ui.theme.MoyaWarn
import com.robin.moya.features.voice.VoiceOrb

@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsState()
    val perms by rememberPermissionStatus()
    val context = LocalContext.current
    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* status refreshes automatically when the app resumes */ }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MoyaBg)
            .systemBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Moya AI",
                    color = MoyaText,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(text = "Mojo + Raya", color = MoyaTextDim, fontSize = 13.sp)
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = MoyaText,
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            VoiceOrb(state = state, onClick = viewModel::onMicTapped)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = state.title,
                color = MoyaText,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = state.hintBn, color = MoyaTextDim, fontSize = 15.sp)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Preview mode: voice engine আসছে Phase 2-তে",
                color = MoyaTextDim.copy(alpha = 0.7f),
                fontSize = 12.sp,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MoyaSurface)
                .padding(16.dp),
        ) {
            Text(
                text = "Recent conversation",
                color = MoyaText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "এখনো কোনো কথোপকথন নেই। Moya-র সাথে প্রথম কথা বলো।",
                color = MoyaTextDim,
                fontSize = 13.sp,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PermissionChip(
                label = "Microphone",
                granted = perms.microphone,
                onClick = {
                    if (!perms.microphone) micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
            )
            PermissionChip(
                label = "Notification access",
                granted = perms.notificationAccess,
                onClick = {
                    context.startActivity(
                        Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                    )
                },
            )
        }
    }
}

@Composable
private fun PermissionChip(label: String, granted: Boolean, onClick: () -> Unit) {
    val dot = if (granted) MoyaOk else MoyaWarn
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MoyaSurfaceHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dot),
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = if (granted) "$label: on" else "$label: off",
            color = MoyaText,
            fontSize = 12.sp,
        )
    }
}
