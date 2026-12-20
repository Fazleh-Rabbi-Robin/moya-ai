package com.robin.moya.features.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.robin.moya.core.ui.components.ActionPill
import com.robin.moya.core.ui.components.ChoiceChips
import com.robin.moya.core.ui.theme.MoyaBg
import com.robin.moya.core.ui.theme.MoyaSurface
import com.robin.moya.core.ui.theme.MoyaText
import com.robin.moya.core.ui.theme.MoyaTextDim
import com.robin.moya.domain.models.VoiceLanguage
import com.robin.moya.features.voice.VoiceViewModel

private val SPEEDS = listOf(0.75f, 1.0f, 1.25f, 1.5f)
private val SPEED_LABELS = listOf("0.75x", "1x", "1.25x", "1.5x")

@Composable
fun SettingsScreen(viewModel: VoiceViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val ui by viewModel.ui.collectAsState()
    var keyInput by remember { mutableStateOf("") }
    var modelInput by remember { mutableStateOf(ui.model) }

    LaunchedEffect(Unit) { viewModel.refreshStatus() }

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
            SettingBlock(
                title = "AI brain",
                subtitle = "Gemini (free tier). Key শুধু এই phone-এ থাকে, GitHub বা কোডে না।",
            ) {
                Text(
                    text = if (ui.hasApiKey) "API key: ${ui.apiKeyHint} ✓" else "API key: নেই",
                    color = MoyaText,
                    fontSize = 13.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text("Gemini API key paste করো") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionPill(
                        label = "Save key",
                        onClick = {
                            viewModel.saveApiKey(keyInput)
                            keyInput = ""
                        },
                    )
                    ActionPill(
                        label = "Get free key",
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")),
                                )
                            }
                        },
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = modelInput,
                    onValueChange = { modelInput = it },
                    label = { Text("Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionPill(label = "Save model", onClick = { viewModel.saveModel(modelInput) })
                    ActionPill(
                        label = if (ui.aiTesting) "Testing…" else "Test AI",
                        onClick = viewModel::testAi,
                    )
                }
                val testResult = ui.aiTestResult
                if (testResult != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = testResult, color = MoyaTextDim, fontSize = 13.sp)
                }
            }

            SettingBlock(title = "Language", subtitle = "Moya যে ভাষায় শুনবে। Banglish বললে বাংলা select রাখো।") {
                ChoiceChips(
                    options = VoiceLanguage.entries.map { it.label },
                    selectedIndex = ui.language.ordinal,
                    onSelect = { viewModel.setLanguage(VoiceLanguage.entries[it]) },
                )
            }

            SettingBlock(title = "Speech speed", subtitle = "Moya কত দ্রুত বলবে") {
                ChoiceChips(
                    options = SPEED_LABELS,
                    selectedIndex = SPEEDS.indexOf(ui.speechRate).coerceAtLeast(1),
                    onSelect = { viewModel.setSpeechRate(SPEEDS[it]) },
                )
            }

            SettingBlock(title = "Voice check", subtitle = "এই phone-এ কী কী কাজ করছে") {
                val s = ui.engineStatus
                StatusLine("Speech recognition", s?.recognition)
                StatusLine("বাংলা voice (TTS)", s?.banglaVoice)
                StatusLine("English voice (TTS)", s?.englishVoice)
                if (ui.lastError.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "Last error: ${ui.lastError}", color = MoyaTextDim, fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionPill(label = "Test voice", onClick = viewModel::testVoice)
                    ActionPill(label = "Check again", onClick = viewModel::refreshStatus)
                }
                Spacer(modifier = Modifier.height(8.dp))
                ActionPill(
                    label = "Phone voice settings",
                    onClick = {
                        runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
                            .onFailure {
                                runCatching {
                                    context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
                                }
                            }
                    },
                )
            }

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
                "Gemini free tier: no cost, but Google may use free-tier content to improve its products. " +
                    "Your words are sent to Google. A paid API is never switched on without your approval.",
                null,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Moya AI v0.4.0 (Phase 4)",
                color = MoyaTextDim,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatusLine(label: String, ok: Boolean?) {
    val mark = when (ok) {
        true -> "✓ available"
        false -> "✗ not available"
        null -> "… checking"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Text(text = label, color = MoyaText, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(text = mark, color = MoyaTextDim, fontSize = 13.sp)
    }
}

@Composable
private fun SettingBlock(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MoyaSurface)
            .padding(16.dp),
    ) {
        Text(text = title, color = MoyaText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = subtitle, color = MoyaTextDim, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(10.dp))
        content()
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
