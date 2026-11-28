package com.example.ui.screens

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.live.LiveSessionManager
import com.example.ui.components.AssistantPrefs
import com.example.ui.components.VoiceOption
import com.example.ui.theme.NeonBlueBright
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.util.concurrent.TimeUnit

@Composable
fun VoiceEngineScreen(
    selectedVoice: String,
    language: String,
    onSelectVoice: (VoiceOption) -> Unit,
    onBack: () -> Unit,
    onOpenNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var previewingVoice by remember { mutableStateOf<String?>(null) }
    var isLoadingPreview by remember { mutableStateOf(false) }

    val previewPlayer = remember {
        VoicePreviewPlayer(
            context = context,
            onPreviewStarted = { voice ->
                isLoadingPreview = false
                previewingVoice = voice
            },
            onPreviewFinished = {
                isLoadingPreview = false
                previewingVoice = null
            },
            onError = { msg ->
                isLoadingPreview = false
                previewingVoice = null
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose { previewPlayer.stop() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A1026), Color(0xFF10193A), Color(0xFF070B19))
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Top Header matching the Voice Engine design
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1A2448),
                        border = BorderStroke(1.dp, Color(0xFF314075)),
                        modifier = Modifier.size(44.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("voice_engine_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Text(
                        text = "Voice engine",
                        color = TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1A2448),
                    border = BorderStroke(1.dp, Color(0xFF314075)),
                    modifier = Modifier.size(44.dp)
                ) {
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("voice_engine_alerts_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsNone,
                            contentDescription = "View logs",
                            tint = TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Outer Indigo Glass Frame containing the voice list
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF141E40).copy(alpha = 0.86f),
                border = BorderStroke(1.dp, Color(0xFF2B3A6E)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(AssistantPrefs.voiceCatalog, key = { it.voiceName }) { option ->
                        val isSelected = option.voiceName == selectedVoice
                        val isThisPreviewing = previewingVoice == option.voiceName
                        val isThisLoading = isLoadingPreview && previewingVoice == option.voiceName

                        VoiceEngineCard(
                            option = option,
                            selected = isSelected,
                            isPlaying = isThisPreviewing && !isThisLoading,
                            isLoading = isThisLoading,
                            onSelect = { onSelectVoice(option) },
                            onPreview = {
                                if (previewingVoice == option.voiceName) {
                                    previewPlayer.stop()
                                } else {
                                    isLoadingPreview = true
                                    previewingVoice = option.voiceName
                                    previewPlayer.playSample(option, language)
                                }
                            }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.navigationBarsPadding().height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceEngineCard(
    option: VoiceOption,
    selected: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit
) {
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) Color(0xFF1E2B58) else Color(0xFF182247).copy(alpha = 0.72f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) Color(0xFF7292FF) else Color(0xFF283563)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_card_${option.voiceName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.styleLabel,
                    color = if (selected) TextPrimary else TextPrimary.copy(alpha = 0.72f),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = option.voiceName,
                    color = if (selected) TextSecondary else TextSecondary.copy(alpha = 0.7f),
                    fontSize = 13.sp
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF273466),
                    modifier = Modifier.size(38.dp)
                ) {
                    IconButton(
                        onClick = onPreview,
                        modifier = Modifier.testTag("voice_preview_${option.voiceName}")
                    ) {
                        when {
                            isLoading -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = NeonBlueBright
                                )
                            }
                            isPlaying -> {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = "Stop voice preview",
                                    tint = NeonBlueBright,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Preview ${option.voiceName}",
                                    tint = Color(0xFF8AA4FF),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Selected voice",
                        tint = Color(0xFF7292FF),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

private class VoicePreviewPlayer(
    private val context: Context,
    private val onPreviewStarted: (String) -> Unit,
    private val onPreviewFinished: () -> Unit,
    private val onError: (String) -> Unit
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var activeSocket: WebSocket? = null
    private var audioTrack: AudioTrack? = null
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    fun playSample(option: VoiceOption, language: String) {
        stop(notifyFinished = false)
        val apiKey = LiveSessionManager.resolveApiKey(context)
        if (apiKey.isEmpty()) {
            onError("Add your Gemini API key first to preview voices.")
            return
        }

        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$apiKey"
        val request = Request.Builder().url(url).build()

        initTrack()

        activeSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val setup = buildJsonObject {
                    putJsonObject("setup") {
                        put("model", "models/gemini-2.5-flash-native-audio-latest")
                        putJsonObject("generationConfig") {
                            putJsonArray("responseModalities") { add(kotlinx.serialization.json.JsonPrimitive("AUDIO")) }
                            putJsonObject("thinkingConfig") { put("thinkingBudget", 0) }
                            putJsonObject("speechConfig") {
                                putJsonObject("voiceConfig") {
                                    putJsonObject("prebuiltVoiceConfig") {
                                        put("voiceName", option.voiceName)
                                    }
                                }
                            }
                        }
                    }
                }
                webSocket.send(setup.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleMsg(webSocket, text, option, language)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                handleMsg(webSocket, bytes.utf8(), option, language)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket === activeSocket) {
                    activeSocket = null
                    android.os.Handler(context.mainLooper).post {
                        onError("Preview failed: ${t.message ?: "Connection error"}")
                    }
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket === activeSocket) {
                    activeSocket = null
                    android.os.Handler(context.mainLooper).post {
                        onPreviewFinished()
                    }
                }
            }
        })
    }

    private fun handleMsg(ws: WebSocket, raw: String, option: VoiceOption, language: String) {
        if (ws !== activeSocket) return
        try {
            val obj = json.parseToJsonElement(raw).jsonObject
            if (obj.containsKey("setupComplete")) {
                val prompt = buildJsonObject {
                    putJsonObject("clientContent") {
                        putJsonArray("turns") {
                            add(buildJsonObject {
                                put("role", "user")
                                putJsonArray("parts") {
                                    add(buildJsonObject {
                                        put("text", "Say a super cute short greeting in $language: Hi, I am Zoya with ${option.styleLabel} voice!")
                                    })
                                }
                            })
                        }
                        put("turnComplete", true)
                    }
                }
                ws.send(prompt.toString())
                android.os.Handler(context.mainLooper).post {
                    onPreviewStarted(option.voiceName)
                }
            }

            val serverContent = obj["serverContent"]?.jsonObject ?: return
            val parts = serverContent["modelTurn"]?.jsonObject?.get("parts")?.jsonArray
            parts?.forEach { p ->
                val dataB64 = p.jsonObject["inlineData"]?.jsonObject?.get("data")?.jsonPrimitive?.content
                if (dataB64 != null) {
                    val bytes = Base64.decode(dataB64, Base64.NO_WRAP)
                    audioTrack?.write(bytes, 0, bytes.size)
                }
            }
            if (serverContent["turnComplete"]?.jsonPrimitive?.content == "true") {
                activeSocket = null
                try { ws.close(1000, "Preview complete") } catch (_: Exception) {}
                android.os.Handler(context.mainLooper).post {
                    onPreviewFinished()
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun initTrack() {
        releaseTrack()
        val minBuf = AudioTrack.getMinBufferSize(24000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(24000)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(if (minBuf > 0) minBuf * 2 else 4096)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
            .apply { play() }
    }

    private fun releaseTrack() {
        try { audioTrack?.stop() } catch (_: Exception) {}
        try { audioTrack?.release() } catch (_: Exception) {}
        audioTrack = null
    }

    fun stop(notifyFinished: Boolean = true) {
        val ws = activeSocket
        activeSocket = null
        ws?.cancel()
        releaseTrack()
        if (notifyFinished) {
            onPreviewFinished()
        }
    }
}
