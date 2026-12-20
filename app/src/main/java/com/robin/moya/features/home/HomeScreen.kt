package com.robin.moya.features.home

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robin.moya.core.permissions.rememberPermissionStatus
import com.robin.moya.core.ui.components.ActionPill
import com.robin.moya.core.ui.components.ChoiceChips
import com.robin.moya.core.ui.theme.MoyaBg
import com.robin.moya.core.ui.theme.MoyaOk
import com.robin.moya.core.ui.theme.MoyaPrimary
import com.robin.moya.core.ui.theme.MoyaSurface
import com.robin.moya.core.ui.theme.MoyaSurfaceHigh
import com.robin.moya.core.ui.theme.MoyaText
import com.robin.moya.core.ui.theme.MoyaTextDim
import com.robin.moya.core.ui.theme.MoyaWarn
import com.robin.moya.domain.models.ProposedAction
import com.robin.moya.domain.models.Sender
import com.robin.moya.domain.models.VoiceLanguage
import com.robin.moya.domain.models.VoiceState
import com.robin.moya.features.voice.VoiceOrb
import com.robin.moya.features.voice.VoiceViewModel

@Composable
fun HomeScreen(
    viewModel: VoiceViewModel,
    onOpenSettings: () -> Unit,
) {
    val ui by viewModel.ui.collectAsState()
    val perms by rememberPermissionStatus()
    val context = LocalContext.current

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.onMicTapped()
    }

    val onOrbClick = {
        if (!perms.microphone && ui.voice != VoiceState.Speaking) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            viewModel.onMicTapped()
        }
    }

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
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top,
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            VoiceOrb(state = ui.voice, onClick = onOrbClick, orbSize = 200.dp)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = ui.voice.title,
                color = MoyaText,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            val sub = if (ui.voice == VoiceState.Listening && ui.partialText.isNotBlank()) {
                ui.partialText
            } else {
                ui.voice.hintBn
            }
            Text(
                text = sub,
                color = MoyaTextDim,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            val note = ui.message
            if (note != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = note,
                    color = MoyaWarn,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            if (ui.voice == VoiceState.Speaking) {
                Spacer(modifier = Modifier.height(12.dp))
                ActionPill(label = "Stop speaking", onClick = viewModel::stopSpeaking)
            }
            Spacer(modifier = Modifier.height(14.dp))
            ChoiceChips(
                options = VoiceLanguage.entries.map { it.label },
                selectedIndex = ui.language.ordinal,
                onSelect = { viewModel.setLanguage(VoiceLanguage.entries[it]) },
            )
            if (ui.pendingActions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                ProposalCard(
                    actions = ui.pendingActions,
                    onRun = viewModel::runAction,
                    onDismiss = viewModel::dismissAction,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MoyaSurface)
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Recent conversation",
                    color = MoyaText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                if (ui.messages.isNotEmpty()) {
                    Text(
                        text = "Clear",
                        color = MoyaTextDim,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clickable(onClick = viewModel::clearConversation)
                            .padding(4.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (ui.messages.isEmpty()) {
                Text(
                    text = "এখনো কোনো কথোপকথন নেই। Orb tap করে কথা বলো।",
                    color = MoyaTextDim,
                    fontSize = 13.sp,
                )
            } else {
                ui.messages.takeLast(4).forEach { m ->
                    val who = if (m.sender == Sender.User) "তুমি" else "Moya"
                    val color = if (m.sender == Sender.User) MoyaText else MoyaTextDim
                    Text(
                        text = "$who: ${m.text}",
                        color = color,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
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

@Composable
private fun ProposalCard(actions: List<ProposedAction>, onRun: (Int) -> Unit, onDismiss: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MoyaSurfaceHigh)
            .padding(16.dp),
    ) {
        Text(
            text = "Moya-র প্রস্তাব",
            color = MoyaText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        actions.forEachIndexed { index, action ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = action.label, color = MoyaText, fontSize = 14.sp)
                    val detail = action.detail
                    if (detail != null) {
                        Text(
                            text = detail,
                            color = MoyaTextDim,
                            fontSize = 13.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = action.runLabel,
                    color = MoyaText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MoyaPrimary)
                        .clickable { onRun(index) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
                Text(
                    text = "✕",
                    color = MoyaTextDim,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .clickable { onDismiss(index) }
                        .padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "তুমি বাটনে চাপ না দেওয়া পর্যন্ত কিছু চালানো হয় না। কোনো message নিজে থেকে যাবে না।",
            color = MoyaTextDim.copy(alpha = 0.8f),
            fontSize = 11.sp,
        )
    }
}
