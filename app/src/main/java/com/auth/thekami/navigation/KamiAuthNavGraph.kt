package com.auth.thekami.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.ui.settings.SettingsViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.auth.thekami.MainActivity
import com.auth.thekami.fileio.BackupScreen
import com.auth.thekami.settings.AppSettings
import com.auth.thekami.ui.about.AboutScreen
import com.auth.thekami.ui.about.SupportScreen
import com.auth.thekami.ui.addaccount.AddAccountScreen
import com.auth.thekami.ui.onboarding.OnboardingScreen
import com.auth.thekami.ui.otplist.AccountDetailScreen
import com.auth.thekami.ui.otplist.AccountAction
import com.auth.thekami.ui.otplist.AccountManagementScreen
import com.auth.thekami.ui.otplist.OtpListScreen
import com.auth.thekami.ui.settings.SettingsScreen
import com.auth.thekami.ui.settings.SettingsPage

@Composable
fun KamiAuthNavGraph(settings: AppSettings, shortcut: String?, consumeShortcut: () -> Unit) {
    val nav = rememberNavController()
    val currentSettings = rememberUpdatedState(settings)
    val start = remember { if (settings.onboardingDone) Screen.OtpList.route else Screen.Welcome.route }
    val back: () -> Unit = { nav.popBackStack() }
    val manual: () -> Unit = { nav.navigate(Screen.Manual.route) { launchSingleTop = true } }
    val scan: () -> Unit = { nav.navigate(Screen.AddAccount.route) { launchSingleTop = true } }
    val openSettings: () -> Unit = { nav.navigate(Screen.Settings.route) { launchSingleTop = true } }
    val backup: () -> Unit = { nav.navigate(Screen.Backup.route) { launchSingleTop = true } }
    val support: () -> Unit = { nav.navigate(Screen.Support.route) { launchSingleTop = true } }
    val backupTarget: (String?) -> Unit = { target ->
        when (target) {
            null -> backup()
            "trash", "duplicates" -> nav.navigate(target)
            else -> nav.navigate("backup/$target")
        }
    }
    val setup: SettingsViewModel = hiltViewModel()
    var setupName by rememberSaveable { mutableStateOf("") }
    val finishSetup: () -> Unit = { setup.finishOnboarding(setupName) }
    NavHost(nav, startDestination = start) {
        composable(Screen.Welcome.route) {
            val busy by setup.busy.collectAsStateWithLifecycle()
            val error by setup.error.collectAsStateWithLifecycle()
            OnboardingScreen(setupName, { setupName = it }, { nav.navigate("setup_file") }, { nav.navigate("setup_scan") }, finishSetup, busy, error)
        }
        composable("setup_file") { BackupScreen(back, onImported = finishSetup) }
        composable("setup_scan") { AddAccountScreen(finishSetup, back, onImported = finishSetup) }
        composable(Screen.Appearance.route) {
            SettingsScreen(currentSettings.value, back, { nav.navigate(Screen.About.route) }, backupTarget, support, SettingsPage.APPEARANCE)
        }
        composable(Screen.Security.route) {
            SettingsScreen(currentSettings.value, back, { nav.navigate(Screen.About.route) }, backupTarget, support, SettingsPage.SECURITY)
        }
        composable(Screen.Settings.route) {
            SettingsScreen(currentSettings.value, back, { nav.navigate(Screen.About.route) }, backupTarget, support)
        }
        composable(Screen.About.route) { AboutScreen(back) }
        composable(Screen.Support.route) { SupportScreen(back) }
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
            AccountDetailScreen(entry.arguments?.getString("id").orEmpty(), back, currentSettings.value.accountAppearance,
                copyHaptics = currentSettings.value.copyHaptics)
        }
        composable("account/{id}/{action}") { entry ->
            val action = AccountAction.entries.firstOrNull { it.name == entry.arguments?.getString("action") } ?: AccountAction.DETAILS
            AccountDetailScreen(entry.arguments?.getString("id").orEmpty(), back, currentSettings.value.accountAppearance, action,
                copyHaptics = currentSettings.value.copyHaptics)
        }
        composable(Screen.OtpList.route) {
            val config = currentSettings.value
            val shouldRemind = config.lastBackup == 0L || System.currentTimeMillis() - config.lastBackup > 30L * 86_400_000L
            OtpListScreen(config, openSettings, { nav.navigate(Screen.Appearance.route) }, manual, scan,
                { nav.navigate("add_gallery") { launchSingleTop = true } },
                { id, action -> nav.navigate("account/$id/${action.name}") { launchSingleTop = true } }, backup, shouldRemind,
                onSecurity = { nav.navigate(Screen.Security.route) { launchSingleTop = true } },
                onSupport = { nav.navigate(Screen.Support.route) { launchSingleTop = true } },
                onAbout = { nav.navigate(Screen.About.route) { launchSingleTop = true } })
        }
    }
    LaunchedEffect(settings.onboardingDone) {
        if (settings.onboardingDone && nav.currentDestination?.route in setOf(Screen.Welcome.route, "setup_file", "setup_scan")) {
            nav.navigate(Screen.OtpList.route) { popUpTo(Screen.Welcome.route) { inclusive = true } }
        }
    }
    LaunchedEffect(shortcut) {
        when (shortcut) {
            MainActivity.ACTION_ADD -> { manual(); consumeShortcut() }
            MainActivity.ACTION_SCAN -> { scan(); consumeShortcut() }
        }
    }
}
