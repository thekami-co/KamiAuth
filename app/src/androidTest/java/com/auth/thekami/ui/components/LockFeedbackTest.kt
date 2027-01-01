package com.auth.thekami.ui.components

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LockFeedbackTest {
    @Test fun rapidKeyPressesAreIndependentOfScrollTicksAndRespectPreferences() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val events = mutableListOf<Int>()
        instrumentation.runOnMainSync {
            val recorder = object : View(instrumentation.targetContext) {
                override fun performHapticFeedback(feedbackConstant: Int): Boolean {
                    events.add(feedbackConstant)
                    return true
                }
            }
            with(TouchFeedback(recorder, false)) { locked(); keyPress(); rejected(); success() }
            assertTrue(events.isEmpty())
            with(TouchFeedback(recorder, true)) {
                tick()
                events.clear()
                repeat(6) { keyPress() }
                assertEquals(List(6) { HapticFeedbackConstants.KEYBOARD_TAP }, events)
                events.clear()
                locked(); rejected(); success()
                assertEquals(3, events.size)
            }
        }
    }
}
