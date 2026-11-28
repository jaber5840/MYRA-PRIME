package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.accessibility.ZoyaAccessibilityService
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassCardBg
import com.example.ui.theme.GlassCardElevated
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonBlueBright
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ControlsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val audioManager = remember {
        val ctx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.createAttributionContext("zoya_audio")
        } else context
        ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volumeLevel by remember {
        mutableFloatStateOf(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume.toFloat()
        )
    }

    var torchOn by remember { mutableStateOf(false) }
    var brightnessLevel by remember {
        val current = try {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        } catch (_: Exception) {
            128
        }
        mutableFloatStateOf((current / 255f).coerceIn(0.05f, 1f))
    }
    val accessibilityEnabled = ZoyaAccessibilityService.instance != null

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Device Controls",
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary
        )
        Text(
            text = "Real-time hardware & accessibility controls",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        // Volume Control Card
        ControlGlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = NeonBlueBright
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Media Volume", color = TextPrimary, fontWeight = FontWeight.Medium)
                }
                Text("${(volumeLevel * 100).toInt()}%", color = NeonBlueBright, fontSize = 13.sp)
            }
            Slider(
                value = volumeLevel,
                onValueChange = { fraction ->
                    volumeLevel = fraction
                    val target = (fraction * maxVolume).toInt().coerceIn(0, maxVolume)
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                },
                colors = SliderDefaults.colors(
                    thumbColor = NeonBlueBright,
                    activeTrackColor = NeonBlue,
                    inactiveTrackColor = GlassBorder
                ),
                modifier = Modifier.testTag("volume_slider")
            )
        }

        // Brightness Control Card
        ControlGlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Brightness6,
                        contentDescription = null,
                        tint = NeonAmber
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Screen Brightness", color = TextPrimary, fontWeight = FontWeight.Medium)
                }
                Text("${(brightnessLevel * 100).toInt()}%", color = NeonAmber, fontSize = 13.sp)
            }
            Slider(
                value = brightnessLevel,
                onValueChange = { fraction ->
                    if (!Settings.System.canWrite(context)) {
                        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                            data = Uri.parse("package:${context.packageName}")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        Toast.makeText(context, "Allow Modify System Settings to control brightness", Toast.LENGTH_SHORT).show()
                    } else {
                        brightnessLevel = fraction
                        val value = (fraction * 255).toInt().coerceIn(5, 255)
                        Settings.System.putInt(
                            context.contentResolver,
                            Settings.System.SCREEN_BRIGHTNESS_MODE,
                            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                        )
                        Settings.System.putInt(
                            context.contentResolver,
                            Settings.System.SCREEN_BRIGHTNESS,
                            value
                        )
                    }
                },
                colors = SliderDefaults.colors(
                    thumbColor = NeonAmber,
                    activeTrackColor = NeonAmber,
                    inactiveTrackColor = GlassBorder
                ),
                modifier = Modifier.testTag("brightness_slider")
            )
        }

        // Torch / Flashlight Toggle Card
        ControlGlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (torchOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                        contentDescription = null,
                        tint = if (torchOn) NeonAmber else TextSecondary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Flashlight / Torch", color = TextPrimary, fontWeight = FontWeight.Medium)
                        Text(
                            if (torchOn) "Active" else "Off",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }
                Switch(
                    checked = torchOn,
                    onCheckedChange = { enabled ->
                        try {
                            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                            val camId = cm.cameraIdList.firstOrNull()
                            if (camId != null) {
                                cm.setTorchMode(camId, enabled)
                                torchOn = enabled
                            } else {
                                Toast.makeText(context, "No camera flash available", Toast.LENGTH_SHORT).show()
                            }
                        } catch (e: Exception) {
                            Toast.makeText(context, "Flashlight unavailable: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = TextPrimary,
                        checkedTrackColor = NeonBlue
                    ),
                    modifier = Modifier.testTag("torch_switch")
                )
            }
        }

        // Accessibility & Screen Automation Card
        ControlGlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccessibilityNew,
                        contentDescription = null,
                        tint = if (accessibilityEnabled) NeonEmerald else TextSecondary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Screen Auto-Click Service", color = TextPrimary, fontWeight = FontWeight.Medium)
                        Text(
                            if (accessibilityEnabled) "Connected & ready" else "Required for auto-clicking & quick panels",
                            color = if (accessibilityEnabled) NeonEmerald else TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        context.startActivity(intent)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GlassCardElevated,
                        contentColor = NeonBlueBright
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("accessibility_settings_button")
                ) {
                    Text(if (accessibilityEnabled) "Manage" else "Enable", fontSize = 12.sp)
                }
            }

            if (accessibilityEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            ZoyaAccessibilityService.instance?.performGlobalAction(
                                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GlassCardElevated),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Notifications", fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            ZoyaAccessibilityService.instance?.performGlobalAction(
                                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GlassCardElevated),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Quick Panel", fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(104.dp))
    }
}

@Composable
private fun ControlGlassCard(
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = GlassCardBg,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}
