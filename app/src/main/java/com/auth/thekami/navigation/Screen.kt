package com.auth.thekami.navigation

sealed class Screen(val route: String) {
    data object Welcome : Screen("welcome")
    data object About : Screen("about")
    data object Credits : Screen("credits")
    data object OtpList : Screen("otp_list")
    data object AddAccount : Screen("add_account")
    data object Manual : Screen("manual")
    data object Backup : Screen("backup")
    data object HomeRecovery : Screen("recovery")
    data object MenuRecovery : Screen("menu_recovery")
    data object Detail : Screen("account/{id}")
}
