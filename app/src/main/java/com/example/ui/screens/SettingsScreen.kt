package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.ui.components.AssistantConfig
import com.example.ui.components.AssistantPrefs
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassCardBg
import com.example.ui.theme.GlassCardElevated
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonBlueBright
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.update.GitHubUpdateChecker
import com.example.update.UpdateCheckState
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    hasApiKey: Boolean,
    assistantConfig: AssistantConfig,
    onOpenApiKeyDialog: () -> Unit,
    onUpdateAssistantConfig: (AssistantConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var permissionVersion by remember { mutableStateOf(0) }
    var savedRepo by remember { mutableStateOf(GitHubUpdateChecker.getSavedRepo(context)) }
    var showRepoDialog by remember { mutableStateOf(false) }
    var updateState by remember {
        mutableStateOf<UpdateCheckState>(
            if (savedRepo.isEmpty()) UpdateCheckState.NoRepoConfigured else UpdateCheckState.Idle
        )
    }

    val triggerUpdateCheck: (String) -> Unit = { repo ->
        if (repo.isBlank()) {
            updateState = UpdateCheckState.NoRepoConfigured
        } else {
            scope.launch {
                updateState = UpdateCheckState.Checking
                updateState = GitHubUpdateChecker.checkLatestRelease(
                    repoSlug = repo,
                    currentVersionName = BuildConfig.VERSION_NAME
                )
            }
        }
    }

    LaunchedEffect(savedRepo) {
        if (savedRepo.isNotEmpty()) {
            updateState = UpdateCheckState.Checking
            updateState = GitHubUpdateChecker.checkLatestRelease(
                repoSlug = savedRepo,
                currentVersionName = BuildConfig.VERSION_NAME
            )
        }
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionVersion++
    }

    val micGranted = remember(permissionVersion) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    val contactsGranted = remember(permissionVersion) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    }
    val phoneGranted = remember(permissionVersion) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    }

    val usingSecretsKey = remember {
        val k = BuildConfig.GEMINI_API_KEY.trim()
        k.isNotEmpty() && k != "MY_GEMINI_API_KEY" && k != "YOUR_API_KEY"
    }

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
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary
        )
        Text(
            text = "API key, voice persona & permissions",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        // API Key Card
        SettingsGlassCard {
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
                        imageVector = Icons.Filled.Key,
                        contentDescription = null,
                        tint = if (hasApiKey) NeonEmerald else NeonCrimson
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Gemini Live API Key", color = TextPrimary, fontWeight = FontWeight.Medium)
                        Text(
                            text = when {
                                hasApiKey && usingSecretsKey -> "Configured via AI Studio Secrets / Custom"
                                hasApiKey -> "Configured in App Settings"
                                else -> "Not configured yet"
                            },
                            color = if (hasApiKey) NeonEmerald else NeonCrimson,
                            fontSize = 12.sp
                        )
                    }
                }
                Button(
                    onClick = onOpenApiKeyDialog,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GlassCardElevated,
                        contentColor = NeonBlueBright
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("settings_api_key_button")
                ) {
                    Text(if (hasApiKey) "Update" else "Add Key", fontSize = 12.sp)
                }
            }
        }

        // Persona / Language / Voice Card
        SettingsGlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.RecordVoiceOver,
                    contentDescription = null,
                    tint = NeonBlueBright
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Assistant Persona & Voice", color = TextPrimary, fontWeight = FontWeight.Medium)
            }
            Spacer(modifier = Modifier.height(10.dp))

            Text("Mode", color = TextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AssistantPrefs.availableModes.take(2).forEach { mode ->
                    SettingChip(
                        label = mode,
                        selected = assistantConfig.mode == mode,
                        onClick = { onUpdateAssistantConfig(assistantConfig.copy(mode = mode)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AssistantPrefs.availableModes.drop(2).forEach { mode ->
                    SettingChip(
                        label = mode,
                        selected = assistantConfig.mode == mode,
                        onClick = { onUpdateAssistantConfig(assistantConfig.copy(mode = mode)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Language", color = TextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AssistantPrefs.availableLanguages.forEach { lang ->
                    SettingChip(
                        label = lang,
                        selected = assistantConfig.language == lang,
                        onClick = { onUpdateAssistantConfig(assistantConfig.copy(language = lang)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Voice", color = TextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AssistantPrefs.availableVoices.take(3).forEach { voice ->
                    SettingChip(
                        label = voice,
                        selected = assistantConfig.voice == voice,
                        onClick = { onUpdateAssistantConfig(assistantConfig.copy(voice = voice)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AssistantPrefs.availableVoices.drop(3).forEach { voice ->
                    SettingChip(
                        label = voice,
                        selected = assistantConfig.voice == voice,
                        onClick = { onUpdateAssistantConfig(assistantConfig.copy(voice = voice)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Permissions Card
        SettingsGlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = NeonBlueBright)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Permissions", color = TextPrimary, fontWeight = FontWeight.Medium)
                }
                if (!micGranted || !contactsGranted || !phoneGranted) {
                    Button(
                        onClick = {
                            val perms = mutableListOf(
                                Manifest.permission.RECORD_AUDIO,
                                Manifest.permission.READ_CONTACTS,
                                Manifest.permission.CALL_PHONE
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                perms.add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            launcher.launch(perms.toTypedArray())
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GlassCardElevated,
                            contentColor = NeonBlueBright
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Grant", fontSize = 12.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            PermissionRow("Microphone (Voice Live)", micGranted)
            PermissionRow("Contacts (Search & Call)", contactsGranted)
            PermissionRow("Phone (Direct Dial)", phoneGranted)
        }

        // App Updates (GitHub Releases) Card
        SettingsGlassCard {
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
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = null,
                        tint = NeonBlueBright
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("App Updates", color = TextPrimary, fontWeight = FontWeight.Medium)
                        Text(
                            text = "Current v${BuildConfig.VERSION_NAME}" +
                                if (savedRepo.isNotEmpty()) " • $savedRepo" else "",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = { showRepoDialog = true },
                    modifier = Modifier.testTag("edit_github_repo_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Configure GitHub repository",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (val state = updateState) {
                UpdateCheckState.NoRepoConfigured -> {
                    Text(
                        text = "Set your GitHub repository (owner/repo) to automatically detect new releases.",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { showRepoDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GlassCardElevated,
                            contentColor = NeonBlueBright
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("configure_update_repo_button")
                    ) {
                        Text("Link GitHub Repo", fontSize = 12.sp)
                    }
                }

                UpdateCheckState.Idle -> {
                    Button(
                        onClick = { triggerUpdateCheck(savedRepo) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GlassCardElevated,
                            contentColor = NeonBlueBright
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("check_update_button")
                    ) {
                        Text("Check for Updates", fontSize = 12.sp)
                    }
                }

                UpdateCheckState.Checking -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = NeonBlueBright
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Checking GitHub releases...", color = TextSecondary, fontSize = 13.sp)
                    }
                }

                is UpdateCheckState.UpToDate -> {
                    Text(
                        text = "You're up to date (${state.latestTag})",
                        color = NeonEmerald,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { triggerUpdateCheck(savedRepo) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GlassCardElevated,
                                contentColor = NeonBlueBright
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("check_update_button")
                        ) {
                            Text("Check Again", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(state.htmlUrl))
                                context.startActivity(intent)
                            },
                            border = BorderStroke(1.dp, GlassBorder),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("View Release", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }

                is UpdateCheckState.UpdateAvailable -> {
                    Text(
                        text = "New Release Available: ${state.release.tagName}",
                        color = NeonAmber,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (state.release.releaseNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = state.release.releaseNotes,
                            color = TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val targetUrl = state.release.apkDownloadUrl ?: state.release.htmlUrl
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
                                context.startActivity(intent)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonBlue,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("download_update_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (state.release.apkDownloadUrl != null) "Download APK" else "Open Release",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        OutlinedButton(
                            onClick = { triggerUpdateCheck(savedRepo) },
                            border = BorderStroke(1.dp, GlassBorder),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("check_update_button")
                        ) {
                            Text("Refresh", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }

                is UpdateCheckState.Error -> {
                    Text(
                        text = state.message,
                        color = NeonCrimson,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { triggerUpdateCheck(savedRepo) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GlassCardElevated,
                            contentColor = NeonBlueBright
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("check_update_button")
                    ) {
                        Text("Retry", fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(104.dp))
    }

    if (showRepoDialog) {
        var repoInput by remember(savedRepo) { mutableStateOf(savedRepo) }
        AlertDialog(
            onDismissRequest = { showRepoDialog = false },
            containerColor = GlassCardBg,
            title = { Text("GitHub Repository", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter your GitHub repository as owner/repo or paste the GitHub URL.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        placeholder = { Text("username/zoya-assistant") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val normalized = GitHubUpdateChecker.saveRepo(context, repoInput)
                        savedRepo = normalized
                        showRepoDialog = false
                        triggerUpdateCheck(normalized)
                    }
                ) {
                    Text("Save & Check", color = NeonBlueBright)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRepoDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = TextSecondary, fontSize = 13.sp)
        Text(
            text = if (granted) "Granted" else "Needed",
            color = if (granted) NeonEmerald else TextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun SettingsGlassCard(
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = GlassCardBg,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun SettingChip(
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
                fontSize = 12.sp,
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
