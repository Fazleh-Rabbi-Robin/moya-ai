package com.robin.moya.features.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.activity.ComponentActivity
import kotlinx.coroutines.delay
import com.robin.moya.data.preferences.BubblePrefs
import com.robin.moya.services.bubble.BubbleService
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
    var memInput by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) { viewModel.refreshStatus() }

    // Floating bubble state
    val lifecycleOwner = context as ComponentActivity
    var resumeTick by remember { mutableIntStateOf(0) }
    var wantsBubble by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var bubbleOn by remember { mutableStateOf(BubbleService.running) }
    var wakeStatus by remember { mutableStateOf(BubbleService.wakeStatus) }
    val bubblePrefs = remember { BubblePrefs(context) }
    var wakeOn by remember { mutableStateOf(bubblePrefs.wakeEnabled) }
    var wordsInput by remember { mutableStateOf(bubblePrefs.wakeWords) }
    LaunchedEffect(Unit) {
        while (true) {
            bubbleOn = BubbleService.running
            wakeStatus = BubbleService.wakeStatus
            delay(1000)
        }
    }
    val canDraw = remember(resumeTick) { Settings.canDrawOverlays(context) }
    val micGranted = remember(resumeTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun continueEnable() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        if (!Settings.canDrawOverlays(context)) {
            wantsBubble = true
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
                )
            }
            return
        }
        wantsBubble = false
        BubbleService.start(context)
        resumeTick++
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        continueEnable()
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) continueEnable()
    }

    val callPerms = remember(resumeTick) {
        listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE).all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }
    val callLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        resumeTick++
    }

    fun enableBubble() {
        if (!micGranted) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED && Settings.canDrawOverlays(context)
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            continueEnable()
        }
    }

    LaunchedEffect(resumeTick) {
        // Back from the "Display over other apps" screen: finish turning the bubble on.
        if (wantsBubble && Settings.canDrawOverlays(context)) enableBubble()
    }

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

            SettingBlock(
                title = "Floating bubble",
                subtitle = "অন্য app-এর ওপরেও ভাসমান mic। চাপলে Moya শুনবে, drag করলে সরবে, চেপে ধরলে Moya খুলবে।",
            ) {
                Text(
                    text = when {
                        bubbleOn -> "Bubble: চালু ✓"
                        !canDraw -> "Bubble: বন্ধ (\"Display over other apps\" permission লাগবে)"
                        else -> "Bubble: বন্ধ"
                    },
                    color = MoyaText,
                    fontSize = 13.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (bubbleOn) {
                    ActionPill(
                        label = "Bubble বন্ধ করো",
                        onClick = {
                            BubbleService.stop(context)
                            resumeTick++
                        },
                    )
                } else {
                    ActionPill(label = "Bubble চালু করো", onClick = { enableBubble() })
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Wake word: " + when {
                        !wakeOn -> "বন্ধ"
                        wakeStatus.isBlank() -> "চালু (Bubble চালু হলে কাজ করবে)"
                        else -> wakeStatus
                    },
                    color = MoyaText,
                    fontSize = 13.sp,
                )
                Text(
                    text = "\"Raya\" বললে Moya নিজে শুনতে শুরু করবে। Phone-এই চলে, audio কোথাও যায় না। Battery বেশি খরচ হতে পারে, আর কখনো ভুল শুনে জেগে উঠতে পারে।",
                    color = MoyaTextDim,
                    fontSize = 12.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))
                ActionPill(
                    label = if (wakeOn) "Wake word বন্ধ করো" else "Wake word চালু করো",
                    onClick = {
                        wakeOn = !wakeOn
                        bubblePrefs.wakeEnabled = wakeOn
                        if (wakeOn && !bubbleOn) enableBubble() else BubbleService.refresh(context)
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = wordsInput,
                    onValueChange = { wordsInput = it },
                    label = { Text("Wake নামগুলো (comma দিয়ে, English অক্ষরে)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionPill(
                        label = "Save names",
                        onClick = {
                            bubblePrefs.wakeWords = wordsInput
                            BubbleService.refresh(context)
                        },
                    )
                    ActionPill(
                        label = "Reset",
                        onClick = {
                            bubblePrefs.wakeWords = com.robin.moya.services.wake.WakeMatcher.DEFAULT_WORDS.joinToString(", ")
                            wordsInput = bubblePrefs.wakeWords
                            BubbleService.refresh(context)
                        },
                    )
                }
            }

            SettingBlock(
                title = "Calls & unlock",
                subtitle = "\"Robin কে call করো\" বললে contact খুঁজে সরাসরি call করবে। " +
                    "Phone lock থাকলে \"unlock করো\" বললে unlock screen আনবে, কিন্তু fingerprint বা PIN তোমাকেই দিতে হবে। " +
                    "Android কোনো app-কে lock খুলতে দেয় না।",
            ) {
                Text(
                    text = if (callPerms) "Contacts ও Call permission: দেওয়া আছে ✓" else "Contacts ও Call permission: দেওয়া নেই",
                    color = MoyaText,
                    fontSize = 13.sp,
                )
                if (!callPerms) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ActionPill(
                        label = "Permission দাও",
                        onClick = {
                            callLauncher.launch(
                                arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE),
                            )
                        },
                    )
                }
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
            SettingBlock(
                title = "Memory",
                subtitle = "Moya যা মনে রাখে। বলো: \"মনে রাখো, Robin আমার client\"। Password, PIN, OTP কখনো save হয় না।",
            ) {
                if (ui.memories.isEmpty()) {
                    Text(text = "এখনো কিছু নেই।", color = MoyaTextDim, fontSize = 13.sp)
                }
                ui.memories.forEach { m ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = m.text,
                            color = MoyaText,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    editingId = m.id
                                    memInput = m.text
                                },
                        )
                        Text(
                            text = "✕",
                            color = MoyaTextDim,
                            fontSize = 16.sp,
                            modifier = Modifier
                                .clickable {
                                    viewModel.deleteMemory(m.id)
                                    if (editingId == m.id) {
                                        editingId = null
                                        memInput = ""
                                    }
                                }
                                .padding(start = 12.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = memInput,
                    onValueChange = { memInput = it },
                    label = { Text(if (editingId != null) "Edit করো" else "নতুন কিছু মনে রাখাও") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionPill(
                        label = if (editingId != null) "Update" else "Add",
                        onClick = {
                            val id = editingId
                            if (id != null) viewModel.updateMemory(id, memInput) else viewModel.addMemory(memInput)
                            editingId = null
                            memInput = ""
                        },
                    )
                    if (editingId != null) {
                        ActionPill(label = "Cancel", onClick = {
                            editingId = null
                            memInput = ""
                        })
                    }
                    if (ui.memories.isNotEmpty() && editingId == null) {
                        ActionPill(label = "সব মুছে ফেলো", onClick = viewModel::clearMemories)
                    }
                }
                val note = ui.memoryNote
                if (note != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = note, color = MoyaTextDim, fontSize = 12.sp)
                }
            }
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
                text = "Moya AI v0.8.0 (hands-free)",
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
