package com.auth.thekami.navigation

sealed class Screen(val route: String) {
    data object Login : Screen("login")
    data object SignUp : Screen("sign_up")
    data object OtpList : Screen("otp_list")
    data object AddAccount : Screen("add_account")
    data object Settings : Screen("settings")
}
