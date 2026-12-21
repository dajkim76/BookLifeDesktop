package com.mdiwebma.booklife.update

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopUpdateCheckerTest {
    @Test
    fun comparesSemanticVersionsCorrectly() {
        assertTrue(DesktopUpdateChecker.isNewerVersion("1.0.3", "1.0.2"))
        assertTrue(DesktopUpdateChecker.isNewerVersion("v1.1.0", "1.0.9"))
        assertTrue(DesktopUpdateChecker.isNewerVersion("1.10.0", "1.2.9"))
        assertTrue(DesktopUpdateChecker.isNewerVersion("1.0.2.1", "1.0.2"))
        assertFalse(DesktopUpdateChecker.isNewerVersion("1.0.2", "1.0.2"))
        assertFalse(DesktopUpdateChecker.isNewerVersion("1.0.1", "1.0.2"))
        assertFalse(DesktopUpdateChecker.isNewerVersion("v1.0.2-beta", "1.0.2"))
    }
}
