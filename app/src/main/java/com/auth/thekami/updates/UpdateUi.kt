package com.auth.thekami.updates

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.auth.thekami.R
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType

internal val LocalUpdates = staticCompositionLocalOf<UpdateCenter> { error("Missing update host") }

internal fun Context.openPublicPage(url: String, play: Boolean = false) {
    fun open(store: Boolean) = try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { if (store) setPackage(PlayPackage) })
        true
    } catch (_: android.content.ActivityNotFoundException) { false }
      catch (_: SecurityException) { false }
    if (!(play && open(true)) && !open(false)) Toast.makeText(this, R.string.no_link_app, Toast.LENGTH_SHORT).show()
}

@Composable
internal fun UpdateHost(content: @Composable () -> Unit) {
    val updates: UpdateCenter = viewModel()
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == com.google.android.play.core.install.model.ActivityResult.RESULT_IN_APP_UPDATE_FAILED) {
            Toast.makeText(context, R.string.update_failed, Toast.LENGTH_SHORT).show()
        }
    }
    fun install() {
        updates.dismiss()
        if (!updates.play) {
            context.openPublicPage(ReleasePage)
            return
        }
        val info = updates.playInfo
        val launched = try {
            info != null && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) &&
                updates.manager.startUpdateFlowForResult(info, launcher,
                    AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build())
        } catch (_: Exception) { false }
        if (!launched) context.openPublicPage(PlayListing, play = true)
    }
    CompositionLocalProvider(LocalUpdates provides updates) { content() }
    // Never cover the scanner, backup review, password entry or an account editor.
    if (!updates.allowPrompt) return
    LaunchedEffect(updates.resumeInstall) { if (updates.resumeInstall) install() }
    if (updates.prompt && !updates.resumeInstall) AlertDialog(onDismissRequest = updates::dismiss,
        title = { Text(stringResource(R.string.update_available)) },
        text = { Text(if (updates.play) stringResource(R.string.play_available) else
            stringResource(R.string.github_available, updates.tag.orEmpty())) },
        confirmButton = { Button(::install) { Text(stringResource(if (updates.play) R.string.update_now else R.string.open_release)) } },
        dismissButton = { TextButton(updates::dismiss) { Text(stringResource(R.string.later)) } })
}

@Composable
internal fun UpdatePromptTarget(checkOnResume: Boolean) {
    val updates = LocalUpdates.current
    LifecycleResumeEffect(updates) {
        updates.allowPrompt = true
        if (checkOnResume) updates.check()
        onPauseOrDispose { updates.allowPrompt = false }
    }
}
