package com.auth.thekami.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.auth.thekami.ui.addaccount.AddAccountScreen
import com.auth.thekami.ui.about.AboutScreen
import com.auth.thekami.ui.login.LoginScreen
import com.auth.thekami.ui.otplist.OtpListScreen
import com.auth.thekami.ui.settings.SettingsScreen
import com.auth.thekami.ui.signup.SignUpScreen
import com.auth.thekami.ui.splash.AuthStartState
import com.auth.thekami.ui.splash.AuthStateViewModel

@Composable
fun KamiAuthNavGraph(
    navController: NavHostController = rememberNavController(),
    authStateViewModel: AuthStateViewModel = hiltViewModel()
) {
    val startState by authStateViewModel.startState.collectAsState()

    when (startState) {
        AuthStartState.Loading -> {
            Box(modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        }

        AuthStartState.SignedIn, AuthStartState.SignedOut -> {
            val startDestination = if (startState == AuthStartState.SignedIn) {
                Screen.OtpList.route
            } else {
                Screen.Login.route
            }

            NavHost(
                navController = navController,
                startDestination = startDestination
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
                        onNavigateUp = { navController.popBackStack() },
                        onSignedOut = {
                            navController.navigate(Screen.Login.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onNavigateToAbout = { navController.navigate(Screen.About.route) },
                        onNavigateToImport = { navController.navigate(Screen.AddAccount.route) }
                    )
                }

                composable(Screen.About.route) {
                    AboutScreen(
                        onNavigateUp = { navController.popBackStack() }
                    )
                }

                composable(Screen.AddAccount.route) {
                    AddAccountScreen(
                        onAccountAdded = { navController.popBackStack() },
                        onNavigateUp = { navController.popBackStack() }
                    )
                }

                composable(Screen.OtpList.route) {
                    OtpListScreen(
                        onNavigateToSettings = {
                            navController.navigate(Screen.Settings.route)
                        },
                        onNavigateToAddAccount = {
                            navController.navigate(Screen.AddAccount.route)
                        }
                    )
                }
            }
        }
    }
}
