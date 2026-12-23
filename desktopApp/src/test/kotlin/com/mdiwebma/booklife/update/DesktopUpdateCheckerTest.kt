package com.mdiwebma.booklife.update

import kotlin.test.Test
import kotlin.test.assertEquals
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

    @Test
    fun selectsPlatformSpecificAppcastAndDownloadUrl() {
        assertEquals("https://github.com/dajkim76/BookLifeDesktop/releases", UPDATE_RELEASES_URL)
        assertEquals(UPDATE_APPCAST_WIN_URL, DesktopUpdateChecker.defaultManifestUrl(isWindows = true))
        assertEquals(UPDATE_APPCAST_MAC_URL, DesktopUpdateChecker.defaultManifestUrl(isWindows = false))
        assertTrue(DesktopUpdateChecker.isWindowsOs("Windows 11"))
        assertFalse(DesktopUpdateChecker.isWindowsOs("Mac OS X"))

        val winManifest = ReleaseManifest(version = "1.0.3", msiUrl = "https://example.com/app.msi")
        val macManifest = ReleaseManifest(version = "1.0.3", dmgUrl = "https://example.com/app.dmg")
        assertEquals("https://example.com/app.msi", winManifest.resolvedDownloadUrl(isWindows = true))
        assertEquals("https://example.com/app.dmg", macManifest.resolvedDownloadUrl(isWindows = false))
    }
}
