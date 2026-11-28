package com.example.ui.components

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SystemSnapshot(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val ramUsagePercent: Int,
    val dayNumber: String,
    val weekdayMonth: String,
    val timeText: String
)

data class VoiceOption(
    val styleLabel: String,
    val voiceName: String,
    val description: String
)

data class AssistantConfig(
    val mode: String,
    val language: String,
    val voice: String
)

object AssistantPrefs {
    private const val PREFS_NAME = "ZoyaPrefs"
    const val KEY_MODE = "assistant_mode"
    const val KEY_LANGUAGE = "assistant_language"
    const val KEY_VOICE = "assistant_voice"

    val availableModes = listOf("Friendly", "GF Mode", "Professional", "Jarvis")
    val availableLanguages = listOf("Bangla", "English", "Hindi")

    val voiceCatalog = listOf(
        VoiceOption("Halki-phulki", "Aoede", "Breezy & natural"),
        VoiceOption("Damdaar", "Kore", "Firm & expressive"),
        VoiceOption("Jawaan", "Leda", "Youthful & cute"),
        VoiceOption("Chamakdaar", "Zephyr", "Bright & cheerful"),
        VoiceOption("Josheeli", "Laomedeia", "Upbeat & lively"),
        VoiceOption("Mulaayam", "Despina", "Soft & gentle"),
        VoiceOption("Saaf", "Erinome", "Clear & articulate"),
        VoiceOption("Befikar", "Callirrhoe", "Easy-going & warm"),
        VoiceOption("Chamakdaar", "Autonoe", "Bright & sweet"),
        VoiceOption("Mature", "Gacrux", "Calm & mature"),
        VoiceOption("Playful", "Puck", "Playful & crisp"),
        VoiceOption("Deep", "Charon", "Deep & steady"),
        VoiceOption("Bold", "Fenrir", "Bold & energetic")
    )

    val availableVoices = voiceCatalog.map { it.voiceName }

    fun styleForVoice(voiceName: String): String {
        return voiceCatalog.firstOrNull { it.voiceName == voiceName }?.styleLabel ?: voiceName
    }

    fun loadConfig(context: Context): AssistantConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AssistantConfig(
            mode = prefs.getString(KEY_MODE, "Friendly") ?: "Friendly",
            language = prefs.getString(KEY_LANGUAGE, "Bangla") ?: "Bangla",
            voice = prefs.getString(KEY_VOICE, "Aoede") ?: "Aoede"
        )
    }

    fun saveConfig(context: Context, mode: String, language: String, voice: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_MODE, mode)
            .putString(KEY_LANGUAGE, language)
            .putString(KEY_VOICE, voice)
            .apply()
    }
}

fun readSystemSnapshot(context: Context): SystemSnapshot {
    val batteryStatus: Intent? = IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { filter ->
        context.registerReceiver(null, filter)
    }
    val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val batteryPct = if (level >= 0 && scale > 0) {
        ((level * 100f) / scale).toInt().coerceIn(0, 100)
    } else {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 100
    }
    val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL

    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    val ramUsagePercent = if (activityManager != null) {
        activityManager.getMemoryInfo(memInfo)
        if (memInfo.totalMem > 0L) {
            (((memInfo.totalMem - memInfo.availMem).toDouble() / memInfo.totalMem.toDouble()) * 100.0)
                .toInt().coerceIn(0, 100)
        } else 0
    } else 0

    val now = Date()
    val dayNumber = SimpleDateFormat("dd", Locale.getDefault()).format(now)
    val weekdayMonth = SimpleDateFormat("EEE, MMM", Locale.getDefault()).format(now)
    val timeText = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)

    return SystemSnapshot(
        batteryPercent = batteryPct,
        isCharging = isCharging,
        ramUsagePercent = ramUsagePercent,
        dayNumber = dayNumber,
        weekdayMonth = weekdayMonth,
        timeText = timeText
    )
}
