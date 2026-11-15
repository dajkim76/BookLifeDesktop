package com.mdiwebma.writer.document

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.denser.hyphen.state.HyphenTextState
import com.mdiwebma.writer.editor.createBookLineHyphenState
import com.mdiwebma.writer.editor.toMarkdownClean
import com.mdiwebma.writer.settings.PersistedTab
import com.mdiwebma.writer.settings.PersistedTabsState
import com.mdiwebma.writer.settings.WriterSettings
import kotlin.random.Random

class TabDocument(
    val id: String,
    initialTitle: String,
    initialFilePath: String? = null,
    initialDraftFileName: String? = null,
    initialIsDirty: Boolean = false,
) {
    var title by mutableStateOf(initialTitle)
    var filePath by mutableStateOf(initialFilePath)
    var draftFileName by mutableStateOf(initialDraftFileName)
    var isDirty by mutableStateOf(initialIsDirty)
    var isLoaded by mutableStateOf(false)
    var isRawMode by mutableStateOf(false)
    var editorState: HyphenTextState? by mutableStateOf(null)
    var rawTextFieldState: TextFieldState? by mutableStateOf(null)
    val scrollState: ScrollState = ScrollState(0)
    var pendingFocusRequest by mutableStateOf(false)
    internal var isApplyingLoadedContent: Boolean = false
}

class WriterTabManager(
    private val settings: WriterSettings,
    private val storage: DocumentStorage,
    private val firstLaunchMarkdown: String = "",
) {
    val tabs = mutableStateListOf<TabDocument>()
    private var recentFilesRevision by mutableStateOf(0)
    val canReopenClosedTab: Boolean
        get() {
            recentFilesRevision
            val openPaths = tabs.mapNotNull { it.filePath }.toSet()
            return settings.loadRecentFiles().any { it !in openPaths }
        }
    var activeTabId by mutableStateOf("")
        private set

    val activeTab: TabDocument
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    init {
        val persisted = settings.loadTabsState()
        if (persisted.tabs.isEmpty()) {
            val initialTab = TabDocument(
                id = generateTabId(),
                initialTitle = DEFAULT_TAB_TITLE,
            )
            tabs.add(initialTab)
            activeTabId = initialTab.id
            initialTab.pendingFocusRequest = true
            applyMarkdownToTab(initialTab, firstLaunchMarkdown, markDirty = false)
            persistTabs()
        } else {
            persisted.tabs.forEach { item ->
                tabs.add(
                    TabDocument(
                        id = item.id,
                        initialTitle = item.title,
                        initialFilePath = item.filePath,
                        initialDraftFileName = item.draftFileName,
                        initialIsDirty = item.isDirty,
                    )
                )
            }
            val targetId = persisted.selectedTabId?.takeIf { id -> tabs.any { it.id == id } }
                ?: tabs.first().id
            activeTabId = targetId
            activeTab.pendingFocusRequest = true
            ensureTabLoaded(activeTab)
        }
    }

    fun selectTab(id: String) {
        val target = tabs.firstOrNull { it.id == id } ?: return
        activeTabId = target.id
        target.pendingFocusRequest = true
        ensureTabLoaded(target)
        persistTabs()
    }

    fun ensureTabLoaded(tab: TabDocument) {
        if (tab.isLoaded) return
        val content = when {
            tab.draftFileName != null -> {
                storage.readDraft(tab.draftFileName!!)
                    ?: tab.filePath?.let { storage.readFile(it) }
                    ?: ""
            }
            tab.filePath != null -> storage.readFile(tab.filePath!!) ?: ""
            else -> ""
        }
        applyMarkdownToTab(tab, content, markDirty = tab.isDirty)
    }

    fun newTab(): TabDocument {
        val nextTitle = nextUntitledTitle()
        val tab = TabDocument(
            id = generateTabId(),
            initialTitle = nextTitle,
        )
        tabs.add(tab)
        activeTabId = tab.id
        tab.pendingFocusRequest = true
        applyMarkdownToTab(tab, "", markDirty = false)
        persistTabs()
        return tab
    }

    fun openFile(path: String): TabDocument? {
        val existing = tabs.firstOrNull { it.filePath == path }
        if (existing != null) {
            selectTab(existing.id)
            settings.addRecentFile(path)
            return existing
        }
        val content = storage.readFile(path) ?: return null
        val tab = TabDocument(
            id = generateTabId(),
            initialTitle = storage.fileNameFromPath(path),
            initialFilePath = path,
        )
        tabs.add(tab)
        activeTabId = tab.id
        tab.pendingFocusRequest = true
        applyMarkdownToTab(tab, content, markDirty = false)
        settings.addRecentFile(path)
        persistTabs()
        return tab
    }

    fun markDirty(tab: TabDocument) {
        if (tab.isApplyingLoadedContent) return
        if (!tab.isDirty) {
            tab.isDirty = true
            persistTabs()
        }
    }

    fun currentMarkdown(tab: TabDocument): String {
        val state = tab.editorState
        if (tab.isLoaded && state != null) {
            return if (tab.isRawMode && tab.rawTextFieldState != null) {
                tab.rawTextFieldState!!.text.toString()
            } else {
                state.toMarkdownClean()
            }
        }
        return tab.draftFileName?.let { storage.readDraft(it) }
            ?: tab.filePath?.let { storage.readFile(it) }
            ?: ""
    }

    fun saveTab(id: String): Boolean {
        val tab = tabs.firstOrNull { it.id == id } ?: return false
        val path = tab.filePath ?: return false
        val content = currentMarkdown(tab)
        if (!storage.writeFile(path, content)) return false
        tab.isDirty = false
        tab.draftFileName?.let {
            storage.deleteDraft(it)
            tab.draftFileName = null
        }
        settings.addRecentFile(path)
        persistTabs()
        return true
    }

    fun saveTabAs(id: String, path: String): Boolean {
        val tab = tabs.firstOrNull { it.id == id } ?: return false
        val content = currentMarkdown(tab)
        if (!storage.writeFile(path, content)) return false
        tab.filePath = path
        tab.title = storage.fileNameFromPath(path)
        tab.isDirty = false
        tab.draftFileName?.let {
            storage.deleteDraft(it)
            tab.draftFileName = null
        }
        settings.addRecentFile(path)
        persistTabs()
        return true
    }

    fun closeTab(id: String) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        val removed = tabs.removeAt(index)
        removed.filePath?.let { path ->
            settings.addRecentFile(path)
            recentFilesRevision++
        }
        removed.draftFileName?.let { storage.deleteDraft(it) }

        if (tabs.isEmpty()) {
            val fresh = TabDocument(
                id = generateTabId(),
                initialTitle = DEFAULT_TAB_TITLE,
            )
            tabs.add(fresh)
            activeTabId = fresh.id
            fresh.pendingFocusRequest = true
            applyMarkdownToTab(fresh, "", markDirty = false)
        } else if (activeTabId == id) {
            val nextIndex = index.coerceAtMost(tabs.lastIndex)
            val next = tabs[nextIndex]
            activeTabId = next.id
            next.pendingFocusRequest = true
            ensureTabLoaded(next)
        }
        persistTabs()
    }

    fun notifyRecentFilesChanged() {
        recentFilesRevision++
    }

    fun reopenLastClosedTab(): TabDocument? {
        val openPaths = tabs.mapNotNull { it.filePath }.toSet()
        val candidates = settings.loadRecentFiles().filter { it !in openPaths }
        for (path in candidates) {
            val reopened = openFile(path)
            if (reopened != null) {
                recentFilesRevision++
                return reopened
            }
        }
        return null
    }

    fun moveTab(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        if (fromIndex !in tabs.indices || toIndex !in tabs.indices) return
        val moved = tabs.removeAt(fromIndex)
        tabs.add(toIndex, moved)
        activeTab.pendingFocusRequest = true
        persistTabs()
    }

    fun flushUnsavedNewDrafts() {
        for (tab in tabs) {
            if (tab.filePath != null) continue
            if (tab.isDirty) {
                val draftName = tab.draftFileName ?: "${tab.id}.md"
                val content = currentMarkdown(tab)
                if (storage.writeDraft(draftName, content)) {
                    tab.draftFileName = draftName
                }
            } else {
                tab.draftFileName?.let {
                    storage.deleteDraft(it)
                    tab.draftFileName = null
                }
            }
        }
        persistTabs()
    }

    fun dirtySavedTabs(): List<TabDocument> = tabs.filter { it.filePath != null && it.isDirty }

    fun persistTabs() {
        settings.saveTabsState(
            PersistedTabsState(
                tabs = tabs.map { tab ->
                    PersistedTab(
                        id = tab.id,
                        title = tab.title,
                        filePath = tab.filePath,
                        draftFileName = tab.draftFileName,
                        isDirty = tab.isDirty,
                    )
                },
                selectedTabId = activeTabId,
            )
        )
    }

    private fun applyMarkdownToTab(tab: TabDocument, markdown: String, markDirty: Boolean) {
        val state = tab.editorState ?: createBookLineHyphenState()
        tab.isApplyingLoadedContent = true
        try {
            state.setMarkdown(markdown)
            state.textFieldState.edit { selection = TextRange.Zero }
            val rawState = tab.rawTextFieldState ?: TextFieldState()
            if (tab.isRawMode) {
                rawState.edit {
                    replace(0, length, markdown)
                    selection = TextRange.Zero
                }
            }
            tab.editorState = state
            tab.rawTextFieldState = rawState
            tab.isDirty = markDirty
            tab.isLoaded = true
        } finally {
            tab.isApplyingLoadedContent = false
        }
    }

    private fun nextUntitledTitle(): String {
        val existingTitles = tabs.map { it.title }.toSet()
        if (DEFAULT_TAB_TITLE !in existingTitles) return DEFAULT_TAB_TITLE
        var index = 2
        while ("$DEFAULT_TAB_TITLE $index" in existingTitles) {
            index++
        }
        return "$DEFAULT_TAB_TITLE $index"
    }

    private fun generateTabId(): String {
        return "tab-${Random.nextLong().toULong().toString(16)}"
    }

    companion object {
        const val DEFAULT_TAB_TITLE = "Untitled"
    }
}
