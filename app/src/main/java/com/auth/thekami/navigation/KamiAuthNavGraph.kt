package com.auth.thekami.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.auth.thekami.ui.addaccount.AddAccountScreen
import com.auth.thekami.ui.login.LoginScreen
import com.auth.thekami.ui.otplist.OtpListScreen
import com.auth.thekami.ui.settings.SettingsScreen
import com.auth.thekami.ui.signup.SignUpScreen

@Composable
fun KamiAuthNavGraph(
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Login.route
    ) {
        composable(Screen.Login.route) {
            LoginScreen(
                onSignInSuccess = {
                    navController.navigate(Screen.OtpList.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                },
                onNavigateToSignUp = {
                    navController.navigate(Screen.SignUp.route)
                }
            )
        }

        composable(Screen.SignUp.route) {
            SignUpScreen(
                onSignUpSuccess = {
                    navController.navigate(Screen.OtpList.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                },
                onNavigateToLogin = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                onSignedOut = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.OtpList.route) {
            OtpListScreen(
                onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                onNavigateToAddAccount = { navController.navigate(Screen.AddAccount.route) }
            )
        }

        composable(Screen.AddAccount.route) {
            AddAccountScreen(
                onAccountAdded = { navController.popBackStack() },
                onNavigateUp = { navController.popBackStack() }
            )
        }
    }
}
