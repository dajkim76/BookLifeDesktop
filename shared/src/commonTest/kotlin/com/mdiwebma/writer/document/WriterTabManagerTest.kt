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
}
