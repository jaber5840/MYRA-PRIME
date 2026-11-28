package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ZoyaForegroundService
import com.example.accessibility.ZoyaAccessibilityService
import com.example.live.ZoyaState
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassCardBg
import com.example.ui.theme.GlassCardElevated
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonBlueBright
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StopPillBg
import com.example.ui.theme.StopPillBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun HomeDashboard(
    zoyaState: ZoyaState,
    serviceRunning: Boolean,
    hasApiKey: Boolean,
    lastStatus: String,
    audioLevel: Float,
    isVoiceEnabled: Boolean,
    assistantConfig: AssistantConfig,
    onToggleSession: () -> Unit,
    onToggleVoice: () -> Unit,
    onSendText: (String) -> Unit,
    onOpenChat: () -> Unit,
    onOpenControls: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVoiceEngine: () -> Unit,
    onOpenApiKeyDialog: () -> Unit,
    onUpdateAssistantConfig: (AssistantConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    var showModeDialog by remember { mutableStateOf(false) }
    var showMusicDialog by remember { mutableStateOf(false) }
    var showQuickPromptsDialog by remember { mutableStateOf(false) }
    var promptText by remember { mutableStateOf("") }
    var snapshot by remember { mutableStateOf(readSystemSnapshot(context)) }

    LaunchedEffect(Unit) {
        while (true) {
            snapshot = readSystemSnapshot(context)
            delay(15_000L)
        }
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp)
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        // Top Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = TextPrimary, fontWeight = FontWeight.Normal)) {
                                append("ZO")
                            }
                            withStyle(SpanStyle(color = NeonBlueBright, fontWeight = FontWeight.SemiBold)) {
                                append("YA")
                            }
                        },
                        fontSize = 22.sp,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    serviceRunning && zoyaState != ZoyaState.IDLE -> NeonEmerald
                                    hasApiKey -> NeonBlue
                                    else -> NeonCrimson
                                }
                            )
                    )
                }
                Text(
                    text = "LIVE ASSISTANT",
                    color = NeonCrimson,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.4.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = CircleShape,
                    color = GlassCardBg,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier.size(44.dp)
                ) {
                    IconButton(
                        onClick = onOpenChat,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("notifications_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsNone,
                            contentDescription = "Open live logs and alerts",
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Box {
                    Surface(
                        shape = CircleShape,
                        color = GlassCardBg,
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier.size(44.dp)
                    ) {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("more_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "More options",
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier
                            .background(GlassCardBg)
                            .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                    ) {
                        DropdownMenuItem(
                            text = { Text("View Logs & Chat", color = TextPrimary) },
                            onClick = {
                                showMenu = false
                                onOpenChat()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("API Key Settings", color = TextPrimary) },
                            onClick = {
                                showMenu = false
                                onOpenApiKeyDialog()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Accessibility (Auto-Click)", color = TextPrimary) },
                            onClick = {
                                showMenu = false
                                val intent = Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                context.startActivity(intent)
                            }
                        )
                    }
                }
            }
        }

        // Hero Orb + Waves
        ZoyaHeroOrb(
            state = zoyaState,
            audioLevel = audioLevel
        )

        // Status Heading
        val statusHeadline = when {
            !hasApiKey -> "Setup API Key"
            !serviceRunning -> "Ready to Assist"
            zoyaState == ZoyaState.LISTENING -> "Listening..."
            zoyaState == ZoyaState.THINKING -> "Thinking..."
            zoyaState == ZoyaState.SPEAKING -> "Speaking..."
            else -> "Connecting..."
        }
        Text(
            text = statusHeadline,
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary
        )

        val secondaryLine = when {
            lastStatus.isNotBlank() -> lastStatus
            !hasApiKey -> "Add GEMINI_API_KEY in Secrets or tap below"
            !serviceRunning -> "Tap Start ZOYA or the mic button to talk"
            else -> "Voice uplink active"
        }
        Text(
            text = secondaryLine,
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp, start = 12.dp, end = 12.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Animated Waveform Bars
        AudioWaveformBars(
            state = zoyaState,
            audioLevel = audioLevel
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Stop / Start ZOYA Pill
        val isActive = serviceRunning
        Surface(
            onClick = {
                if (!hasApiKey) onOpenApiKeyDialog() else onToggleSession()
            },
            shape = RoundedCornerShape(50),
            color = if (isActive) StopPillBg else GlassCardElevated,
            border = BorderStroke(1.dp, if (isActive) StopPillBorder else NeonBlue.copy(alpha = 0.45f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("stop_start_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = when {
                        !hasApiKey -> Icons.Filled.AutoAwesome
                        isActive -> Icons.Filled.Stop
                        else -> Icons.Filled.PlayArrow
                    },
                    contentDescription = null,
                    tint = if (isActive) NeonCrimson else NeonBlueBright,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = when {
                        !hasApiKey -> "Setup API Key"
                        isActive -> "Stop ZOYA"
                        else -> "Start ZOYA"
                    },
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Quick Action Pills Row (Voice On | Screen | Music)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionPill(
                icon = if (isVoiceEnabled) Icons.Filled.GraphicEq else Icons.Filled.VolumeOff,
                label = if (isVoiceEnabled) "Voice On" else "Voice Off",
                isActive = isVoiceEnabled,
                onClick = onToggleVoice,
                modifier = Modifier
                    .weight(1f)
                    .testTag("voice_toggle_pill")
            )
            QuickActionPill(
                icon = Icons.Outlined.ScreenShare,
                label = "Screen",
                isActive = ZoyaAccessibilityService.instance != null,
                onClick = onOpenControls,
                modifier = Modifier
                    .weight(1f)
                    .testTag("screen_pill")
            )
            QuickActionPill(
                icon = Icons.Filled.MusicNote,
                label = "Music",
                isActive = false,
                onClick = { showMusicDialog = true },
                modifier = Modifier
                    .weight(1f)
                    .testTag("music_pill")
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3 Glass Info Cards Row (System | Today | Mode)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card 1: System (Real Battery & RAM)
            GlassStatCard(
                modifier = Modifier.weight(1f),
                onClick = onOpenControls
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.WbSunny,
                        contentDescription = null,
                        tint = NeonBlueBright,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("System", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${snapshot.batteryPercent}%",
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "RAM ${snapshot.ramUsagePercent}%",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (snapshot.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                        contentDescription = null,
                        tint = NeonEmerald,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (snapshot.isCharging) "Charging" else "Active",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            // Card 2: Today (Real Date & Time)
            GlassStatCard(
                modifier = Modifier.weight(1f),
                onClick = {}
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.CalendarToday,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Today", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = snapshot.dayNumber,
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = snapshot.weekdayMonth,
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = snapshot.timeText,
                    color = TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }

            // Card 3: Mode (Configurable Mode / Language / Voice)
            GlassStatCard(
                modifier = Modifier
                    .weight(1f)
                    .testTag("mode_card"),
                onClick = { showModeDialog = true }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = if (assistantConfig.mode == "GF Mode") Icons.Filled.Favorite else Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = if (assistantConfig.mode == "GF Mode") NeonMagenta.copy(alpha = 0.22f) else NeonPurple.copy(alpha = 0.22f),
                        modifier = Modifier
                            .size(56.dp)
                            .align(Alignment.Center)
                    )
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (assistantConfig.mode == "GF Mode") Icons.Filled.Favorite else Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mode", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = assistantConfig.mode,
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = assistantConfig.language,
                            color = TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "${AssistantPrefs.styleForVoice(assistantConfig.voice)} (${assistantConfig.voice})",
                            color = TextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Ask ZOYA anything... Input Bar
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = GlassCardBg,
            border = BorderStroke(1.dp, GlassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { showQuickPromptsDialog = true },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AttachFile,
                        contentDescription = "Quick prompts",
                        tint = TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (promptText.isEmpty()) {
                        Text(
                            text = "Ask ZOYA anything...",
                            color = TextMuted,
                            fontSize = 14.sp
                        )
                    }
                    BasicTextField(
                        value = promptText,
                        onValueChange = { promptText = it },
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary, fontSize = 14.sp),
                        cursorBrush = SolidColor(NeonBlueBright),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                val trimmed = promptText.trim()
                                if (trimmed.isNotEmpty()) {
                                    onSendText(trimmed)
                                    promptText = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ask_input")
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = GlassCardElevated,
                    modifier = Modifier.size(44.dp)
                ) {
                    IconButton(
                        onClick = {
                            val trimmed = promptText.trim()
                            if (trimmed.isNotEmpty()) {
                                onSendText(trimmed)
                                promptText = ""
                            } else {
                                onOpenChat()
                            }
                        },
                        modifier = Modifier.testTag("send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send prompt to ZOYA",
                            tint = NeonBlueBright,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Bottom spacing to clear floating dock
        Spacer(modifier = Modifier.height(104.dp))
    }

    if (showModeDialog) {
        ModeConfigDialog(
            currentConfig = assistantConfig,
            onDismiss = { showModeDialog = false },
            onOpenVoiceEngine = {
                showModeDialog = false
                onOpenVoiceEngine()
            },
            onSave = { newConfig ->
                onUpdateAssistantConfig(newConfig)
                showModeDialog = false
            }
        )
    }

    if (showMusicDialog) {
        var musicQuery by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showMusicDialog = false },
            containerColor = GlassCardBg,
            title = { Text("Play Music via ZOYA", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Type a song or artist name and ZOYA will play it.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = musicQuery,
                        onValueChange = { musicQuery = it },
                        placeholder = { Text("e.g., Lo-fi chill beats") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val query = musicQuery.trim().ifEmpty { "trending music" }
                        onSendText("Play music: $query")
                        showMusicDialog = false
                    }
                ) {
                    Text("Play", color = NeonBlueBright)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMusicDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showQuickPromptsDialog) {
        val quickActions = listOf(
            "Turn on the flashlight",
            "Open YouTube",
            "Open Settings",
            "Set volume to 70%",
            "Pull down notification panel"
        )
        AlertDialog(
            onDismissRequest = { showQuickPromptsDialog = false },
            containerColor = GlassCardBg,
            title = { Text("Quick Commands", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickActions.forEach { cmd ->
                        Surface(
                            onClick = {
                                onSendText(cmd)
                                showQuickPromptsDialog = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = GlassCardElevated,
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = cmd,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQuickPromptsDialog = false }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = if (isActive) GlassCardElevated else GlassCardBg,
        border = BorderStroke(1.dp, if (isActive) NeonBlue.copy(alpha = 0.45f) else GlassBorder),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isActive) NeonBlueBright else TextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GlassStatCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = GlassCardBg,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier.height(126.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.03f),
                            Color.Transparent
                        )
                    )
                )
                .padding(12.dp),
            content = content
        )
    }
}

@Composable
fun ModeConfigDialog(
    currentConfig: AssistantConfig,
    onDismiss: () -> Unit,
    onOpenVoiceEngine: () -> Unit,
    onSave: (AssistantConfig) -> Unit
) {
    var mode by remember { mutableStateOf(currentConfig.mode) }
    var language by remember { mutableStateOf(currentConfig.language) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassCardBg,
        title = { Text("Assistant Persona & Voice", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Mode", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    AssistantPrefs.availableModes.take(2).forEach { item ->
                        ModeChoiceChip(item, mode == item, { mode = item }, Modifier.weight(1f))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    AssistantPrefs.availableModes.drop(2).forEach { item ->
                        ModeChoiceChip(item, mode == item, { mode = item }, Modifier.weight(1f))
                    }
                }

                Text("Language", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    AssistantPrefs.availableLanguages.forEach { item ->
                        ModeChoiceChip(item, language == item, { language = item }, Modifier.weight(1f))
                    }
                }

                Text("Voice Engine", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Surface(
                    onClick = onOpenVoiceEngine,
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, NeonBlue.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_open_voice_engine_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AssistantPrefs.styleForVoice(currentConfig.voice),
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${currentConfig.voice} • All voices & preview",
                                color = NeonBlueBright,
                                fontSize = 11.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open voice engine",
                            tint = NeonBlueBright
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(AssistantConfig(mode, language, currentConfig.voice)) }) {
                Text("Apply", color = NeonBlueBright)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun ModeChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = ObsidianBg,
            labelColor = TextSecondary,
            selectedContainerColor = NeonBlue.copy(alpha = 0.25f),
            selectedLabelColor = NeonBlueBright
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = GlassBorder,
            selectedBorderColor = NeonBlue
        ),
        modifier = modifier
    )
}
