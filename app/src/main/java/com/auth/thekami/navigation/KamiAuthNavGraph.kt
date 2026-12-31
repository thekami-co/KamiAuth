package com.auth.thekami.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.auth.thekami.updates.UpdatePromptTarget

@Composable
fun KamiAuthNavGraph(settings: AppSettings, shortcut: String?, consumeShortcut: () -> Unit) {
    val nav = rememberNavController()
    // The menu is part of Home, not a separate destination. Keep its return state
    // alive even when Home is disposed underneath a search or a nested result.
    val menuOpen = rememberSaveable { mutableStateOf(false) }
    val currentSettings = rememberUpdatedState(settings)
    val start = remember { if (settings.onboardingDone) Screen.OtpList.route else Screen.Welcome.route }
    val manual: () -> Unit = { nav.navigate(Screen.Manual.route) { launchSingleTop = true } }
    val scan: () -> Unit = { nav.navigate(Screen.AddAccount.route) { launchSingleTop = true } }
    val reorder: () -> Unit = { nav.navigate("reorder") { launchSingleTop = true } }
    val backup: () -> Unit = { nav.navigate(Screen.Backup.route) { launchSingleTop = true } }
    val backupTarget: (String?) -> Unit = { target ->
        when (target) {
            null -> backup()
            "recovery" -> nav.navigate(Screen.MenuRecovery.route)
            "trash", "duplicates" -> nav.navigate(target)
            else -> nav.navigate("backup/$target")
        }
    }
    val setup: SettingsViewModel = hiltViewModel()
    var finishing by rememberSaveable { mutableStateOf(false) }
    val finishSetup: () -> Unit = { finishing = true; setup.finishOnboarding("") }
    if (finishing && !settings.onboardingDone) {
        val setupError by setup.error.collectAsStateWithLifecycle()
        val saving by setup.busy.collectAsStateWithLifecycle()
        if (setupError != null && !saving) androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            text = { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(com.auth.thekami.R.string.setup_retry_hint)) },
            confirmButton = { androidx.compose.material3.TextButton(finishSetup) {
                androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(com.auth.thekami.R.string.try_again_action))
            } })
    }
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
        page(Screen.Welcome.route) { _, _ ->
            val busy by setup.busy.collectAsStateWithLifecycle()
            val error by setup.error.collectAsStateWithLifecycle()
            OnboardingScreen(finishSetup, setupActions, busy, error, setup::acknowledgeLogos)
        }
        page("setup_file") { _, back -> BackupScreen(back, onImported = finishSetup, onQrImport = setupActions.scan) }
        page("setup_scan") { _, back -> AddAccountScreen(finishSetup, back, onImported = finishSetup) }
        page("setup_manual") { _, back -> AddAccountScreen(finishSetup, back, manual = true) }
        page(SearchRoute) { _, back ->
            com.auth.thekami.ui.settings.SettingsSearch(currentSettings.value, back, openPage,
                backupTarget, { nav.navigate(Screen.About.route) })
        }
        page("settings/{page}/{focus}") { entry, back ->
            val destination = SettingsPage.valueOf(checkNotNull(entry.arguments?.getString("page")))
            val focus = entry.arguments?.getString("focus")?.takeUnless { it == "none" }
            SettingsScreen(currentSettings.value, back, { nav.navigate(Screen.About.route) }, backupTarget,
                reorder, openPage, page = destination, selected = focus)
        }
        page("reorder") { _, back -> ReorderScreen(back, currentSettings.value) }
        page(Screen.About.route) { _, back ->
            AboutScreen(back) { nav.navigate(Screen.Credits.route) { launchSingleTop = true } }
        }
        page(Screen.Credits.route) { _, back ->
            CreditsScreen(back, open = { nav.navigate("credits/$it") { launchSingleTop = true } })
        }
        page("credits/{index}") { entry, back ->
            CreditsScreen(back, index = entry.arguments?.getString("index")?.toIntOrNull())
        }
        page(Screen.MenuRecovery.route) { _, back ->
            BackupScreen(back, lastBackup = currentSettings.value.lastBackup, onQrImport = scan, recovery = true)
        }
        page("import_file") { _, back -> BackupScreen(back, openImmediately = true, lastBackup = currentSettings.value.lastBackup,
            onDuplicates = { nav.navigate("duplicates") }, onTrash = { nav.navigate("trash") }, onQrImport = scan) }
        page(Screen.Backup.route) { _, back -> BackupScreen(back, lastBackup = currentSettings.value.lastBackup,
            onDuplicates = { nav.navigate("duplicates") }, onTrash = { nav.navigate("trash") }, onQrImport = scan) }
        page("backup/{target}") { entry, back -> BackupScreen(back, lastBackup = currentSettings.value.lastBackup,
            onDuplicates = { nav.navigate("duplicates") }, onTrash = { nav.navigate("trash") }, onQrImport = scan,
            target = entry.arguments?.getString("target")) }
        page("duplicates") { _, back -> AccountManagementScreen(false, back, { nav.navigate("account/$it") }, currentSettings.value.showUsername) }
        page("trash") { _, back -> AccountManagementScreen(true, back, {}, currentSettings.value.showUsername) }
        page(Screen.AddAccount.route) { _, back -> AddAccountScreen(back, back) }
        page("add_gallery") { _, back -> AddAccountScreen(back, back, openGallery = true) }
        page(Screen.Manual.route) { _, back -> AddAccountScreen(back, back, manual = true) }
        page(Screen.Detail.route) { entry, back ->
            EditAccountScreen(entry.arguments?.getString("id").orEmpty(), back, currentSettings.value.accountAppearance,
                copyHaptics = currentSettings.value.copyHaptics)
        }
        page("account/{id}/{action}") { entry, back ->
            val action = AccountAction.entries.firstOrNull { it.name == entry.arguments?.getString("action") } ?: AccountAction.EDIT
            EditAccountScreen(entry.arguments?.getString("id").orEmpty(), back, currentSettings.value.accountAppearance, action,
                copyHaptics = currentSettings.value.copyHaptics)
        }
        page(Screen.OtpList.route) { home, _ ->
            val config = currentSettings.value
            // A row can be tapped before the opening spring settles. Pin the return
            // destination now; ignore late drag events from the outgoing Home layer.
            fun leaveHome(returnToMenu: Boolean, action: () -> Unit) {
                if (nav.currentBackStackEntry !== home) return
                menuOpen.value = returnToMenu
                action()
            }
            fun fromMenu(action: () -> Unit) = leaveHome(true, action)
            fun fromHome(action: () -> Unit) = leaveHome(false, action)
            SwipeSettingsHost(menuOpen.value, onSettled = { open ->
                if (nav.currentBackStackEntry === home) menuOpen.value = open
            }, home = { swipe, open, active ->
                if (active) UpdatePromptTarget(checkOnResume = true)
                OtpListScreen(config, open, { fromHome(manual) }, { fromHome(scan) },
                    { fromHome { nav.navigate("add_gallery") } },
                    { id, action ->
                        val route = if (action == AccountAction.EDIT) "account/$id" else "account/$id/${action.name}"
                        fromHome { nav.navigate(route) }
                    }, { fromHome { nav.navigate("import_file") { launchSingleTop = true } } }, { fromHome { nav.navigate("trash") } },
                    { fromHome(reorder) }, swipe)
            }, settings = { swipe, close ->
                SettingsScreen(config, close,
                    onAbout = { fromMenu { nav.navigate(Screen.About.route) } },
                    onBackup = { target -> fromMenu { backupTarget(target) } },
                    onReorder = { fromMenu(reorder) },
                    open = { page, focus -> fromMenu { openPage(page, focus) } },
                    menuSwipe = swipe)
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
