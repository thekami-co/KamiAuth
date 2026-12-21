package com.auth.thekami.navigation

sealed class Screen(val route: String) {
    data object Welcome : Screen("welcome")
    data object Settings : Screen("settings")
    data object About : Screen("about")
    data object OtpList : Screen("otp_list")
    data object AddAccount : Screen("add_account")
    data object Manual : Screen("manual")
    data object Backup : Screen("backup")
    data object Security : Screen("security")
    data object Appearance : Screen("appearance")
    data object Support : Screen("support")
    data object Detail : Screen("account/{id}")
}
