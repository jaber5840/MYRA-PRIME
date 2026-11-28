package com.example

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.live.LiveSessionManager
import com.example.live.ZoyaState
import com.example.tools.ToolExecutionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

class ZoyaForegroundService : Service() {

    private val job = Job()
    private val scope = CoroutineScope(Dispatchers.IO + job)

    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var acousticEchoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null

    lateinit var liveSessionManager: LiveSessionManager
    private lateinit var toolEngine: ToolExecutionEngine

    private var isRecording = false

    // Configuration for Gemini Live Audio (16kHz, Mono, PCM 16-bit)
    private val sampleRate = 16000
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT

    // Configuration for audio output (24kHz, Mono, PCM 16-bit)
    private val outputSampleRate = 24000
    private val outChannelConfig = AudioFormat.CHANNEL_OUT_MONO

    companion object {
        var currentState: ZoyaState = ZoyaState.IDLE
            private set
        var onStateChange: ((ZoyaState) -> Unit)? = null

        private val _stateFlow = kotlinx.coroutines.flow.MutableStateFlow(ZoyaState.IDLE)
        val stateFlow: kotlinx.coroutines.flow.StateFlow<ZoyaState> = _stateFlow.asStateFlow()

        private val _messages = kotlinx.coroutines.flow.MutableStateFlow<List<String>>(emptyList())
        val messages: kotlinx.coroutines.flow.StateFlow<List<String>> = _messages.asStateFlow()

        private val _lastStatus = kotlinx.coroutines.flow.MutableStateFlow("")
        val lastStatus: kotlinx.coroutines.flow.StateFlow<String> = _lastStatus.asStateFlow()

        private val _audioLevel = kotlinx.coroutines.flow.MutableStateFlow(0f)
        val audioLevel: kotlinx.coroutines.flow.StateFlow<Float> = _audioLevel.asStateFlow()

        private val _isVoiceEnabled = kotlinx.coroutines.flow.MutableStateFlow(true)
        val isVoiceEnabled: kotlinx.coroutines.flow.StateFlow<Boolean> = _isVoiceEnabled.asStateFlow()

        fun setVoiceEnabled(enabled: Boolean) {
            _isVoiceEnabled.value = enabled
            if (!enabled) {
                activeService?.clearAudioOutput()
            }
        }

        // Provide a way to send message from UI to active service if it exists
        var activeService: ZoyaForegroundService? = null
    }

    override fun onCreate() {
        super.onCreate()
        try {
            activeService = this
            toolEngine = ToolExecutionEngine(this)
            
            val onAudioOut: (ByteArray) -> Unit = { audioData ->
                playAudio(audioData)
            }
            
            val onInterruptOut: () -> Unit = {
                try {
                    audioOutputQueue.clear()
                    if (audioTrack?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        audioTrack?.pause()
                        audioTrack?.flush()
                        audioTrack?.play()
                    }
                } catch (e: Exception) {
                    Log.e("ZoyaDiagnostic", "Error flushing track on interrupt", e)
                }
            }
            
            liveSessionManager = LiveSessionManager(this, toolEngine, onAudioOut, onInterruptOut)

            createNotificationChannel()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    startForeground(1, createNotification(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
                } catch (e: Exception) {
                    try { startForeground(1, createNotification()) } catch(e: Exception) { }
                }
            } else {
                try { startForeground(1, createNotification()) } catch(e: Exception) { }
            }

            scope.launch {
                liveSessionManager.zoyaState.collect { state ->
                    currentState = state
                    _stateFlow.value = state
                    onStateChange?.invoke(state)
                }
            }
            scope.launch {
                liveSessionManager.messages.collect { msgList ->
                    _messages.value = msgList
                }
            }
            scope.launch {
                liveSessionManager.lastStatus.collect { status ->
                    _lastStatus.value = status
                }
            }

            initAudioTrack()
            startMicrophoneLoop()
            liveSessionManager.startSession()
        } catch (e: Exception) {
            Log.e("ZoyaService", "Error in onCreate", e)
        }
    }

    private val audioOutputQueue = java.util.concurrent.LinkedBlockingQueue<ByteArray>()
    private var isAudioPlaybackActive = false

    private fun startAudioPlaybackLoop() {
        isAudioPlaybackActive = true
        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            } catch (_: Exception) {}
            while (isActive && isAudioPlaybackActive) {
                try {
                    val data = audioOutputQueue.poll(15, java.util.concurrent.TimeUnit.MILLISECONDS)
                    if (data != null) {
                        if (audioTrack?.playState != AudioTrack.PLAYSTATE_PLAYING) {
                            audioTrack?.play()
                        }
                        audioTrack?.write(data, 0, data.size)
                    }
                } catch (e: Exception) {
                    Log.e("ZoyaDiagnostic", "Playback loop error", e)
                }
            }
        }
    }

    private fun initAudioTrack() {
        try {
            val minBuf = AudioTrack.getMinBufferSize(outputSampleRate, outChannelConfig, audioFormat)
            val finalBuf = if (minBuf > 0) minBuf else 4096

            val builder = AudioTrack.Builder()
                .setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(audioFormat)
                        .setSampleRate(outputSampleRate)
                        .setChannelMask(outChannelConfig)
                        .build()
                )
                .setBufferSizeInBytes(finalBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }

            audioTrack = builder.build()
            audioTrack?.play()
            startAudioPlaybackLoop()
        } catch (e: Exception) {
            Log.e("ZoyaService", "Error initializing AudioTrack", e)
        }
    }

    private var lastOutLevelTime = 0L

    private fun playAudio(data: ByteArray) {
        if (!_isVoiceEnabled.value) return
        try {
            audioOutputQueue.offer(data)
            val now = System.currentTimeMillis()
            if (data.size >= 2 && now - lastOutLevelTime >= 40L) {
                lastOutLevelTime = now
                var sum = 0L
                val samples = minOf(data.size / 2, 320)
                for (i in 0 until samples) {
                    val sample = (data[i * 2].toInt() and 0xFF) or (data[i * 2 + 1].toInt() shl 8)
                    sum += abs(sample.toShort().toLong())
                }
                val normalized = ((sum.toFloat() / samples) / 6000f).coerceIn(0f, 1f)
                _audioLevel.value = maxOf(_audioLevel.value * 0.55f, normalized)
            }
        } catch (e: Exception) {
            Log.e("ZoyaDiagnostic", "Error queueing audio", e)
        }
    }

    fun clearAudioOutput() {
        try {
            audioOutputQueue.clear()
            if (audioTrack?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                audioTrack?.pause()
                audioTrack?.flush()
                audioTrack?.play()
            }
        } catch (e: Exception) {
            Log.e("ZoyaDiagnostic", "Error clearing audio output", e)
        }
    }

    private fun startMicrophoneLoop() {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Log.e("ZoyaDiagnostic", "Missing RECORD_AUDIO permission")
            return
        }

        try {
            val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
            // 20ms of audio at 16kHz = 320 samples (640 bytes) for real-time low-latency streaming
            val chunkSize = 320
            val finalBuf = if (minBuf > 0) maxOf(minBuf, chunkSize * 8) else 4096

            Log.i("ZoyaDiagnostic", "Starting low-latency microphone recording. bufSize=$finalBuf, chunk=$chunkSize")

            val ctx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                createAttributionContext("zoya_audio")
            } else {
                this
            }
            audioRecord = AudioRecord.Builder()
                .setContext(ctx)
                .setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelConfig)
                        .setEncoding(audioFormat)
                        .build()
                )
                .setBufferSizeInBytes(finalBuf)
                .build()

            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                Log.e("ZoyaDiagnostic", "AudioRecord initialization failed!")
                return
            }

            val sessionId = audioRecord?.audioSessionId ?: 0
            if (sessionId != 0) {
                try {
                    if (AcousticEchoCanceler.isAvailable()) {
                        acousticEchoCanceler = AcousticEchoCanceler.create(sessionId)?.apply {
                            enabled = true
                        }
                    }
                    if (NoiseSuppressor.isAvailable()) {
                        noiseSuppressor = NoiseSuppressor.create(sessionId)?.apply {
                            enabled = true
                        }
                    }
                } catch (e: Exception) {
                    Log.w("ZoyaDiagnostic", "AudioFX init skipped: ${e.message}")
                }
            }

            audioRecord?.startRecording()
            isRecording = true

            scope.launch(Dispatchers.IO) {
                try {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
                } catch (_: Exception) {}
                val audioBuffer = ShortArray(chunkSize)
                while (isActive && isRecording) {
                    try {
                        val readResult = audioRecord?.read(audioBuffer, 0, chunkSize) ?: 0
                        if (readResult > 0) {
                            processAudio(audioBuffer, readResult)
                        } else if (readResult < 0) {
                            Log.e("ZoyaDiagnostic", "Microphone read failed: $readResult")
                        }
                    } catch (e: Exception) {
                        Log.e("ZoyaDiagnostic", "Error reading audio", e)
                    }
                }
                Log.i("ZoyaDiagnostic", "Microphone loop stopped.")
            }
        } catch (e: Exception) {
            Log.e("ZoyaDiagnostic", "Error starting microphone", e)
        }
    }

    private var silentChunkCount = 0
    private var lastUiLevelTime = 0L
    private val silenceBuffer = ShortArray(320)

    private fun processAudio(buffer: ShortArray, length: Int) {
        val state = liveSessionManager.zoyaState.value

        var sum = 0L
        for (i in 0 until length) {
            sum += abs(buffer[i].toLong())
        }
        val avg = if (length > 0) sum.toFloat() / length else 0f
        val micNormalized = (avg / 3500f).coerceIn(0f, 1f)

        val now = System.currentTimeMillis()
        if (now - lastUiLevelTime >= 40L) {
            lastUiLevelTime = now
            if (state == ZoyaState.LISTENING) {
                _audioLevel.value = (_audioLevel.value * 0.4f + micNormalized * 0.6f).coerceIn(0f, 1f)
            } else if (state != ZoyaState.SPEAKING) {
                _audioLevel.value = (_audioLevel.value * 0.65f).coerceIn(0f, 1f)
            }
        }

        if (state != ZoyaState.IDLE) {
            // Higher barge-in threshold while Zoya is speaking avoids echo stalling Gemini's turn completion;
            // crisp speech threshold + 80ms hangover in LISTENING gives instant end-of-speech detection.
            val voiceThreshold = if (state == ZoyaState.SPEAKING) 900f else 230f
            if (avg >= voiceThreshold) {
                silentChunkCount = 0
                liveSessionManager.sendAudioData(buffer, length)
            } else {
                silentChunkCount++
                if (silentChunkCount <= 4 && state != ZoyaState.SPEAKING) {
                    liveSessionManager.sendAudioData(buffer, length)
                } else {
                    liveSessionManager.sendAudioData(silenceBuffer, minOf(length, silenceBuffer.size))
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    fun sendTextMessage(text: String) {
        liveSessionManager.sendTextMessage(text)
    }

    fun reconnectSession() {
        liveSessionManager.startSession()
    }

    fun restartWithNewVoice() {
        scope.launch {
            liveSessionManager.stopSession()
            delay(150)
            liveSessionManager.startSession()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        activeService = null
        isRecording = false
        isAudioPlaybackActive = false
        currentState = ZoyaState.IDLE
        _stateFlow.value = ZoyaState.IDLE
        _audioLevel.value = 0f
        onStateChange?.invoke(currentState)
        audioOutputQueue.clear()
        try { acousticEchoCanceler?.release() } catch (e: Exception) {}
        try { noiseSuppressor?.release() } catch (e: Exception) {}
        acousticEchoCanceler = null
        noiseSuppressor = null
        try { audioRecord?.stop() } catch (e: Exception) {}
        try { audioRecord?.release() } catch (e: Exception) {}
        try { audioTrack?.stop() } catch (e: Exception) {}
        try { audioTrack?.release() } catch (e: Exception) {}
        try { liveSessionManager.stopSession() } catch (e: Exception) {}
        job.cancel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                "ZOYA_CHANNEL",
                "Zoya Assistant Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(serviceChannel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, "ZOYA_CHANNEL")
            .setContentTitle("Zoya is listening...")
            .setContentText("Background assistant active.")
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
