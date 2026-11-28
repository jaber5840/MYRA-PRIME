package com.example.live

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.example.tools.ToolExecutionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.InetAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory

enum class ZoyaState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

@OptIn(ExperimentalCoroutinesApi::class)
class LiveSessionManager(
    private val context: Context,
    private val toolEngine: ToolExecutionEngine,
    private val onAudioOut: (ByteArray) -> Unit,
    private val onInterrupt: () -> Unit = {}
) {
    private val _zoyaState = MutableStateFlow(ZoyaState.IDLE)
    val zoyaState: StateFlow<ZoyaState> = _zoyaState.asStateFlow()

    private val _messages = MutableStateFlow<List<String>>(emptyList())
    val messages: StateFlow<List<String>> = _messages.asStateFlow()

    private val _lastStatus = MutableStateFlow("")
    val lastStatus: StateFlow<String> = _lastStatus.asStateFlow()

    @Volatile
    private var webSocket: WebSocket? = null
    @Volatile
    private var isSocketOpen = false
    @Volatile
    private var isSetupComplete = false
    @Volatile
    private var isStopping = false
    private val sessionLock = Any()

    // Reusable PCM conversion buffer to avoid per-20ms-frame GC allocations
    private var pcmByteBuffer = ByteArray(1024)

    private val lowLatencySocketFactory = object : SocketFactory() {
        private val delegate = getDefault()
        private fun tune(socket: Socket): Socket = socket.apply {
            try { tcpNoDelay = true } catch (_: Exception) {}
            try { trafficClass = 0x10 } catch (_: Exception) {}
        }
        override fun createSocket(): Socket = tune(delegate.createSocket())
        override fun createSocket(host: String, port: Int): Socket = tune(delegate.createSocket(host, port))
        override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket =
            tune(delegate.createSocket(host, port, localHost, localPort))
        override fun createSocket(host: InetAddress, port: Int): Socket = tune(delegate.createSocket(host, port))
        override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket =
            tune(delegate.createSocket(address, port, localAddress, localPort))
    }

    private val client = OkHttpClient.Builder()
        .socketFactory(lowLatencySocketFactory)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val serverParseDispatcher = Dispatchers.IO.limitedParallelism(1)

    private val json = Json { ignoreUnknownKeys = true }
    
    // Tools definition
    private val toolsJson = buildJsonObject {
        putJsonArray("functionDeclarations") {
            add(buildJsonObject {
                put("name", "openApp")
                put("description", "Open an application package, like WhatsApp or YouTube")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("packageName") {
                            put("type", "STRING")
                            put("description", "A generic name of the app to launch (e.g. 'WhatsApp', 'YouTube', 'Settings', 'Calculator')")
                        }
                    }
                    putJsonArray("required") { add("packageName") }
                }
            })
            add(buildJsonObject {
                put("name", "searchAndCallContact")
                put("description", "Search for a contact name on the device and call them. Can optionally open dialer instead of calling immediately, or use a specific SIM card slot.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("contactName") {
                            put("type", "STRING")
                            put("description", "The EXACT name of the contact as spoken by the user. NEVER guess or invent numbers. If the user says a name, use exactly that name.")
                        }
                        putJsonObject("useDialer") {
                            put("type", "BOOLEAN")
                            put("description", "Set to true if user wants to open dial pad / keyboard so they can see the number before calling")
                        }
                        putJsonObject("simSlot") {
                            put("type", "INTEGER")
                            put("description", "1 for SIM 1, 2 for SIM 2 if user specified. Null if default.")
                        }
                    }
                    putJsonArray("required") { add("contactName") }
                }
            })
            add(buildJsonObject {
                put("name", "sendWhatsAppMessage")
                put("description", "Send a WhatsApp message to a specific contact with some text.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("contactName") {
                            put("type", "STRING")
                            put("description", "The EXACT name of the contact as spoken by the user. NEVER guess or invent numbers. If the user says a name, use exactly that name.")
                        }
                        putJsonObject("message") {
                            put("type", "STRING")
                        }
                    }
                    putJsonArray("required") { add("contactName"); add("message") }
                }
            })
            add(buildJsonObject {
                put("name", "sendGmail")
                put("description", "Draft or send an email.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("recipientEmail") { put("type", "STRING") }
                        putJsonObject("subject") { put("type", "STRING") }
                        putJsonObject("body") { put("type", "STRING") }
                    }
                    putJsonArray("required") { add("recipientEmail"); add("subject"); add("body") }
                }
            })
            add(buildJsonObject {
                put("name", "searchYouTube")
                put("description", "Search for a query on YouTube app.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("query") { put("type", "STRING") }
                    }
                    putJsonArray("required") { add("query") }
                }
            })
            add(buildJsonObject {
                put("name", "adjustVolume")
                put("description", "Adjust the device volume.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("direction") { 
                            put("type", "STRING") 
                            put("description", "Volume action: 'up', 'down', 'mute', 'unmute', or 'max'")
                        }
                    }
                    putJsonArray("required") { add("direction") }
                }
            })
            add(buildJsonObject {
                put("name", "setVolumePercent")
                put("description", "Set the device volume to a specific percentage (0 to 100).")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("percent") { 
                            put("type", "INTEGER") 
                            put("description", "Volume percentage (0-100)")
                        }
                    }
                    putJsonArray("required") { add("percent") }
                }
            })
            add(buildJsonObject {
                put("name", "getSimCardInfo")
                put("description", "Check how many active SIM cards the device has.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {}
                }
            })
            add(buildJsonObject {
                put("name", "openQuickSettings")
                put("description", "Pull down the quick settings / components panel (toggles for wifi, bluetooth, etc).")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {}
                }
            })
            add(buildJsonObject {
                put("name", "clickTextOnScreen")
                put("description", "Click on any text visible on the screen. Acts like a real human finger tap and shows tap effect visually.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("text") {
                            put("type", "STRING")
                            put("description", "The text to tap on the screen")
                        }
                    }
                    putJsonArray("required") { add("text") }
                }
            })
            add(buildJsonObject {
                put("name", "openNotificationPanel")
                put("description", "Pull down the notification bar / status bar to view notifications.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {}
                }
            })
            add(buildJsonObject {
                put("name", "toggleTorch")
                put("description", "Turn the flashlight/torch on or off.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("state") { 
                            put("type", "STRING") 
                            put("description", "'on' or 'off'")
                        }
                    }
                    putJsonArray("required") { add("state") }
                }
            })
            add(buildJsonObject {
                put("name", "setBrightness")
                put("description", "Set the screen brightness. Note: Requires write settings permission first.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("level") { 
                            put("type", "INTEGER") 
                            put("description", "Brightness level 0 to 100")
                        }
                    }
                    putJsonArray("required") { add("level") }
                }
            })
            add(buildJsonObject {
                put("name", "playMedia")
                put("description", "Play media (like a song, video, or movie) from another app by searching for it.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("query") { 
                            put("type", "STRING") 
                            put("description", "What to play (e.g. 'Despacito by Luis Fonsi' or 'latest tech news')")
                        }
                    }
                    putJsonArray("required") { add("query") }
                }
            })
        }
    }

    companion object {
        private val PLACEHOLDER_KEYS = setOf("YOUR_API_KEY", "MY_GEMINI_API_KEY")

        fun resolveApiKey(context: Context): String {
            val prefs = context.getSharedPreferences("ZoyaPrefs", Context.MODE_PRIVATE)
            val savedKey = prefs.getString("api_key", "")?.trim().orEmpty()
            if (savedKey.isNotEmpty() && savedKey !in PLACEHOLDER_KEYS) {
                return savedKey
            }
            val buildConfigKey = BuildConfig.GEMINI_API_KEY.trim()
            if (buildConfigKey.isNotEmpty() && buildConfigKey !in PLACEHOLDER_KEYS) {
                return buildConfigKey
            }
            return ""
        }
    }

    fun startSession() {
        synchronized(sessionLock) {
            if (webSocket != null) return
            isStopping = false
            isSocketOpen = false
            isSetupComplete = false
        }

        val apiKey = resolveApiKey(context)
        if (apiKey.isEmpty()) {
            Log.e("ZoyaDiagnostic", "No API Key found")
            val msg = "Gemini API Key missing. Add GEMINI_API_KEY in Secrets or Settings."
            _lastStatus.value = msg
            addMessage("Error: $msg")
            _zoyaState.value = ZoyaState.IDLE
            return
        }

        _lastStatus.value = "Connecting to Gemini Live..."
        Log.i("ZoyaDiagnostic", "Connecting to Gemini Live API...")
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$apiKey"
        val request = Request.Builder().url(url).build()

        val newSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val shouldAbort = synchronized(sessionLock) {
                    if (webSocket !== this@LiveSessionManager.webSocket || isStopping) {
                        true
                    } else {
                        isSocketOpen = true
                        isSetupComplete = false
                        false
                    }
                }
                if (shouldAbort) {
                    webSocket.cancel()
                    return
                }
                Log.i("ZoyaDiagnostic", "WebSocket connection OPENED successfully.")
                _lastStatus.value = "Connected"
                addMessage("WebSocket Opened")
                sendSetupMessage(webSocket)
                _zoyaState.value = ZoyaState.LISTENING
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (webSocket !== this@LiveSessionManager.webSocket || isStopping) return
                scope.launch(serverParseDispatcher) {
                    if (webSocket === this@LiveSessionManager.webSocket && !isStopping) {
                        handleServerMessage(text)
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, bytes: okio.ByteString) {
                if (webSocket !== this@LiveSessionManager.webSocket || isStopping) return
                val text = bytes.utf8()
                scope.launch(serverParseDispatcher) {
                    if (webSocket === this@LiveSessionManager.webSocket && !isStopping) {
                        handleServerMessage(text)
                    }
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                synchronized(sessionLock) {
                    if (webSocket !== this@LiveSessionManager.webSocket) return
                    isSocketOpen = false
                    isSetupComplete = false
                    this@LiveSessionManager.webSocket = null
                }
                Log.i("ZoyaDiagnostic", "WebSocket CLOSING. Code: $code, Reason: $reason")
                _lastStatus.value = if (reason.isNotBlank()) "Disconnected ($code): $reason" else "Disconnected ($code)"
                _zoyaState.value = ZoyaState.IDLE
                try {
                    webSocket.close(code, reason)
                } catch (_: Exception) {
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val wasStopping = synchronized(sessionLock) {
                    if (webSocket !== this@LiveSessionManager.webSocket && !isStopping) {
                        return
                    }
                    if (webSocket === this@LiveSessionManager.webSocket) {
                        this@LiveSessionManager.webSocket = null
                    }
                    isSocketOpen = false
                    isSetupComplete = false
                    isStopping
                }

                if (wasStopping) {
                    Log.i("ZoyaDiagnostic", "WebSocket closed during stop: ${t.message}")
                    _zoyaState.value = ZoyaState.IDLE
                    return
                }

                val errorBody = try {
                    response?.body?.string() ?: "No body"
                } catch (_: Exception) {
                    "No body"
                }
                Log.e("ZoyaDiagnostic", "WebSocket ERROR: ${t.message}, Response: $errorBody", t)
                _lastStatus.value = "Error: ${t.message ?: "Connection failed"}"
                addMessage("WebSocket Error: ${t.message}. Details: $errorBody")
                _zoyaState.value = ZoyaState.IDLE
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                synchronized(sessionLock) {
                    if (webSocket !== this@LiveSessionManager.webSocket) return
                    isSocketOpen = false
                    isSetupComplete = false
                    this@LiveSessionManager.webSocket = null
                }
                Log.i("ZoyaDiagnostic", "WebSocket CLOSED. Code: $code, Reason: $reason")
                _lastStatus.value = if (reason.isNotBlank()) "Disconnected ($code): $reason" else "Disconnected ($code)"
                addMessage("WebSocket Closed: $reason")
                _zoyaState.value = ZoyaState.IDLE
            }
        })

        synchronized(sessionLock) {
            if (isStopping) {
                newSocket.cancel()
            } else {
                webSocket = newSocket
            }
        }
    }

    private fun sendInitialPrompt(ws: WebSocket) {
        val prefs = context.getSharedPreferences("ZoyaPrefs", Context.MODE_PRIVATE)
        val language = prefs.getString("assistant_language", "Bangla") ?: "Bangla"
        val msg = buildJsonObject {
            putJsonObject("clientContent") {
                putJsonArray("turns") {
                    add(buildJsonObject {
                        put("role", "user")
                        putJsonArray("parts") {
                            add(buildJsonObject {
                                put("text", "Say a 1-2 word greeting like 'Hi!' in $language.")
                            })
                        }
                    })
                }
                put("turnComplete", true)
            }
        }
        try {
            ws.send(msg.toString())
        } catch (e: Exception) {
            Log.w("ZoyaDiagnostic", "Failed to send initial prompt: ${e.message}")
        }
    }

    private fun addMessage(msg: String) {
        _messages.value = _messages.value + msg
    }

    fun stopSession() {
        val wsToClose: WebSocket?
        val wasOpen: Boolean
        synchronized(sessionLock) {
            isStopping = true
            isSetupComplete = false
            wasOpen = isSocketOpen
            isSocketOpen = false
            wsToClose = webSocket
            webSocket = null
        }

        if (wsToClose != null) {
            if (wasOpen) {
                try {
                    if (!wsToClose.close(1000, "User stopped")) {
                        wsToClose.cancel()
                    }
                } catch (_: Exception) {
                    wsToClose.cancel()
                }
            } else {
                wsToClose.cancel()
            }
        }
        _zoyaState.value = ZoyaState.IDLE
        _lastStatus.value = "Session stopped"
        addMessage("Session stopped.")
    }

    fun sendTextMessage(text: String) {
        val ws = webSocket
        if (ws == null || !isSocketOpen || !isSetupComplete || isStopping || _zoyaState.value == ZoyaState.IDLE) return
        addMessage("You: $text")
        _zoyaState.value = ZoyaState.THINKING
        val msg = buildJsonObject {
            putJsonObject("clientContent") {
                putJsonArray("turns") {
                    add(buildJsonObject {
                        put("role", "user")
                        putJsonArray("parts") {
                            add(buildJsonObject { put("text", text) })
                        }
                    })
                }
                put("turnComplete", true)
            }
        }
        try {
            ws.send(msg.toString())
        } catch (e: Exception) {
            Log.w("ZoyaDiagnostic", "Failed to send text message: ${e.message}")
        }
    }
    
    fun sendAudioData(pcmData: ShortArray, length: Int) {
        val ws = webSocket
        if (ws == null || !isSocketOpen || !isSetupComplete || isStopping || _zoyaState.value == ZoyaState.IDLE) {
            return
        }

        val byteCount = length * 2
        if (pcmByteBuffer.size < byteCount) {
            pcmByteBuffer = ByteArray(byteCount)
        }
        for (i in 0 until length) {
            val s = pcmData[i].toInt()
            pcmByteBuffer[i * 2] = (s and 0x00FF).toByte()
            pcmByteBuffer[i * 2 + 1] = (s shr 8).toByte()
        }

        val base64Data = Base64.encodeToString(pcmByteBuffer, 0, byteCount, Base64.NO_WRAP)
        val payload = """{"realtimeInput":{"mediaChunks":[{"mimeType":"audio/pcm;rate=16000","data":"$base64Data"}]}}"""
        try {
            ws.send(payload)
        } catch (e: Exception) {
            Log.w("ZoyaDiagnostic", "Failed to send audio chunk: ${e.message}")
        }
    }
    
    private fun sendSetupMessage(ws: WebSocket) {
        val prefs = context.getSharedPreferences("ZoyaPrefs", Context.MODE_PRIVATE)
        val mode = prefs.getString("assistant_mode", "Friendly") ?: "Friendly"
        val language = prefs.getString("assistant_language", "Bangla") ?: "Bangla"
        val voiceName = prefs.getString("assistant_voice", "Aoede") ?: "Aoede"

        val modeInstruction = when (mode) {
            "GF Mode" -> "Adopt a warm, affectionate, caring, playful companion tone while remaining genuinely helpful."
            "Professional" -> "Adopt a crisp, formal, efficient executive assistant tone."
            "Jarvis" -> "Adopt a witty, ultra-sharp, calm futuristic AI butler tone."
            else -> "Adopt a friendly, warm, upbeat conversational tone."
        }

        val setupMsg = buildJsonObject {
            putJsonObject("setup") {
                put("model", "models/gemini-2.5-flash-native-audio-latest")
                putJsonObject("generationConfig") {
                    putJsonArray("responseModalities") { add("AUDIO") }
                    putJsonObject("thinkingConfig") {
                        put("thinkingBudget", 0)
                    }
                    putJsonObject("speechConfig") {
                        putJsonObject("voiceConfig") {
                            putJsonObject("prebuiltVoiceConfig") {
                                put("voiceName", voiceName)
                            }
                        }
                    }
                }
                putJsonObject("realtimeInputConfig") {
                    putJsonObject("automaticActivityDetection") {
                        put("disabled", false)
                        put("startOfSpeechSensitivity", "START_SENSITIVITY_HIGH")
                        put("endOfSpeechSensitivity", "END_SENSITIVITY_HIGH")
                        put("prefixPaddingMs", 40)
                        put("silenceDurationMs", 100)
                    }
                }
                putJsonObject("systemInstruction") {
                    putJsonArray("parts") {
                        add(buildJsonObject {
                            put("text", "You are Zoya, an ultra-fast, concise AI assistant on the user's Android phone. Primary conversation language: $language. $modeInstruction\nSPEED RULE: Respond immediately in 1 short sentence max. Never narrate your plan or repeat yourself. Call tools immediately in silence.\n\nCRITICAL: DO NOT INVENT NUMBERS. NEVER DIAL 121. If the user asks to call someone by name, pass their EXACT NAME into contactName. For calls: 1. use getSimCardInfo. 2. use searchAndCallContact with useDialer=true first. 3. Ask briefly once to confirm calling. 4. After confirmation, call with useDialer=false.\n\nUI & DEVICE TOOLS: Use clickTextOnScreen, openNotificationPanel, openQuickSettings, toggleTorch, setBrightness, setVolumePercent, playMedia, searchYouTube, sendWhatsAppMessage, sendGmail, and openApp directly without preamble.")
                        })
                    }
                }
                putJsonArray("tools") {
                    add(toolsJson)
                }
            }
        }
        try {
            ws.send(setupMsg.toString())
        } catch (e: Exception) {
            Log.w("ZoyaDiagnostic", "Failed to send setup message: ${e.message}")
        }
    }

    private fun handleServerMessage(text: String) {
        try {
            val jsonMsg = json.parseToJsonElement(text).jsonObject

            if (jsonMsg.containsKey("setupComplete")) {
                isSetupComplete = true
                _lastStatus.value = "Live voice ready"
                addMessage("Connected: Zoya is ready.")
                webSocket?.let { sendInitialPrompt(it) }
            }
            if (jsonMsg.containsKey("serverContent")) {
                val serverContent = jsonMsg["serverContent"]?.jsonObject
                val modelTurn = serverContent?.get("modelTurn")?.jsonObject
                
                val interrupted = serverContent?.get("interrupted")?.jsonPrimitive
                if (interrupted?.booleanOrNull == true || interrupted?.content == "true") {
                    onInterrupt()
                    _zoyaState.value = ZoyaState.LISTENING
                }
                
                modelTurn?.get("parts")?.jsonArray?.forEach { partElement ->
                    val part = partElement.jsonObject
                    
                    if (part.containsKey("inlineData")) {
                       val dataBase64 = part["inlineData"]?.jsonObject?.get("data")?.jsonPrimitive?.content
                       if (dataBase64 != null) {
                           if (_zoyaState.value != ZoyaState.SPEAKING) {
                               _zoyaState.value = ZoyaState.SPEAKING
                           }
                           val rawBytes = Base64.decode(dataBase64, Base64.NO_WRAP)
                           onAudioOut(rawBytes)
                       }
                    }

                    if (part.containsKey("text")) {
                        val textContent = part["text"]?.jsonPrimitive?.content
                        if (!textContent.isNullOrBlank()) {
                            addMessage("Zoya: $textContent")
                        }
                    }
                }
                
                val turnComplete = serverContent?.get("turnComplete")?.jsonPrimitive
                if (turnComplete?.booleanOrNull == true || turnComplete?.content == "true") {
                    _zoyaState.value = ZoyaState.LISTENING
                }
            }
            
            if (jsonMsg.containsKey("toolCall")) {
                val toolCallObj = jsonMsg["toolCall"]?.jsonObject
                val functionCalls = toolCallObj?.get("functionCalls")?.jsonArray
                
                functionCalls?.forEach { callElement ->
                    val callObj = callElement.jsonObject
                    val id = callObj["id"]?.jsonPrimitive?.content ?: ""
                    val name = callObj["name"]?.jsonPrimitive?.content ?: ""
                    val args = callObj["args"]?.jsonObject ?: buildJsonObject { }
                    
                    executeToolAndRespond(id, name, args)
                }
            }
        } catch (e: Exception) {
            Log.e("LiveSessionManager", "Error parsing server message", e)
            addMessage("Parsing error: ${e.message}")
        }
    }
    
    private fun executeToolAndRespond(id: String, name: String, args: JsonObject) {
         _zoyaState.value = ZoyaState.THINKING
         scope.launch {
              val resultStr = toolEngine.execute(name, args)
              
              val responseMsg = buildJsonObject {
                  putJsonObject("toolResponse") {
                      putJsonArray("functionResponses") {
                          add(buildJsonObject {
                              put("id", id)
                              put("name", name)
                              putJsonObject("response") {
                                  put("result", resultStr)
                              }
                          })
                      }
                  }
              }
              val ws = webSocket
              if (ws != null && isSocketOpen && !isStopping) {
                  try {
                      ws.send(responseMsg.toString())
                  } catch (e: Exception) {
                      Log.w("ZoyaDiagnostic", "Failed to send tool response: ${e.message}")
                  }
              }
         }
    }
}
