package com.auth.thekami.fileio

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransferDraftTest {
    @Test fun recreatedSelectionDoesNotAddNewOrIncompatibleAccounts() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val handle = SavedStateHandle()
            val draft = TransferDraft(handle)
            draft.choose(TransferTarget.AEGIS)
            draft.save(setOf("first", "deleted"))
            val restored = TransferDraft(SavedStateHandle(handle.keys().associateWith { handle.get<Any>(it) }))
            assertEquals(TransferTarget.AEGIS, restored.target)
            assertEquals(setOf("first"), restored.selected(setOf("first", "new")))
            restored.save(emptySet())
            assertTrue(restored.selected(setOf("new")).isEmpty())
            restored.clear()
            assertNull(restored.target)
            assertEquals(setOf("new"), restored.selected(setOf("new")))
        }
    }
}
