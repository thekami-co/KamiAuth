package com.auth.thekami.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.auth.thekami.MainActivity
import com.auth.thekami.fileio.BackupScreen
import com.auth.thekami.settings.AppSettings
import com.auth.thekami.ui.about.AboutScreen
import com.auth.thekami.ui.addaccount.AddAccountScreen
import com.auth.thekami.ui.onboarding.OnboardingScreen
import com.auth.thekami.ui.onboarding.SetupActions
import com.auth.thekami.ui.otplist.AccountAction
import com.auth.thekami.ui.otplist.AccountManagementScreen
import com.auth.thekami.ui.otplist.EditAccountScreen
import com.auth.thekami.ui.otplist.OtpListScreen
import com.auth.thekami.ui.otplist.ReorderScreen
import com.auth.thekami.ui.settings.SettingsPage
import com.auth.thekami.ui.settings.SettingsScreen
import com.auth.thekami.ui.settings.SettingsViewModel

@Composable
fun KamiAuthNavGraph(settings: AppSettings, shortcut: String?, consumeShortcut: () -> Unit) {
    val nav = rememberNavController()
    val currentSettings = rememberUpdatedState(settings)
    val start = remember { if (settings.onboardingDone) Screen.OtpList.route else Screen.Welcome.route }
    val back: () -> Unit = { nav.popBackStack() }
    val manual: () -> Unit = { nav.navigate(Screen.Manual.route) { launchSingleTop = true } }
    val scan: () -> Unit = { nav.navigate(Screen.AddAccount.route) { launchSingleTop = true } }
    val openSettings: () -> Unit = { nav.navigate(Screen.Settings.route) { launchSingleTop = true } }
    val reorder: () -> Unit = { nav.navigate("reorder") { launchSingleTop = true } }
    val backup: () -> Unit = { nav.navigate(Screen.Backup.route) { launchSingleTop = true } }
    val backupTarget: (String?) -> Unit = { target ->
        when (target) {
            null -> backup()
            "trash", "duplicates" -> nav.navigate(target)
            else -> nav.navigate("backup/$target")
        }
    }
    val setup: SettingsViewModel = hiltViewModel()
    val finishSetup: () -> Unit = { setup.finishOnboarding("") }
    val setupActions = remember(nav) {
        SetupActions(
            scan = { nav.navigate("setup_scan") { launchSingleTop = true } },
            manual = { nav.navigate("setup_manual") { launchSingleTop = true } },
            importFile = { nav.navigate("setup_file") { launchSingleTop = true } }
        )
    }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    NavHost(nav, startDestination = start,
        enterTransition = { fadeIn(tween(190)) + slideInHorizontally(tween(240)) { direction * it / 12 } },
        exitTransition = { fadeOut(tween(140)) + slideOutHorizontally(tween(200)) { -direction * it / 24 } },
        popEnterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(210)) { -direction * it / 24 } },
        popExitTransition = { fadeOut(tween(140)) + slideOutHorizontally(tween(200)) { direction * it / 12 } }
    ) {
        composable(Screen.Welcome.route) {
            val busy by setup.busy.collectAsStateWithLifecycle()
            val error by setup.error.collectAsStateWithLifecycle()
            OnboardingScreen(finishSetup, setupActions, busy, error)
        }
        composable("setup_file") { BackupScreen(back, onImported = finishSetup, onQrImport = setupActions.scan) }
        composable("setup_scan") { AddAccountScreen(finishSetup, back, onImported = finishSetup) }
        composable("setup_manual") { AddAccountScreen(finishSetup, back, manual = true) }
        composable(Screen.Appearance.route) {
            SettingsScreen(currentSettings.value, back, { nav.navigate(Screen.About.route) }, backupTarget, reorder, SettingsPage.APPEARANCE)
        }
        composable(Screen.Security.route) {
            SettingsScreen(currentSettings.value, back, { nav.navigate(Screen.About.route) }, backupTarget, reorder, SettingsPage.SECURITY)
        }
        composable(Screen.Settings.route,
            enterTransition = { slideInHorizontally(tween(320)) { -it } },
            popExitTransition = { slideOutHorizontally(tween(260)) { -it } },
            popEnterTransition = { fadeIn(tween(180)) }) {
            SettingsScreen(currentSettings.value, back, { nav.navigate(Screen.About.route) }, backupTarget, reorder)
        }
        composable("reorder") { ReorderScreen(back, currentSettings.value) }
        composable(Screen.About.route) { AboutScreen(back) }
        composable(Screen.Support.route) {
            SettingsScreen(currentSettings.value, back, { nav.navigate(Screen.About.route) }, backupTarget, reorder, SettingsPage.HELP)
        }
        composable(Screen.Backup.route) { BackupScreen(back, lastBackup = currentSettings.value.lastBackup,
            onDuplicates = { nav.navigate("duplicates") }, onTrash = { nav.navigate("trash") }, onQrImport = scan) }
        composable("backup/{target}") { entry -> BackupScreen(back, lastBackup = currentSettings.value.lastBackup,
            onDuplicates = { nav.navigate("duplicates") }, onTrash = { nav.navigate("trash") }, onQrImport = scan,
            target = entry.arguments?.getString("target")) }
        composable("duplicates") { AccountManagementScreen(false, back, { nav.navigate("account/$it") }) }
        composable("trash") { AccountManagementScreen(true, back, {}) }
        composable(Screen.AddAccount.route) { AddAccountScreen(back, back) }
        composable("add_gallery") { AddAccountScreen(back, back, openGallery = true) }
        composable(Screen.Manual.route) { AddAccountScreen(back, back, manual = true) }
        composable(Screen.Detail.route) { entry ->
            EditAccountScreen(entry.arguments?.getString("id").orEmpty(), back, currentSettings.value.accountAppearance,
                copyHaptics = currentSettings.value.copyHaptics)
        }
        composable("account/{id}/{action}") { entry ->
            val action = AccountAction.entries.firstOrNull { it.name == entry.arguments?.getString("action") } ?: AccountAction.EDIT
            EditAccountScreen(entry.arguments?.getString("id").orEmpty(), back, currentSettings.value.accountAppearance, action,
                copyHaptics = currentSettings.value.copyHaptics)
        }
        composable(Screen.OtpList.route) {
            com.auth.thekami.updates.UpdatePromptTarget(checkOnResume = true)
            val config = currentSettings.value
            val shouldRemind = config.lastBackup == 0L || System.currentTimeMillis() - config.lastBackup > 30L * 86_400_000L
            OtpListScreen(config, openSettings, manual, scan,
                { nav.navigate("add_gallery") { launchSingleTop = true } },
                { id, action ->
                    val route = if (action == AccountAction.EDIT) "account/$id" else "account/$id/${action.name}"
                    nav.navigate(route) { launchSingleTop = true }
                }, backup, shouldRemind, reorder)
        }
    }
    LaunchedEffect(settings.onboardingDone) {
        if (settings.onboardingDone && nav.currentDestination?.route in setOf(Screen.Welcome.route, "setup_file", "setup_scan", "setup_manual")) {
            nav.navigate(Screen.OtpList.route) { popUpTo(Screen.Welcome.route) { inclusive = true } }
        }
    }
    LaunchedEffect(shortcut) {
        when (shortcut) {
            MainActivity.ACTION_ADD -> {
                if (settings.onboardingDone) manual() else setupActions.manual()
                consumeShortcut()
            }
            MainActivity.ACTION_SCAN -> {
                if (settings.onboardingDone) scan() else setupActions.scan()
                consumeShortcut()
            }
        }
    }
}
