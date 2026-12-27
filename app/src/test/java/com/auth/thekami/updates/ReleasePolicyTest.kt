package com.auth.thekami.updates

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleasePolicyTest {
    @Test fun comparesStableTagsNumericallyAndRejectsPreviewOrMalformedTags() {
        assertTrue(newerRelease("1.0.9", "v2.0.0"))
        assertTrue(newerRelease("2.0.2", "v10.0.0"))
        for (tag in listOf("v2.0.2", "v1.9.9", "v2.0.3-rc1", "latest", "v999999999999.0.0", "v3.0.0/path")) {
            assertFalse(newerRelease("2.0.2", tag))
        }
    }

    @Test fun throttlesSuccessfulAndOfflineChecksAndRecoversFromClockRollback() {
        val now = 1_800_000_000_000L
        assertTrue(shouldCheck(now, 0, 0))
        assertFalse(shouldCheck(now, now - 3600000, now - 3600000))
        assertFalse(shouldCheck(now, 0, now - 899999))
        assertTrue(shouldCheck(now, 0, now - 900000))
        assertTrue(shouldCheck(now, now - 21600000, now - 21600000))
        assertTrue(shouldCheck(now, now + 1000, now + 1000))
    }
}
