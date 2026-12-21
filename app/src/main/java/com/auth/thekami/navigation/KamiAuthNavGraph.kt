package com.auth.thekami.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.auth.thekami.MainActivity
import com.auth.thekami.fileio.BackupScreen
import com.auth.thekami.settings.AppSettings
import com.auth.thekami.ui.about.AboutScreen
import com.auth.thekami.ui.addaccount.AddAccountScreen
import com.auth.thekami.ui.onboarding.OnboardingScreen
import com.auth.thekami.ui.otplist.AccountDetailScreen
import com.auth.thekami.ui.otplist.OtpListScreen
import com.auth.thekami.ui.settings.SettingsScreen

@Composable
fun KamiAuthNavGraph(settings: AppSettings, shortcut: String?, consumeShortcut: () -> Unit) {
    val nav = rememberNavController()
    val currentSettings = rememberUpdatedState(settings)
    val start = remember { if (settings.onboardingDone) Screen.OtpList.route else Screen.Welcome.route }
    val back: () -> Unit = { nav.popBackStack() }
    val manual: () -> Unit = { nav.navigate(Screen.Manual.route) { launchSingleTop = true } }
    val scan: () -> Unit = { nav.navigate(Screen.AddAccount.route) { launchSingleTop = true } }
    val openSettings: () -> Unit = { nav.navigate(Screen.Settings.route) }
    val backup: () -> Unit = { nav.navigate(Screen.Backup.route) }
    NavHost(nav, startDestination = start) {
        composable(Screen.Welcome.route) { OnboardingScreen(manual, scan, backup, { nav.navigate("security") }) }
        composable("security") { SettingsScreen(currentSettings.value, back, { nav.navigate(Screen.About.route) }, backup, securityOnly = true) }
        composable(Screen.Settings.route) {
            SettingsScreen(currentSettings.value, back, { nav.navigate(Screen.About.route) }, backup)
        }
        composable(Screen.About.route) { AboutScreen(back) }
        composable(Screen.Backup.route) { BackupScreen(back) }
        composable(Screen.AddAccount.route) { AddAccountScreen(back, back) }
        composable(Screen.Manual.route) { AddAccountScreen(back, back, manual = true) }
        composable(Screen.Detail.route) { entry ->
            AccountDetailScreen(entry.arguments?.getString("id").orEmpty(), back)
        }
        composable(Screen.OtpList.route) {
            val config = currentSettings.value
            val shouldRemind = config.lastBackup == 0L || System.currentTimeMillis() - config.lastBackup > 30L * 86_400_000L
            OtpListScreen(openSettings, manual, scan, { nav.navigate("account/$it") }, backup, shouldRemind, config.preferredName, config.showUsername)
        }
    }
    LaunchedEffect(settings.onboardingDone) {
        if (settings.onboardingDone && nav.currentDestination?.route == Screen.Welcome.route) {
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
