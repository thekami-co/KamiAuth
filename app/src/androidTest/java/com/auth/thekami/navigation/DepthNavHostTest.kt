package com.auth.thekami.navigation

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.swipeRight
import androidx.test.espresso.action.ViewActions.swipeDown
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.auth.thekami.ui.components.TouchHost
import com.auth.thekami.ui.components.VaultPage
import com.auth.thekami.settings.AppSettings
import com.auth.thekami.ui.settings.SettingsSearch
import com.auth.thekami.ui.settings.SettingsMenu
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Exercise the real shared scaffold without opening the vault or onboarding. */
@RunWith(AndroidJUnit4::class)
class DepthNavHostTest {
    @Test fun swipeAndSystemBackReturnOneLevelAtATime() {
        val resumed = LinkedBlockingQueue<String>()
        lateinit var nav: NavHostController
        lateinit var exit: () -> Unit
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    nav = rememberNavController()
                    val menu = rememberSaveable { mutableStateOf(true) }
                    MaterialTheme {
                        TouchHost(false) {
                            DepthNavHost(nav, "home") {
                                page("home") { home, _ ->
                                    SwipeSettingsHost(menu.value, onSettled = {
                                        if (nav.currentBackStackEntry === home) menu.value = it
                                    }, home = { _, _, active ->
                                        if (active) LifecycleResumeEffect(Unit) {
                                            resumed.offer("home")
                                            onPauseOrDispose { }
                                        }
                                    }, settings = { swipe, _ ->
                                        SettingsMenu(swipe, { nav.navigate(SearchRoute) }) {
                                            LifecycleResumeEffect(Unit) {
                                                resumed.offer("menu")
                                                onPauseOrDispose { }
                                            }
                                        }
                                    })
                                }
                                page(SearchRoute) { _, back ->
                                    LifecycleResumeEffect(Unit) {
                                        resumed.offer("search")
                                        onPauseOrDispose { }
                                    }
                                    SettingsSearch(AppSettings(), back, { _, _ -> }, {}, {})
                                }
                                for (route in listOf("settings/{page}/{focus}", Screen.Backup.route,
                                    Screen.About.route, Screen.Credits.route, Screen.MenuRecovery.route,
                                    Screen.HomeRecovery.route, "trash", "duplicates")) {
                                    page(route) { entry, back ->
                                        val title = entry.arguments?.getString("page") ?: route
                                        LifecycleResumeEffect(Unit) {
                                            exit = back
                                            resumed.offer(title)
                                            onPauseOrDispose { }
                                        }
                                        VaultPage(title, back) { }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            fun expect(title: String) = assertEquals(title, resumed.poll(10, TimeUnit.SECONDS))
            fun visit(name: String) {
                val route = if (name.first().isUpperCase()) "settings/$name/none" else name
                scenario.onActivity { nav.navigate(route) }
                expect(name)
            }
            fun systemBack(target: String) {
                scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                expect(target)
            }
            expect("menu")
            visit("HELP")
            visit("FAQ")
            // A second callback from FAQ must not pop Support as well.
            scenario.onActivity { val back = exit; back(); back() }
            expect("HELP")
            onView(isRoot()).perform(swipeRight())
            expect("menu")
            for (name in listOf("SECURITY", "APPEARANCE", "UPDATES", "HELP")) {
                visit(name)
                systemBack("menu")
            }
            visit("GENERAL")
            visit("SHORTCUTS")
            onView(isRoot()).perform(swipeRight())
            expect("GENERAL")
            systemBack("menu")
            visit(Screen.MenuRecovery.route)
            systemBack("menu")
            visit(Screen.Backup.route)
            for (name in listOf("trash", "duplicates")) {
                visit(name)
                systemBack(Screen.Backup.route)
            }
            systemBack("menu")
            visit(Screen.About.route)
            visit(Screen.Credits.route)
            systemBack(Screen.About.route)
            systemBack("menu")
            scenario.onActivity { nav.navigate(SearchRoute) }
            expect("search")
            visit("APPEARANCE")
            systemBack("search")
            systemBack("menu")
            scenario.onActivity { nav.navigate(SearchRoute) }
            expect("search")
            closeSoftKeyboard()
            onView(isRoot()).perform(swipeDown())
            expect("menu")
            systemBack("home")
            visit(Screen.HomeRecovery.route)
            onView(isRoot()).perform(swipeRight())
            expect("home")
            visit(Screen.HomeRecovery.route)
            systemBack("home")
        }
    }
}
