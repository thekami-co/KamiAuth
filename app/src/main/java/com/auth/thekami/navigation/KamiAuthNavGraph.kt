package com.auth.thekami.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.auth.thekami.MainActivity
import com.auth.thekami.fileio.BackupScreen
import com.auth.thekami.settings.AppSettings
import com.auth.thekami.ui.about.AboutScreen
import com.auth.thekami.ui.about.CreditsScreen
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
    val back: () -> Unit = { if (nav.previousBackStackEntry != null) nav.popBackStack() }
    val manual: () -> Unit = { nav.navigate(Screen.Manual.route) { launchSingleTop = true } }
    val scan: () -> Unit = { nav.navigate(Screen.AddAccount.route) { launchSingleTop = true } }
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
    val openPage: (SettingsPage, String?) -> Unit = { page, focus ->
        // Each settings page needs its own entry even though the route pattern is shared.
        if (page == SettingsPage.SEARCH) nav.navigate(SearchRoute)
        else nav.navigate("settings/${page.name}/${focus ?: "none"}")
    }
    DepthNavHost(nav, start) {
        page(Screen.Welcome.route) {
            val busy by setup.busy.collectAsStateWithLifecycle()
            val error by setup.error.collectAsStateWithLifecycle()
            OnboardingScreen(finishSetup, setupActions, busy, error)
        }
        page("setup_file") { BackupScreen(back, onImported = finishSetup, onQrImport = setupActions.scan) }
        page("setup_scan") { AddAccountScreen(finishSetup, back, onImported = finishSetup) }
        page("setup_manual") { AddAccountScreen(finishSetup, back, manual = true) }
        page(SearchRoute) { com.auth.thekami.ui.settings.SettingsSearch(currentSettings.value, back, openPage,
            backupTarget, { nav.navigate(Screen.About.route) }) }
        page("settings/{page}/{focus}") { entry ->
            val destination = SettingsPage.valueOf(checkNotNull(entry.arguments?.getString("page")))
            val focus = entry.arguments?.getString("focus")?.takeUnless { it == "none" }
            SettingsScreen(currentSettings.value, back, { nav.navigate(Screen.About.route) }, backupTarget,
                reorder, openPage, page = destination, selected = focus)
        }
        page("reorder") { ReorderScreen(back, currentSettings.value) }
        page(Screen.About.route) {
            AboutScreen(back) { nav.navigate(Screen.Credits.route) { launchSingleTop = true } }
        }
        page(Screen.Credits.route) {
            CreditsScreen(back, open = { nav.navigate("credits/$it") { launchSingleTop = true } })
        }
        page("credits/{index}") { entry ->
            CreditsScreen(back, index = entry.arguments?.getString("index")?.toIntOrNull())
        }
        page("recovery") {
            BackupScreen(back, lastBackup = currentSettings.value.lastBackup, onQrImport = scan, recovery = true)
        }
        page(Screen.Backup.route) { BackupScreen(back, lastBackup = currentSettings.value.lastBackup,
            onDuplicates = { nav.navigate("duplicates") }, onTrash = { nav.navigate("trash") }, onQrImport = scan) }
        page("backup/{target}") { entry -> BackupScreen(back, lastBackup = currentSettings.value.lastBackup,
            onDuplicates = { nav.navigate("duplicates") }, onTrash = { nav.navigate("trash") }, onQrImport = scan,
            target = entry.arguments?.getString("target")) }
        page("duplicates") { AccountManagementScreen(false, back, { nav.navigate("account/$it") }) }
        page("trash") { AccountManagementScreen(true, back, {}) }
        page(Screen.AddAccount.route) { AddAccountScreen(back, back) }
        page("add_gallery") { AddAccountScreen(back, back, openGallery = true) }
        page(Screen.Manual.route) { AddAccountScreen(back, back, manual = true) }
        page(Screen.Detail.route) { entry ->
            EditAccountScreen(entry.arguments?.getString("id").orEmpty(), back, currentSettings.value.accountAppearance,
                copyHaptics = currentSettings.value.copyHaptics)
        }
        page("account/{id}/{action}") { entry ->
            val action = AccountAction.entries.firstOrNull { it.name == entry.arguments?.getString("action") } ?: AccountAction.EDIT
            EditAccountScreen(entry.arguments?.getString("id").orEmpty(), back, currentSettings.value.accountAppearance, action,
                copyHaptics = currentSettings.value.copyHaptics)
        }
        page(Screen.OtpList.route) {
            val config = currentSettings.value
            SwipeSettingsHost(home = { swipe, open ->
                OtpListScreen(config, open, manual, scan,
                    { nav.navigate("add_gallery") { launchSingleTop = true } },
                    { id, action ->
                        val route = if (action == AccountAction.EDIT) "account/$id" else "account/$id/${action.name}"
                        nav.navigate(route) { launchSingleTop = true }
                    }, backup, { nav.navigate("trash") { launchSingleTop = true } },
                    { nav.navigate("recovery") { launchSingleTop = true } }, reorder, swipe)
            }, settings = { swipe, close ->
                SettingsScreen(config, close, { nav.navigate(Screen.About.route) }, backupTarget, reorder, openPage, menuSwipe = swipe)
            })
        }
    }
    LaunchedEffect(settings.onboardingDone) {
        if (settings.onboardingDone && nav.currentDestination?.route in setOf(Screen.Welcome.route, "setup_file", "setup_scan", "setup_manual")) {
            nav.navigate(Screen.OtpList.route) { popUpTo(Screen.Welcome.route) { inclusive = true } }
        }
    }
    LaunchedEffect(shortcut) {
        if (shortcut == MainActivity.ACTION_ADD) {
            if (settings.onboardingDone) scan() else setupActions.scan()
            consumeShortcut()
        }
    }
}
