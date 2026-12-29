package com.auth.thekami.navigation

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.swipeRight
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.auth.thekami.ui.components.TouchHost
import com.auth.thekami.ui.components.VaultPage
import com.auth.thekami.settings.AppSettings
import com.auth.thekami.ui.settings.SettingsSearch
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
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    nav = rememberNavController()
                    MaterialTheme {
                        TouchHost(false) {
                            DepthNavHost(nav, "home") {
                                page("home") {
                                    LifecycleResumeEffect(Unit) {
                                        resumed.offer("home")
                                        onPauseOrDispose { }
                                    }
                                }
                                page(SearchRoute) {
                                    LifecycleResumeEffect(Unit) {
                                        resumed.offer("search")
                                        onPauseOrDispose { }
                                    }
                                    SettingsSearch(AppSettings(), { nav.popBackStack() }, { _, _ -> }, {}, {})
                                }
                                page("settings/{page}") { entry ->
                                    val title = checkNotNull(entry.arguments?.getString("page"))
                                    LifecycleResumeEffect(Unit) {
                                        resumed.offer(title)
                                        onPauseOrDispose { }
                                    }
                                    VaultPage(title, { nav.popBackStack() }) { }
                                }
                            }
                        }
                    }
                }
            }
            fun expect(title: String) = assertEquals(title, resumed.poll(10, TimeUnit.SECONDS))
            expect("home")
            scenario.onActivity { nav.navigate("settings/general") }
            expect("general")
            scenario.onActivity { nav.navigate("settings/shortcuts") }
            expect("shortcuts")
            onView(isRoot()).perform(swipeRight())
            expect("general")
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            expect("home")
            scenario.onActivity { nav.navigate(SearchRoute) }
            expect("search")
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            expect("home")
        }
    }
}
