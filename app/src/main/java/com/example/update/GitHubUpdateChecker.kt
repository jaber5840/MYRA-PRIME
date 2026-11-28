package com.example.update

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class GitHubReleaseInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val publishedAt: String
)

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object NoRepoConfigured : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(val currentVersion: String, val latestTag: String, val htmlUrl: String) : UpdateCheckState
    data class UpdateAvailable(val currentVersion: String, val release: GitHubReleaseInfo) : UpdateCheckState
    data class Error(val message: String) : UpdateCheckState
}

object GitHubUpdateChecker {
    private const val PREFS_NAME = "ZoyaPrefs"
    private const val KEY_GITHUB_REPO = "github_update_repo"
    const val DEFAULT_GITHUB_REPO = "jaber5840/MYRA-PRIME"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    fun getSavedRepo(context: Context): String {
        val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_GITHUB_REPO, "")?.trim().orEmpty()
        return saved.ifEmpty { DEFAULT_GITHUB_REPO }
    }

    fun saveRepo(context: Context, rawInput: String): String {
        val normalized = normalizeRepoSlug(rawInput)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GITHUB_REPO, normalized)
            .apply()
        return normalized
    }

    fun normalizeRepoSlug(rawInput: String): String {
        val cleaned = rawInput.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .removeSuffix(".git")
            .trim('/')
        val parts = cleaned.split("/").filter { it.isNotBlank() }
        return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else ""
    }

    suspend fun checkLatestRelease(
        repoSlug: String,
        currentVersionName: String
    ): UpdateCheckState = withContext(Dispatchers.IO) {
        val normalized = normalizeRepoSlug(repoSlug)
        if (normalized.isEmpty()) {
            return@withContext UpdateCheckState.NoRepoConfigured
        }

        val url = "https://api.github.com/repos/$normalized/releases/latest"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "ZoyaAssistant-Android")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errorMsg = when (response.code) {
                        404 -> "No published release found for $normalized."
                        403 -> "GitHub API rate limit reached. Try again later."
                        else -> "GitHub check failed (HTTP ${response.code})."
                    }
                    return@withContext UpdateCheckState.Error(errorMsg)
                }

                val bodyStr = response.body?.string().orEmpty()
                if (bodyStr.isBlank()) {
                    return@withContext UpdateCheckState.Error("Empty response from GitHub.")
                }

                val obj = json.parseToJsonElement(bodyStr).jsonObject
                val tagName = obj["tag_name"]?.jsonPrimitive?.content.orEmpty()
                if (tagName.isBlank()) {
                    return@withContext UpdateCheckState.Error("Release tag missing in GitHub response.")
                }

                val title = obj["name"]?.jsonPrimitive?.content?.ifBlank { tagName } ?: tagName
                val notes = obj["body"]?.jsonPrimitive?.content.orEmpty()
                val htmlUrl = obj["html_url"]?.jsonPrimitive?.content
                    ?: "https://github.com/$normalized/releases"
                val publishedAt = obj["published_at"]?.jsonPrimitive?.content.orEmpty()

                val apkAssetUrl = obj["assets"]?.jsonArray
                    ?.mapNotNull { it.jsonObject }
                    ?.firstOrNull { asset ->
                        val name = asset["name"]?.jsonPrimitive?.content.orEmpty()
                        name.endsWith(".apk", ignoreCase = true)
                    }
                    ?.get("browser_download_url")?.jsonPrimitive?.content

                val release = GitHubReleaseInfo(
                    tagName = tagName,
                    title = title,
                    releaseNotes = notes,
                    htmlUrl = htmlUrl,
                    apkDownloadUrl = apkAssetUrl,
                    publishedAt = publishedAt
                )

                if (isNewerVersion(tagName, currentVersionName)) {
                    UpdateCheckState.UpdateAvailable(currentVersionName, release)
                } else {
                    UpdateCheckState.UpToDate(currentVersionName, tagName, htmlUrl)
                }
            }
        } catch (e: Exception) {
            UpdateCheckState.Error(e.localizedMessage ?: "Failed to connect to GitHub.")
        }
    }

    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = parseVersionParts(remoteTag)
        val localParts = parseVersionParts(currentVersion)
        if (remoteParts.isEmpty() || localParts.isEmpty()) {
            return remoteTag.trim().removePrefix("v").removePrefix("V") !=
                currentVersion.trim().removePrefix("v").removePrefix("V")
        }
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    private fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        return cleaned.split(".")
            .mapNotNull { segment -> segment.filter { it.isDigit() }.toIntOrNull() }
    }
}
