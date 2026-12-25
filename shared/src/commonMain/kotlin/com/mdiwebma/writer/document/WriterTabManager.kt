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
    initialLastLoadedModifiedTime: Long? = null,
) {
    var title by mutableStateOf(initialTitle)
    var filePath by mutableStateOf(initialFilePath)
    var draftFileName by mutableStateOf(initialDraftFileName)
    var isDirty by mutableStateOf(initialIsDirty)
    var lastLoadedModifiedTime by mutableStateOf(initialLastLoadedModifiedTime)
    var isLoaded by mutableStateOf(false)
    var isRawMode by mutableStateOf(false)
    var editorState: HyphenTextState? by mutableStateOf(null)
    var rawTextFieldState: TextFieldState? by mutableStateOf(null)
    val scrollState: ScrollState = ScrollState(0)
    var pendingFocusRequest by mutableStateOf(false)
    internal var isApplyingLoadedContent: Boolean = false
    internal var lastCleanMarkdown: String? = null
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

    var pendingReloadTabId by mutableStateOf<String?>(null)
        private set

    private val dismissedReloadMtimes = mutableMapOf<String, Long>()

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
                        initialLastLoadedModifiedTime = item.lastLoadedModifiedTime,
                    )
                )
            }
            val targetId = persisted.selectedTabId?.takeIf { id -> tabs.any { it.id == id } }
                ?: tabs.first().id
            activeTabId = targetId
            activeTab.pendingFocusRequest = true
            ensureTabLoaded(activeTab)
            checkActiveTabExternalChange()
        }
    }

    fun selectTab(id: String) {
        val target = tabs.firstOrNull { it.id == id } ?: return
        activeTabId = target.id
        target.pendingFocusRequest = true
        ensureTabLoaded(target)
        checkExternalChange(target)
        persistTabs()
    }

    fun ensureTabLoaded(tab: TabDocument) {
        if (tab.isLoaded) return
        val draftContent = tab.draftFileName?.let { storage.readDraft(it) }
        val content = when {
            draftContent != null -> draftContent
            tab.filePath != null -> {
                val path = tab.filePath!!
                tab.lastLoadedModifiedTime = storage.fileLastModified(path)
                storage.readFile(path) ?: ""
            }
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
            initialLastLoadedModifiedTime = storage.fileLastModified(path),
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
        val clean = tab.lastCleanMarkdown
        // HyphenBasicTextEditor의 onStateChange가 delay(300) 후 비동기로 호출되므로
        // clean 기준과 동일하면 지연 콜백을 무시하고, 수정 후 원복된 경우도 dirty를 해제한다.
        // 대용량 문서는 이미 dirty로 전환된 뒤 매번 전체 직렬화 비교하지 않도록 상한을 둔다.
        if (clean != null && (!tab.isDirty || clean.length <= MAX_CLEAN_COMPARE_LENGTH)) {
            val isModified = currentMarkdown(tab) != clean
            if (tab.isDirty != isModified) {
                tab.isDirty = isModified
                persistTabs()
            }
            return
        }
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
        tab.lastCleanMarkdown = content
        tab.lastLoadedModifiedTime = storage.fileLastModified(path)
        dismissedReloadMtimes.remove(id)
        if (pendingReloadTabId == id) pendingReloadTabId = null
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
        tab.lastCleanMarkdown = content
        tab.lastLoadedModifiedTime = storage.fileLastModified(path)
        dismissedReloadMtimes.remove(id)
        if (pendingReloadTabId == id) pendingReloadTabId = null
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
        dismissedReloadMtimes.remove(id)
        if (pendingReloadTabId == id) pendingReloadTabId = null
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
            checkExternalChange(next)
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

    fun checkActiveTabExternalChange() {
        val current = tabs.firstOrNull { it.id == activeTabId } ?: return
        checkExternalChange(current)
    }

    fun checkExternalChange(tab: TabDocument) {
        val path = tab.filePath ?: return
        if (!tab.isLoaded) return
        val diskMtime = storage.fileLastModified(path) ?: return
        if (diskMtime <= 0L) return
        val lastMtime = tab.lastLoadedModifiedTime
        if (lastMtime != null && diskMtime <= lastMtime) return
        val diskContent = storage.readFile(path) ?: return

        if (diskContent == currentMarkdown(tab)) {
            tab.lastLoadedModifiedTime = diskMtime
            dismissedReloadMtimes.remove(tab.id)
            if (pendingReloadTabId == tab.id) pendingReloadTabId = null
            persistTabs()
            return
        }

        if (!tab.isDirty) {
            applyMarkdownToTab(tab, diskContent, markDirty = false)
            tab.lastLoadedModifiedTime = diskMtime
            tab.draftFileName?.let {
                storage.deleteDraft(it)
                tab.draftFileName = null
            }
            dismissedReloadMtimes.remove(tab.id)
            if (pendingReloadTabId == tab.id) pendingReloadTabId = null
            persistTabs()
        } else if (dismissedReloadMtimes[tab.id] != diskMtime) {
            pendingReloadTabId = tab.id
        }
    }

    fun canReloadTab(tab: TabDocument): Boolean {
        val path = tab.filePath ?: return false
        if (tab.isDirty) return true
        val diskMtime = storage.fileLastModified(path) ?: return false
        if (diskMtime <= 0L) return false
        val lastMtime = tab.lastLoadedModifiedTime
        return lastMtime == null || diskMtime > lastMtime
    }

    fun confirmReloadTab(id: String) {
        if (pendingReloadTabId == id) pendingReloadTabId = null
        val tab = tabs.firstOrNull { it.id == id } ?: return
        val path = tab.filePath ?: return
        val diskContent = storage.readFile(path) ?: return
        val diskMtime = storage.fileLastModified(path)
        applyMarkdownToTab(tab, diskContent, markDirty = false)
        tab.lastLoadedModifiedTime = diskMtime
        tab.draftFileName?.let {
            storage.deleteDraft(it)
            tab.draftFileName = null
        }
        dismissedReloadMtimes.remove(id)
        persistTabs()
    }

    fun dismissReloadTab(id: String) {
        if (pendingReloadTabId == id) pendingReloadTabId = null
        val tab = tabs.firstOrNull { it.id == id } ?: return
        val path = tab.filePath ?: return
        storage.fileLastModified(path)?.let { diskMtime ->
            dismissedReloadMtimes[id] = diskMtime
        }
    }

    fun flushUnsavedNewDrafts() {
        for (tab in tabs) {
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
                        lastLoadedModifiedTime = tab.lastLoadedModifiedTime,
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
                state.rawInitialMarkdown = markdown
                state.currentRawMarkdown = markdown
            }
            tab.editorState = state
            tab.rawTextFieldState = rawState
            tab.isDirty = markDirty
            tab.isLoaded = true
            tab.lastCleanMarkdown = if (markDirty) null else currentMarkdown(tab)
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
        private const val MAX_CLEAN_COMPARE_LENGTH = 200_000
    }
}
