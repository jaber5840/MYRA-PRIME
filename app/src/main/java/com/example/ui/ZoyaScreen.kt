package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ZoyaForegroundService
import com.example.live.LiveSessionManager
import com.example.live.ZoyaState
import com.example.ui.components.AssistantPrefs
import com.example.ui.components.HomeDashboard
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ControlsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceEngineScreen
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassCardBg
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonBlueBright
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

enum class ZoyaTab {
    HOME,
    CONTROLS,
    SETTINGS,
    CHAT,
    VOICE_ENGINE
}

@Composable
fun ZoyaScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("ZoyaPrefs", Context.MODE_PRIVATE) }

    var currentTab by remember { mutableStateOf(ZoyaTab.HOME) }
    var previousTabBeforeVoiceEngine by remember { mutableStateOf(ZoyaTab.SETTINGS) }
    var apiKey by remember { mutableStateOf(LiveSessionManager.resolveApiKey(context)) }
    var showApiKeyDialog by remember { mutableStateOf(false) }
    var serviceStarted by remember { mutableStateOf(ZoyaForegroundService.activeService != null) }
    var assistantConfig by remember { mutableStateOf(AssistantPrefs.loadConfig(context)) }
    var pendingPrompt by remember { mutableStateOf<String?>(null) }

    val zoyaState by ZoyaForegroundService.stateFlow.collectAsState()
    val messages by ZoyaForegroundService.messages.collectAsState()
    val lastStatus by ZoyaForegroundService.lastStatus.collectAsState()
    val audioLevel by ZoyaForegroundService.audioLevel.collectAsState()
    val isVoiceEnabled by ZoyaForegroundService.isVoiceEnabled.collectAsState()

    val startVoiceService = {
        val intent = Intent(context, ZoyaForegroundService::class.java)
        ContextCompat.startForegroundService(context, intent)
        serviceStarted = true
    }

    val stopVoiceService = {
        val intent = Intent(context, ZoyaForegroundService::class.java)
        context.stopService(intent)
        serviceStarted = false
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.RECORD_AUDIO] == true) {
            startVoiceService()
        } else {
            Toast.makeText(context, "Microphone permission is required for voice chat", Toast.LENGTH_SHORT).show()
        }
    }

    val launchOrToggleSession: () -> Unit = {
        if (apiKey.isEmpty()) {
            showApiKeyDialog = true
        } else if (serviceStarted || ZoyaForegroundService.activeService != null) {
            if (zoyaState == ZoyaState.IDLE && ZoyaForegroundService.activeService != null) {
                ZoyaForegroundService.activeService?.reconnectSession()
            } else {
                stopVoiceService()
            }
        } else {
            val hasMic = ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                startVoiceService()
            } else {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.RECORD_AUDIO,
                        Manifest.permission.READ_CONTACTS,
                        Manifest.permission.CALL_PHONE
                    )
                )
            }
        }
    }

    val handleSendText: (String) -> Unit = { text ->
        if (apiKey.isEmpty()) {
            showApiKeyDialog = true
        } else {
            val active = ZoyaForegroundService.activeService
            if (active != null && zoyaState != ZoyaState.IDLE) {
                active.sendTextMessage(text)
                currentTab = ZoyaTab.CHAT
            } else {
                pendingPrompt = text
                if (active == null) {
                    val hasMic = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMic) {
                        startVoiceService()
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.RECORD_AUDIO,
                                Manifest.permission.READ_CONTACTS,
                                Manifest.permission.CALL_PHONE
                            )
                        )
                    }
                } else {
                    active.reconnectSession()
                }
            }
        }
    }

    // Flush queued text prompt once LiveSessionManager completes setup
    LaunchedEffect(pendingPrompt, zoyaState, lastStatus) {
        val queued = pendingPrompt
        if (queued != null && lastStatus == "Live voice ready") {
            delay(250)
            ZoyaForegroundService.activeService?.sendTextMessage(queued)
            pendingPrompt = null
        }
    }

    if (currentTab != ZoyaTab.HOME) {
        BackHandler {
            currentTab = if (currentTab == ZoyaTab.VOICE_ENGINE) {
                previousTabBeforeVoiceEngine
            } else {
                ZoyaTab.HOME
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(DeepNavySurface, ObsidianBg, Color(0xFF05060B)),
                    radius = 1600f
                )
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            when (currentTab) {
                ZoyaTab.HOME -> {
                    HomeDashboard(
                        zoyaState = zoyaState,
                        serviceRunning = serviceStarted || ZoyaForegroundService.activeService != null,
                        hasApiKey = apiKey.isNotEmpty(),
                        lastStatus = lastStatus,
                        audioLevel = audioLevel,
                        isVoiceEnabled = isVoiceEnabled,
                        assistantConfig = assistantConfig,
                        onToggleSession = launchOrToggleSession,
                        onToggleVoice = { ZoyaForegroundService.setVoiceEnabled(!isVoiceEnabled) },
                        onSendText = handleSendText,
                        onOpenChat = { currentTab = ZoyaTab.CHAT },
                        onOpenControls = { currentTab = ZoyaTab.CONTROLS },
                        onOpenSettings = { currentTab = ZoyaTab.SETTINGS },
                        onOpenVoiceEngine = {
                            previousTabBeforeVoiceEngine = ZoyaTab.HOME
                            currentTab = ZoyaTab.VOICE_ENGINE
                        },
                        onOpenApiKeyDialog = { showApiKeyDialog = true },
                        onUpdateAssistantConfig = { newConfig ->
                            val voiceChanged = newConfig.voice != assistantConfig.voice
                            assistantConfig = newConfig
                            AssistantPrefs.saveConfig(context, newConfig.mode, newConfig.language, newConfig.voice)
                            if (voiceChanged && ZoyaForegroundService.activeService != null && zoyaState != ZoyaState.IDLE) {
                                ZoyaForegroundService.activeService?.restartWithNewVoice()
                            }
                            Toast.makeText(
                                context,
                                "Saved ${newConfig.mode} (${newConfig.language}, ${AssistantPrefs.styleForVoice(newConfig.voice)})",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }
                ZoyaTab.CONTROLS -> ControlsScreen()
                ZoyaTab.SETTINGS -> {
                    SettingsScreen(
                        hasApiKey = apiKey.isNotEmpty(),
                        assistantConfig = assistantConfig,
                        onOpenApiKeyDialog = { showApiKeyDialog = true },
                        onOpenVoiceEngine = {
                            previousTabBeforeVoiceEngine = ZoyaTab.SETTINGS
                            currentTab = ZoyaTab.VOICE_ENGINE
                        },
                        onUpdateAssistantConfig = { newConfig ->
                            val voiceChanged = newConfig.voice != assistantConfig.voice
                            assistantConfig = newConfig
                            AssistantPrefs.saveConfig(context, newConfig.mode, newConfig.language, newConfig.voice)
                            if (voiceChanged && ZoyaForegroundService.activeService != null && zoyaState != ZoyaState.IDLE) {
                                ZoyaForegroundService.activeService?.restartWithNewVoice()
                            }
                        }
                    )
                }
                ZoyaTab.CHAT -> {
                    ChatScreen(
                        zoyaState = zoyaState,
                        messages = messages,
                        onSendText = handleSendText
                    )
                }
                ZoyaTab.VOICE_ENGINE -> {
                    VoiceEngineScreen(
                        selectedVoice = assistantConfig.voice,
                        language = assistantConfig.language,
                        onSelectVoice = { option ->
                            val updated = assistantConfig.copy(voice = option.voiceName)
                            assistantConfig = updated
                            AssistantPrefs.saveConfig(context, updated.mode, updated.language, updated.voice)
                            Toast.makeText(
                                context,
                                "Voice set to ${option.styleLabel} (${option.voiceName})",
                                Toast.LENGTH_SHORT
                            ).show()
                            if (ZoyaForegroundService.activeService != null && zoyaState != ZoyaState.IDLE) {
                                ZoyaForegroundService.activeService?.restartWithNewVoice()
                            }
                        },
                        onBack = { currentTab = previousTabBeforeVoiceEngine },
                        onOpenNotifications = { currentTab = ZoyaTab.CHAT }
                    )
                }
            }
        }

        // Floating Curved Bottom Dock + Central Glowing Mic Orb (hidden on full-screen Voice Engine)
        if (currentTab != ZoyaTab.VOICE_ENGINE) {
            FloatingBottomDock(
                currentTab = currentTab,
                isSessionActive = (serviceStarted || ZoyaForegroundService.activeService != null) && zoyaState != ZoyaState.IDLE,
                onSelectTab = { currentTab = it },
                onMicClick = launchOrToggleSession,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }

    if (showApiKeyDialog) {
        var tempKey by remember(apiKey) { mutableStateOf(apiKey) }
        AlertDialog(
            onDismissRequest = { showApiKeyDialog = false },
            containerColor = GlassCardBg,
            title = { Text("Gemini API Key", color = TextPrimary) },
            text = {
                Column {
                    Text(
                        "Enter your Gemini API key below, or configure GEMINI_API_KEY in the AI Studio Secrets panel.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = tempKey,
                        onValueChange = { tempKey = it },
                        placeholder = { Text("AIza...") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        trailingIcon = {
                            if (tempKey.isNotEmpty()) {
                                IconButton(onClick = { tempKey = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Clear,
                                        contentDescription = "Clear text"
                                    )
                                }
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Get your API key from Google AI Studio",
                        color = NeonBlueBright,
                        fontSize = 13.sp,
                        modifier = Modifier.clickable {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey"))
                            context.startActivity(intent)
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmedKey = tempKey.trim()
                        if (trimmedKey.isEmpty()) {
                            prefs.edit().remove("api_key").apply()
                        } else {
                            prefs.edit().putString("api_key", trimmedKey).apply()
                        }
                        apiKey = LiveSessionManager.resolveApiKey(context)
                        showApiKeyDialog = false
                    }
                ) {
                    Text("Save", color = NeonBlueBright)
                }
            },
            dismissButton = {
                TextButton(onClick = { showApiKeyDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun FloatingBottomDock(
    currentTab: ZoyaTab,
    isSessionActive: Boolean,
    onSelectTab: (ZoyaTab) -> Unit,
    onMicClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 540.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(36.dp),
            color = GlassCardBg.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, GlassBorder),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DockNavItem(
                    icon = Icons.Filled.Home,
                    label = "Home",
                    selected = currentTab == ZoyaTab.HOME,
                    onClick = { onSelectTab(ZoyaTab.HOME) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_tab")
                )
                DockNavItem(
                    icon = Icons.Filled.Bolt,
                    label = "Controls",
                    selected = currentTab == ZoyaTab.CONTROLS,
                    onClick = { onSelectTab(ZoyaTab.CONTROLS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("controls_tab")
                )

                // Center gap for floating mic button
                Spacer(modifier = Modifier.width(74.dp))

                DockNavItem(
                    icon = Icons.Filled.Settings,
                    label = "Settings",
                    selected = currentTab == ZoyaTab.SETTINGS,
                    onClick = { onSelectTab(ZoyaTab.SETTINGS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_tab")
                )
                DockNavItem(
                    icon = Icons.Filled.ChatBubbleOutline,
                    label = "Chat",
                    selected = currentTab == ZoyaTab.CHAT,
                    onClick = { onSelectTab(ZoyaTab.CHAT) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_tab")
                )
            }
        }

        // Elevated Center Circular Mic Button
        Box(
            modifier = Modifier
                .offset(y = (-6).dp)
                .size(64.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = CircleShape,
                    ambientColor = if (isSessionActive) NeonMagenta else NeonBlue,
                    spotColor = if (isSessionActive) NeonMagenta else NeonBlue
                )
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = if (isSessionActive) {
                            listOf(NeonMagenta, NeonCrimson)
                        } else {
                            listOf(NeonBlueBright, NeonBlue)
                        }
                    )
                )
                .border(3.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                .clickable(onClick = onMicClick)
                .testTag("mic_fab"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isSessionActive) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = if (isSessionActive) "Stop voice assistant" else "Start voice assistant",
                    tint = if (isSessionActive) NeonCrimson else NeonBlue,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun DockNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillModifier = if (selected) {
        modifier
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(NeonBlueBright, NeonBlue)
                )
            )
            .clickable(onClick = onClick)
    } else {
        modifier
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
    }

    Column(
        modifier = pillModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) Color(0xFF071324) else TextSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = if (selected) Color(0xFF071324) else TextSecondary,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
