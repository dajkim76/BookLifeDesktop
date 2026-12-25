package com.mdiwebma.writer.document

import com.mdiwebma.writer.settings.PersistedTab
import com.mdiwebma.writer.settings.PersistedTabsState
import com.mdiwebma.writer.settings.WriterSettings
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WriterTabManagerTest {

    @Test
    fun restoredTabsLazyLoadOnlyWhenActivated() {
        val backing = MapSettings()
        val settings = WriterSettings(backing)
        val storage = InMemoryDocumentStorage().apply {
            writeFile("/docs/first.md", "# First")
            writeFile("/docs/second.md", "# Second")
        }
        settings.saveTabsState(
            PersistedTabsState(
                tabs = listOf(
                    PersistedTab(id = "t1", title = "first.md", filePath = "/docs/first.md"),
                    PersistedTab(id = "t2", title = "second.md", filePath = "/docs/second.md"),
                ),
                selectedTabId = "t2",
            )
        )

        val manager = WriterTabManager(settings, storage)
        assertEquals(2, manager.tabs.size)
        assertEquals("t2", manager.activeTabId)

        val first = manager.tabs[0]
        val second = manager.tabs[1]
        assertFalse(first.isLoaded)
        assertNull(first.editorState)
        assertTrue(second.isLoaded)
        assertEquals("# Second", second.editorState?.toMarkdown())

        manager.selectTab("t1")
        assertTrue(first.isLoaded)
        assertEquals("# First", first.editorState?.toMarkdown())
    }

    @Test
    fun unsavedNewTabDraftPersistsAndRestoresLikeSublime() {
        val backing = MapSettings()
        val settings = WriterSettings(backing)
        val storage = InMemoryDocumentStorage()

        val manager = WriterTabManager(settings, storage, firstLaunchMarkdown = "")
        val newTab = manager.newTab()
        newTab.editorState!!.insertText("임시 메모 내용")
        manager.markDirty(newTab)
        manager.flushUnsavedNewDrafts()

        assertNotNull(newTab.draftFileName)

        val restored = WriterTabManager(settings, storage)
        val restoredTab = restored.tabs.firstOrNull { it.id == newTab.id }
        assertNotNull(restoredTab)
        assertTrue(restoredTab.isDirty)
        assertEquals("임시 메모 내용", restoredTab.editorState?.toMarkdown())
    }

    @Test
    fun saveTabWritesFileClearsDirtyAndDeletesDraft() {
        val settings = WriterSettings(MapSettings())
        val storage = InMemoryDocumentStorage()
        val manager = WriterTabManager(settings, storage)

        val tab = manager.newTab()
        tab.editorState!!.insertText("# Saved Note")
        manager.markDirty(tab)
        manager.flushUnsavedNewDrafts()
        val draftName = tab.draftFileName
        assertNotNull(draftName)

        assertFalse(manager.saveTab(tab.id))
        assertTrue(manager.saveTabAs(tab.id, "/docs/note.md"))
        assertFalse(tab.isDirty)
        assertEquals("note.md", tab.title)
        assertNull(tab.draftFileName)
        assertNull(storage.readDraft(draftName))
        assertEquals("# Saved Note", storage.readFile("/docs/note.md"))
    }

    @Test
    fun moveTabReordersTabsAndPersistsOrder() {
        val settings = WriterSettings(MapSettings())
        val storage = InMemoryDocumentStorage()
        val manager = WriterTabManager(settings, storage)

        val tab2 = manager.newTab()
        val tab3 = manager.newTab()
        assertEquals(listOf("Untitled", "Untitled 2", "Untitled 3"), manager.tabs.map { it.title })

        manager.moveTab(0, 2)
        assertEquals(listOf("Untitled 2", "Untitled 3", "Untitled"), manager.tabs.map { it.title })

        val restored = WriterTabManager(settings, storage)
        assertEquals(listOf("Untitled 2", "Untitled 3", "Untitled"), restored.tabs.map { it.title })
        assertEquals(tab3.id, restored.activeTabId)
        assertEquals(tab2.id, restored.tabs.first().id)
    }

    @Test
    fun reopenLastClosedTabRestoresFromRecentFilesExcludingOpenTabs() {
        val settings = WriterSettings(MapSettings())
        val storage = InMemoryDocumentStorage()
        storage.writeFile("/docs/a.md", "# A")
        storage.writeFile("/docs/b.md", "# B")
        storage.writeFile("/docs/c.md", "# C")
        val manager = WriterTabManager(settings, storage)

        val tabA = manager.openFile("/docs/a.md")!!
        val tabB = manager.openFile("/docs/b.md")!!
        val untitled = manager.newTab()

        // Only open tabs exist in recentFiles -> nothing closed to reopen
        assertFalse(manager.canReopenClosedTab)

        manager.closeTab(untitled.id)
        assertFalse(manager.canReopenClosedTab)

        // Add another file to recentFiles directly (e.g. from previous session)
        settings.addRecentFile("/docs/c.md")
        manager.notifyRecentFilesChanged()
        assertTrue(manager.canReopenClosedTab)

        // Closing A puts A at the top of recentFiles, then closing B puts B at top
        manager.closeTab(tabA.id)
        manager.closeTab(tabB.id)
        assertTrue(manager.canReopenClosedTab)

        val reopened1 = manager.reopenLastClosedTab()
        assertNotNull(reopened1)
        assertEquals("/docs/b.md", reopened1.filePath)
        assertEquals("b.md", reopened1.title)

        val reopened2 = manager.reopenLastClosedTab()
        assertNotNull(reopened2)
        assertEquals("/docs/a.md", reopened2.filePath)

        val reopened3 = manager.reopenLastClosedTab()
        assertNotNull(reopened3)
        assertEquals("/docs/c.md", reopened3.filePath)
        assertFalse(manager.canReopenClosedTab)
    }

    @Test
    fun dirtyFileBackedTabPersistsDraftAndRestoresUntilSaved() {
        val settings = WriterSettings(MapSettings())
        val storage = InMemoryDocumentStorage().apply {
            setFile("/docs/note.md", "# Original", lastModified = 100L)
        }

        val manager = WriterTabManager(settings, storage)
        val tab = manager.openFile("/docs/note.md")!!
        tab.editorState!!.setMarkdown("# Modified Draft")
        manager.markDirty(tab)
        manager.flushUnsavedNewDrafts()

        val draftName = tab.draftFileName
        assertNotNull(draftName)
        assertEquals("# Original", storage.readFile("/docs/note.md"))

        val restored = WriterTabManager(settings, storage)
        val restoredTab = restored.tabs.firstOrNull { it.id == tab.id }
        assertNotNull(restoredTab)
        assertTrue(restoredTab.isDirty)
        assertEquals("/docs/note.md", restoredTab.filePath)
        assertEquals(100L, restoredTab.lastLoadedModifiedTime)
        assertNull(restored.pendingReloadTabId)
        assertEquals("# Modified Draft", restoredTab.editorState?.toMarkdown())

        assertTrue(restored.saveTab(restoredTab.id))
        assertFalse(restoredTab.isDirty)
        assertNull(restoredTab.draftFileName)
        assertNull(storage.readDraft(draftName))
        assertEquals("# Modified Draft", storage.readFile("/docs/note.md"))
    }

    @Test
    fun cleanFileBackedTabAutoReloadsWhenDiskFileChanges() {
        val settings = WriterSettings(MapSettings())
        val storage = InMemoryDocumentStorage().apply {
            setFile("/docs/a.md", "# A v1", lastModified = 100L)
            setFile("/docs/b.md", "# B v1", lastModified = 100L)
        }

        val manager = WriterTabManager(settings, storage)
        val tabA = manager.openFile("/docs/a.md")!!
        val tabB = manager.openFile("/docs/b.md")!!

        // Update active tab on disk -> window activation check reloads immediately
        storage.setFile("/docs/b.md", "# B v2", lastModified = 200L)
        manager.checkActiveTabExternalChange()
        assertEquals("# B v2", tabB.editorState?.toMarkdown())
        assertFalse(tabB.isDirty)
        assertNull(manager.pendingReloadTabId)
        assertEquals(200L, tabB.lastLoadedModifiedTime)

        // Update inactive tab on disk -> selecting it reloads immediately
        storage.setFile("/docs/a.md", "# A v2", lastModified = 250L)
        manager.selectTab(tabA.id)
        assertEquals("# A v2", tabA.editorState?.toMarkdown())
        assertFalse(tabA.isDirty)
        assertNull(manager.pendingReloadTabId)
        assertEquals(250L, tabA.lastLoadedModifiedTime)
    }

    @Test
    fun dirtyFileBackedTabPromptsReloadAndHandlesConfirmOrDismiss() {
        val settings = WriterSettings(MapSettings())
        val storage = InMemoryDocumentStorage().apply {
            setFile("/docs/doc.md", "# v1", lastModified = 100L)
        }

        val manager = WriterTabManager(settings, storage)
        val tab = manager.openFile("/docs/doc.md")!!
        tab.editorState!!.setMarkdown("# Local Edit")
        manager.markDirty(tab)

        // Touch timestamp with identical content -> no prompt
        storage.setFile("/docs/doc.md", "# Local Edit", lastModified = 150L)
        manager.checkActiveTabExternalChange()
        assertNull(manager.pendingReloadTabId)
        assertEquals(150L, tab.lastLoadedModifiedTime)

        // External change with different content -> prompt instead of overwriting
        storage.setFile("/docs/doc.md", "# External v2", lastModified = 200L)
        manager.checkActiveTabExternalChange()
        assertEquals(tab.id, manager.pendingReloadTabId)
        assertEquals("# Local Edit", tab.editorState?.toMarkdown())

        // Dismiss -> keeps local edit and suppresses repeat prompt for same mtime
        manager.dismissReloadTab(tab.id)
        assertNull(manager.pendingReloadTabId)
        manager.checkActiveTabExternalChange()
        assertNull(manager.pendingReloadTabId)
        assertEquals("# Local Edit", tab.editorState?.toMarkdown())

        // Newer external change -> prompts again, then confirm reloads & clears dirty/draft
        storage.setFile("/docs/doc.md", "# External v3", lastModified = 300L)
        manager.flushUnsavedNewDrafts()
        val draftName = tab.draftFileName
        assertNotNull(draftName)

        manager.checkActiveTabExternalChange()
        assertEquals(tab.id, manager.pendingReloadTabId)
        manager.confirmReloadTab(tab.id)
        assertNull(manager.pendingReloadTabId)
        assertFalse(tab.isDirty)
        assertNull(tab.draftFileName)
        assertNull(storage.readDraft(draftName))
        assertEquals("# External v3", tab.editorState?.toMarkdown())
        assertEquals(300L, tab.lastLoadedModifiedTime)
    }

    @Test
    fun restoredDirtyFileBackedTabDetectsExternalChangeAfterRestart() {
        val settings = WriterSettings(MapSettings())
        val storage = InMemoryDocumentStorage().apply {
            setFile("/docs/doc.md", "# v1", lastModified = 100L)
        }

        val manager = WriterTabManager(settings, storage)
        val tab = manager.openFile("/docs/doc.md")!!
        tab.editorState!!.setMarkdown("# Draft before exit")
        manager.markDirty(tab)
        manager.flushUnsavedNewDrafts()

        // File updated externally while app was closed
        storage.setFile("/docs/doc.md", "# Updated externally", lastModified = 200L)

        val restored = WriterTabManager(settings, storage)
        val restoredTab = restored.tabs.firstOrNull { it.id == tab.id }
        assertNotNull(restoredTab)
        assertEquals("# Draft before exit", restoredTab.editorState?.toMarkdown())
        assertEquals(restoredTab.id, restored.pendingReloadTabId)
    }

    @Test
    fun delayedOnStateChangeAfterReloadOrSaveDoesNotMarkTabDirty() {
        val settings = WriterSettings(MapSettings())
        val storage = InMemoryDocumentStorage().apply {
            setFile("/docs/doc.md", "# v1", lastModified = 100L)
        }

        val manager = WriterTabManager(settings, storage)
        val tab = manager.openFile("/docs/doc.md")!!
        tab.editorState!!.setMarkdown("# Local Edit")
        manager.markDirty(tab)
        assertTrue(tab.isDirty)

        // Simulate external change + user confirming reload
        storage.setFile("/docs/doc.md", "# External v2", lastModified = 200L)
        manager.checkActiveTabExternalChange()
        assertEquals(tab.id, manager.pendingReloadTabId)
        manager.confirmReloadTab(tab.id)
        assertFalse(tab.isDirty)

        // Delayed debounced onStateChange callback fires after isApplyingLoadedContent is false
        manager.markDirty(tab)
        assertFalse(tab.isDirty)

        // Actual user edit DOES mark tab dirty
        tab.editorState!!.setMarkdown("# External v2 edited")
        manager.markDirty(tab)
        assertTrue(tab.isDirty)

        // Saving clears dirty and suppresses delayed unchanged callback
        assertTrue(manager.saveTab(tab.id))
        assertFalse(tab.isDirty)
        manager.markDirty(tab)
        assertFalse(tab.isDirty)
    }

    @Test
    fun rawModeReloadSyncsRawInitialAndCurrentMarkdown() {
        val settings = WriterSettings(MapSettings())
        val storage = InMemoryDocumentStorage().apply {
            setFile("/docs/raw.md", "# v1", lastModified = 100L)
        }

        val manager = WriterTabManager(settings, storage)
        val tab = manager.openFile("/docs/raw.md")!!
        tab.isRawMode = true
        tab.rawTextFieldState!!.edit { replace(0, length, "# Raw local") }
        tab.editorState!!.rawInitialMarkdown = "# v1"
        tab.editorState!!.currentRawMarkdown = "# Raw local"
        manager.markDirty(tab)

        storage.setFile("/docs/raw.md", "# Raw external", lastModified = 200L)
        manager.checkActiveTabExternalChange()
        manager.confirmReloadTab(tab.id)

        assertFalse(tab.isDirty)
        assertEquals("# Raw external", tab.rawTextFieldState!!.text.toString())
        assertEquals("# Raw external", tab.editorState!!.rawInitialMarkdown)
        assertEquals("# Raw external", tab.editorState!!.currentRawMarkdown)
        manager.markDirty(tab)
        assertFalse(tab.isDirty)
    }

    @Test
    fun canReloadTabReflectsFileBackedChanges() {
        val settings = WriterSettings(MapSettings())
        val storage = InMemoryDocumentStorage().apply {
            setFile("/docs/doc.md", "# v1", lastModified = 100L)
        }

        val manager = WriterTabManager(settings, storage)
        val untitled = manager.newTab()
        assertFalse(manager.canReloadTab(untitled))
        untitled.editorState!!.setMarkdown("draft")
        manager.markDirty(untitled)
        assertFalse(manager.canReloadTab(untitled))

        val fileTab = manager.openFile("/docs/doc.md")!!
        assertFalse(manager.canReloadTab(fileTab))

        // Dirty file-backed tab can reload
        fileTab.editorState!!.setMarkdown("# Local edit")
        manager.markDirty(fileTab)
        assertTrue(manager.canReloadTab(fileTab))

        // Saved tab is clean again -> cannot reload until changed
        assertTrue(manager.saveTab(fileTab.id))
        assertFalse(manager.canReloadTab(fileTab))

        // Newer disk mtime on clean tab -> can reload
        storage.setFile("/docs/doc.md", "# v2", lastModified = 200L)
        assertTrue(manager.canReloadTab(fileTab))
    }

    @Test
    fun revertingEditToOriginalClearsDirtyState() {
        val settings = WriterSettings(MapSettings())
        val storage = InMemoryDocumentStorage().apply {
            setFile("/docs/doc.md", "# v1", lastModified = 100L)
        }

        val manager = WriterTabManager(settings, storage)
        val tab = manager.openFile("/docs/doc.md")!!
        assertFalse(tab.isDirty)

        // Add '1' -> dirty
        tab.editorState!!.setMarkdown("# v11")
        manager.markDirty(tab)
        assertTrue(tab.isDirty)

        // Remove '1' back to original -> clean again
        tab.editorState!!.setMarkdown("# v1")
        manager.markDirty(tab)
        assertFalse(tab.isDirty)

        // Raw mode add then revert -> clean again
        tab.isRawMode = true
        tab.rawTextFieldState!!.edit { replace(0, length, "# v12") }
        manager.markDirty(tab)
        assertTrue(tab.isDirty)
        tab.rawTextFieldState!!.edit { replace(0, length, "# v1") }
        manager.markDirty(tab)
        assertFalse(tab.isDirty)
    }

    @Test
    fun largeDocumentSkipsDirtyRevertComparisonAfterBecomingDirty() {
        val settings = WriterSettings(MapSettings())
        val largeContent = "a".repeat(200_001)
        val storage = InMemoryDocumentStorage().apply {
            setFile("/docs/large.md", largeContent, lastModified = 100L)
        }

        val manager = WriterTabManager(settings, storage)
        val tab = manager.openFile("/docs/large.md")!!
        assertFalse(tab.isDirty)

        // Delayed unchanged callback while clean is still ignored
        manager.markDirty(tab)
        assertFalse(tab.isDirty)

        // Once edited and dirty, reverting skips full comparison due to size cap
        tab.editorState!!.setMarkdown(largeContent + "1")
        manager.markDirty(tab)
        assertTrue(tab.isDirty)

        tab.editorState!!.setMarkdown(largeContent)
        manager.markDirty(tab)
        assertTrue(tab.isDirty)
    }
}
