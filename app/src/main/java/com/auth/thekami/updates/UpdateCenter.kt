package com.auth.thekami.updates

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.play.core.appupdate.*
import com.google.android.play.core.install.model.UpdateAvailability
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*
import org.json.JSONObject

internal const val PlayPackage = "com.android.vending"
internal const val PlayListing = "https://play.google.com/store/apps/details?id=com.auth.thekami"
internal const val PlayDeveloperPage = "https://play.google.com/store/apps/dev?id=8580703469843686933"
internal const val ReleasePage = "https://github.com/thekami-co/KamiAuth/releases/latest"

@Suppress("DEPRECATION")
internal fun fromPlay(context: Context): Boolean = runCatching {
    val pm = context.packageManager
    if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(context.packageName).installingPackageName == PlayPackage
    else pm.getInstallerPackageName(context.packageName) == PlayPackage
}.getOrDefault(false)

internal enum class CheckStatus { IDLE, CHECKING, CURRENT, FAILED, AVAILABLE }

internal class UpdateCenter(app: Application) : AndroidViewModel(app) {
    val play = fromPlay(app)
    val manager by lazy { AppUpdateManagerFactory.create(app) }
    private val prefs = app.getSharedPreferences("release-check", Context.MODE_PRIVATE)
    private val version = app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
    private val key = "$play-$version"
    private var operation: Job? = null
    var automatic by mutableStateOf(prefs.getBoolean("automatic", true))
        private set
    var status by mutableStateOf(CheckStatus.IDLE)
        private set
    var playInfo by mutableStateOf<AppUpdateInfo?>(null)
        private set
    var tag by mutableStateOf<String?>(null)
        private set
    var prompt by mutableStateOf(false)
        private set
    var resumeInstall by mutableStateOf(false)
        private set
    var allowPrompt by mutableStateOf(false)

    fun setAutomaticChecks(value: Boolean) {
        automatic = value
        prefs.edit().putBoolean("automatic", value).apply()
        if (!value) {
            operation?.cancel()
            if (status == CheckStatus.CHECKING) status = CheckStatus.IDLE
            dismiss()
        }
    }

    fun dismiss() { prompt = false; resumeInstall = false }

    fun check(manual: Boolean = false) {
        if (operation?.isActive == true) {
            if (!manual || status == CheckStatus.CHECKING) return
            operation?.cancel()
        }
        val now = System.currentTimeMillis()
        val due = shouldCheck(now, prefs.getLong("success$key", 0), prefs.getLong("attempt$key", 0))
        // Play can have an unfinished immediate update when the Activity resumes.
        if (!manual && (!automatic || (!play && !due))) return
        val notify = manual || due
        if (notify) {
            status = CheckStatus.CHECKING
            prefs.edit().putLong("attempt$key", now).apply()
        }
        operation = viewModelScope.launch {
            try {
                val available = if (play) {
                    val info = withTimeoutOrNull(12_000L) { playUpdate() } ?: error("Play timeout")
                    resumeInstall = info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                    if (!notify && !resumeInstall) return@launch
                    playInfo = info
                    require(info.updateAvailability() != UpdateAvailability.UNKNOWN)
                    resumeInstall || info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                } else {
                    val remote = withContext(Dispatchers.IO) { latestGitHubTag() }
                    tag = remote
                    newerRelease(version, remote)
                }
                prefs.edit().putLong("success$key", now).apply()
                status = if (available) CheckStatus.AVAILABLE else CheckStatus.CURRENT
                prompt = available
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (notify) status = CheckStatus.FAILED }
        }
    }

    private suspend fun playUpdate() = suspendCancellableCoroutine<AppUpdateInfo> { result ->
        manager.appUpdateInfo.addOnCompleteListener { task ->
            if (result.isActive) {
                if (task.isSuccessful) result.resumeWith(Result.success(task.result))
                else result.resumeWith(Result.failure(task.exception ?: IllegalStateException()))
            }
        }
    }
}

private fun latestGitHubTag(): String {
    val url = URL("https://api.github.com/repos/thekami-co/KamiAuth/releases/latest")
    val request = url.openConnection() as HttpsURLConnection
    try {
        request.instanceFollowRedirects = false
        request.connectTimeout = 5000
        request.readTimeout = 5000
        request.setRequestProperty("User-Agent", "KamiAuth-UpdateCheck")
        request.setRequestProperty("Accept", "application/vnd.github+json")
        check(request.responseCode == 200)
        val body = request.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
            val buffer = CharArray(4096)
            buildString {
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    require(count > 0 && length + count <= 262144)
                    append(buffer, 0, count)
                }
            }
        }
        val release = JSONObject(body)
        require(!release.getBoolean("draft") && !release.getBoolean("prerelease"))
        return release.getString("tag_name").also { require(newerRelease("0.0.0", it)) }
    } finally { request.disconnect() }
}
