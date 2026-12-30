package com.mdiwebma.writer

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import com.denser.hyphen.ui.internal.OrphanNavigationKeyEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.denser.hyphen.markdown.MarkdownConstants
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.denser.hyphen.ui.link.HyphenLinkConfig
import com.mdiwebma.writer.document.DocumentStorage
import com.mdiwebma.writer.document.ExternalFileChangedDialog
import com.mdiwebma.writer.document.UnsavedChangesDialog
import com.mdiwebma.writer.document.WriterTabBar
import com.mdiwebma.writer.document.WriterTabManager
import com.mdiwebma.writer.document.createPlatformDocumentStorage
import com.mdiwebma.writer.editor.BookLineMarkdownEditor
import com.mdiwebma.writer.editor.HeadingOutlineDrawerPanel
import com.mdiwebma.writer.editor.toggleHyphenRawMode
import com.mdiwebma.writer.editor.writerEditorColorScheme
import com.mdiwebma.writer.image.InstallWriterImageLoader
import com.mdiwebma.writer.settings.EditorFontFamily
import com.mdiwebma.writer.settings.EditorLineHeightPreset
import com.mdiwebma.writer.settings.EditorTextSizePreset
import com.mdiwebma.writer.settings.WriterSettings
import com.mdiwebma.writer.settings.WriterSettingsDialog
import com.mdiwebma.writer.settings.toComposeFontFamily
import kotlinx.coroutines.launch
import java.io.File
import java.net.URI
import java.net.URLDecoder
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.fmt_outline
import writer.shared.generated.resources.heading_outline
import writer.shared.generated.resources.settings_default_app_desktop_only
import writer.shared.generated.resources.settings_title

private const val INITIAL_MARKDOWN = """# Hyphen Markdown Editor

Compose Multiplatform으로 마이그레이션된 **마크다운 에디터**입니다.

### 지원 스타일
- **Bold**, *Italic*, __Underline__, ~~Strikethrough~~
- ==Highlight== 및 `Inline Code`
- 체크리스트:
  - [x] hyphen 모듈 commonMain 복사
  - [x] BookLineMarkdownEditor & HyphenToolbar 연동
  - [ ] 추가 기능 고도화

```kotlin
fun main() {
    println("Hello, Writer with Hyphen!")
}
```

> 여기에 인용구를 작성할 수 있습니다.

### 이미지 로드 테스트
![Compose Logo](https://raw.githubusercontent.com/JetBrains/compose-multiplatform/master/artwork/compose-logo.png)

스크롤바 테스트를 위해 긴 텍스트를 포함합니다:
- 줄 1: 에디터 오른쪽에 수직 스크롤바가 표시됩니다.
- 줄 2: 창 크기를 줄여도 부드럽게 스크롤할 수 있습니다.
- 줄 3: 상단 서식 툴바는 마우스 휠, 좌우 드래그, 하단 수평 스크롤바로 스크롤할 수 있습니다.
- 줄 4: 서식 툴바의 다양한 기능들을 자유롭게 사용해보세요.
- 줄 5: 표(Table), 수평선(HR), 취소선, 글자 색상 스타일 등을 지원합니다.
"""

@Composable
@Preview
fun App() {
    InstallWriterImageLoader()

    WriterScreen()
}

@Composable
fun WriterDesktopApp(
    writerSettings: WriterSettings,
    documentStorage: DocumentStorage,
    tabManager: WriterTabManager,
    onRequestOpenFile: () -> Unit,
    onRequestSave: (tabId: String) -> Unit,
    onRequestSaveAs: (tabId: String, onComplete: (Boolean) -> Unit) -> Unit,
    showSettingsDialog: Boolean,
    onOpenSettings: () -> Unit,
    onDismissSettings: () -> Unit,
    onSetDefaultMarkdownApp: () -> String,
    showExitConfirmDialog: Boolean,
    onDismissExitConfirm: () -> Unit,
    onConfirmExitDiscard: () -> Unit,
    onConfirmExitSave: () -> Unit,
) {
    OrphanNavigationKeyEffect(enabled = true)
    InstallWriterImageLoader()

    WriterScreen(
        writerSettings = writerSettings,
        documentStorage = documentStorage,
        tabManager = tabManager,
        onRequestOpenFile = onRequestOpenFile,
        onRequestSave = onRequestSave,
        onRequestSaveAs = onRequestSaveAs,
        externalShowSettingsDialog = showSettingsDialog,
        onOpenSettings = onOpenSettings,
        onDismissSettings = onDismissSettings,
        onSetDefaultMarkdownApp = onSetDefaultMarkdownApp,
        showExitConfirmDialog = showExitConfirmDialog,
        onDismissExitConfirm = onDismissExitConfirm,
        onConfirmExitDiscard = onConfirmExitDiscard,
        onConfirmExitSave = onConfirmExitSave,
        handleFileShortcuts = false,
        resolveRelativeImagesFromFile = true,
    )
}

@Composable
fun WriterScreen(
    writerSettings: WriterSettings = remember { WriterSettings() },
    documentStorage: DocumentStorage = remember { createPlatformDocumentStorage() },
    tabManager: WriterTabManager = remember(writerSettings, documentStorage) {
        WriterTabManager(writerSettings, documentStorage, INITIAL_MARKDOWN)
    },
    onRequestOpenFile: () -> Unit = {},
    onRequestSave: (tabId: String) -> Unit = { tabManager.saveTab(it) },
    onRequestSaveAs: (tabId: String, onComplete: (Boolean) -> Unit) -> Unit = { _, onComplete ->
        onComplete(false)
    },
    externalShowSettingsDialog: Boolean? = null,
    onOpenSettings: (() -> Unit)? = null,
    onDismissSettings: (() -> Unit)? = null,
    onSetDefaultMarkdownApp: (() -> String)? = null,
    showExitConfirmDialog: Boolean = false,
    onDismissExitConfirm: () -> Unit = {},
    onConfirmExitDiscard: () -> Unit = {},
    onConfirmExitSave: () -> Unit = {},
    handleFileShortcuts: Boolean = true,
    resolveRelativeImagesFromFile: Boolean = getPlatform().name.startsWith("Java"),
) {
    val isDark = isSystemInDarkTheme()
    MaterialTheme(colorScheme = writerEditorColorScheme(isDark)) {
        val activeTab = tabManager.activeTab
        val editorState = activeTab.editorState ?: return@MaterialTheme
        val rawTextFieldState = activeTab.rawTextFieldState ?: remember { TextFieldState() }
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        val originalLayoutDirection = LocalLayoutDirection.current
        var pendingCloseTabId by remember { mutableStateOf<String?>(null) }
        var internalShowSettings by remember { mutableStateOf(false) }
        var textSizeLevel by remember(writerSettings) {
            mutableStateOf(writerSettings.loadTextSizeLevel())
        }
        var lineHeightLevel by remember(writerSettings) {
            mutableStateOf(writerSettings.loadLineHeightLevel())
        }
        var editorFontFamily by remember(writerSettings) {
            mutableStateOf(writerSettings.loadFontFamily())
        }
        val textSizePreset = EditorTextSizePreset.fromLevel(textSizeLevel)
        val lineHeightPreset = EditorLineHeightPreset.fromLevel(lineHeightLevel)
        val resolvedFontFamily = editorFontFamily.toComposeFontFamily()
        val isSettingsOpen = externalShowSettingsDialog ?: internalShowSettings
        val openSettingsAction: () -> Unit = onOpenSettings ?: { internalShowSettings = true }
        val dismissSettingsAction: () -> Unit = onDismissSettings ?: { internalShowSettings = false }
        val defaultAppDesktopOnlyMessage = stringResource(Res.string.settings_default_app_desktop_only)
        val effectiveOnSetDefaultMarkdownApp: () -> String =
            onSetDefaultMarkdownApp ?: { defaultAppDesktopOnlyMessage }

        fun requestCloseTab(tabId: String) {
            val target = tabManager.tabs.firstOrNull { it.id == tabId } ?: return
            if (target.isDirty) {
                pendingCloseTabId = target.id
            } else {
                tabManager.closeTab(target.id)
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = drawerState.isOpen,
                modifier = Modifier
                    .fillMaxSize()
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown) {
                            val isPrimary = event.isCtrlPressed || event.isMetaPressed
                            if (event.key == Key.Escape && drawerState.isOpen) {
                                scope.launch { drawerState.close() }
                                return@onPreviewKeyEvent true
                            }
                            if (isPrimary && !event.isShiftPressed && !event.isAltPressed && event.key == Key.W) {
                                requestCloseTab(tabManager.activeTabId)
                                return@onPreviewKeyEvent true
                            }
                            if (handleFileShortcuts) {
                                if (isPrimary && !event.isShiftPressed && !event.isAltPressed && event.key == Key.T) {
                                    tabManager.newTab()
                                    return@onPreviewKeyEvent true
                                }
                                if (isPrimary && event.isShiftPressed && !event.isAltPressed && event.key == Key.T) {
                                    tabManager.reopenLastClosedTab()
                                    return@onPreviewKeyEvent true
                                }
                                if (isPrimary && !event.isShiftPressed && !event.isAltPressed && event.key == Key.O) {
                                    onRequestOpenFile()
                                    return@onPreviewKeyEvent true
                                }
                                if (isPrimary && !event.isShiftPressed && !event.isAltPressed && event.key == Key.S) {
                                    onRequestSave(tabManager.activeTabId)
                                    return@onPreviewKeyEvent true
                                }
                                if (isPrimary && event.isShiftPressed && !event.isAltPressed && event.key == Key.S) {
                                    onRequestSaveAs(tabManager.activeTabId) {}
                                    return@onPreviewKeyEvent true
                                }
                            }
                        }
                        false
                    },
                drawerContent = {
                    CompositionLocalProvider(LocalLayoutDirection provides originalLayoutDirection) {
                        ModalDrawerSheet(
                            modifier = Modifier
                                .width(280.dp)
                                .fillMaxHeight(),
                            drawerShape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
                            drawerContainerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            HeadingOutlineDrawerPanel(
                                state = editorState,
                                isRawMode = activeTab.isRawMode,
                                rawTextFieldState = rawTextFieldState,
                                onSelectHeading = { item ->
                                    editorState.scrollToOffset(item.offset)
                                    scope.launch {
                                        drawerState.close()
                                        activeTab.pendingFocusRequest = true
                                    }
                                },
                                onClose = {
                                    scope.launch {
                                        drawerState.close()
                                        activeTab.pendingFocusRequest = true
                                    }
                                },
                            )
                        }
                    }
                },
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides originalLayoutDirection) {
                    Scaffold(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface)
                            .safeContentPadding(),
                        containerColor = MaterialTheme.colorScheme.surface,
                        topBar = {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "BookLife",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(
                                            modifier = Modifier.focusProperties { canFocus = false },
                                            onClick = openSettingsAction,
                                        ) {
                                            Text(stringResource(Res.string.settings_title))
                                        }
                                        IconButton(
                                            modifier = Modifier.focusProperties { canFocus = false },
                                            onClick = {
                                                scope.launch {
                                                    if (drawerState.isOpen) drawerState.close() else drawerState.open()
                                                }
                                            },
                                        ) {
                                            Icon(
                                                painter = painterResource(Res.drawable.fmt_outline),
                                                contentDescription = stringResource(Res.string.heading_outline),
                                                modifier = Modifier.size(20.dp),
                                                tint = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                )
                                WriterTabBar(
                                    tabs = tabManager.tabs,
                                    activeTabId = tabManager.activeTabId,
                                    onSelectTab = { tabManager.selectTab(it) },
                                    onCloseTab = { requestCloseTab(it) },
                                    onNewTab = { tabManager.newTab() },
                                    onMoveTab = { from, to -> tabManager.moveTab(from, to) },
                                    onSaveTab = { onRequestSave(it) },
                                    onSaveTabAs = { tabId -> onRequestSaveAs(tabId) {} },
                                    canReloadTab = { tabManager.canReloadTab(it) },
                                    onReloadTab = { tabManager.confirmReloadTab(it) },
                                )
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                )
                            }
                        },
                    ) { paddingValues ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(paddingValues),
                        ) {
                            key(activeTab.id) {
                                val uriHandler = LocalUriHandler.current
                                val activeImageConfig = remember(activeTab.filePath, resolveRelativeImagesFromFile) {
                                    val baseDir = if (resolveRelativeImagesFromFile) {
                                        activeTab.filePath?.let { File(it).absoluteFile.parentFile }
                                    } else {
                                        null
                                    }
                                    HyphenImageConfig(
                                        baseDir = baseDir,
                                        onImageClick = {},
                                    )
                                }
                                val activeLinkConfig = remember(
                                    activeTab.filePath,
                                    resolveRelativeImagesFromFile,
                                    tabManager,
                                    uriHandler,
                                ) {
                                    HyphenLinkConfig(
                                        onFollowLink = { url ->
                                            if (resolveRelativeImagesFromFile) {
                                                val baseDir = activeTab.filePath?.let { File(it).absoluteFile.parentFile }
                                                val mdFile = resolveMarkdownLinkFile(url, baseDir)
                                                if (mdFile != null) {
                                                    tabManager.openFile(mdFile.absolutePath)
                                                    return@HyphenLinkConfig
                                                }
                                            }
                                            val targetUrl = normalizeExternalLinkUrl(url)
                                            try {
                                                uriHandler.openUri(targetUrl)
                                            } catch (_: Throwable) {
                                            }
                                        }
                                    )
                                }
                                BookLineMarkdownEditor(
                                    state = editorState,
                                    imageConfig = activeImageConfig,
                                    linkConfig = activeLinkConfig,
                                    showToolbar = true,
                                    showBorder = false,
                                    textSizePreset = textSizePreset,
                                    lineHeight = lineHeightPreset.lineHeight,
                                    fontFamily = resolvedFontFamily,
                                    isRawMode = activeTab.isRawMode,
                                    rawTextFieldState = rawTextFieldState,
                                    editorScrollState = activeTab.scrollState,
                                    requestFocusOnMount = activeTab.pendingFocusRequest,
                                    onFocusRequestConsumed = { activeTab.pendingFocusRequest = false },
                                    onToggleRawMode = {
                                        activeTab.isRawMode = toggleHyphenRawMode(
                                            state = editorState,
                                            currentIsRawMode = activeTab.isRawMode,
                                            rawTextFieldState = rawTextFieldState,
                                            onMarkdownChange = { tabManager.markDirty(activeTab) },
                                        )
                                    },
                                    onMarkdownChange = {
                                        tabManager.markDirty(activeTab)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .padding(horizontal = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        val closeTarget = pendingCloseTabId?.let { id -> tabManager.tabs.firstOrNull { it.id == id } }
        if (closeTarget != null) {
            UnsavedChangesDialog(
                tabTitle = closeTarget.title,
                onSave = {
                    val saved = tabManager.saveTab(closeTarget.id)
                    if (saved) {
                        pendingCloseTabId = null
                        tabManager.closeTab(closeTarget.id)
                    } else {
                        onRequestSaveAs(closeTarget.id) { didSave ->
                            pendingCloseTabId = null
                            if (didSave) {
                                tabManager.closeTab(closeTarget.id)
                            }
                        }
                    }
                },
                onDiscard = {
                    pendingCloseTabId = null
                    tabManager.closeTab(closeTarget.id)
                },
                onCancel = {
                    pendingCloseTabId = null
                },
            )
        }

        if (showExitConfirmDialog) {
            val dirtyNames = tabManager.dirtySavedTabs().joinToString(", ") { it.title }
            UnsavedChangesDialog(
                tabTitle = dirtyNames,
                onSave = onConfirmExitSave,
                onDiscard = onConfirmExitDiscard,
                onCancel = onDismissExitConfirm,
            )
        }

        val reloadTarget = tabManager.pendingReloadTabId?.let { id -> tabManager.tabs.firstOrNull { it.id == id } }
        if (reloadTarget != null) {
            ExternalFileChangedDialog(
                tabTitle = reloadTarget.title,
                onReload = { tabManager.confirmReloadTab(reloadTarget.id) },
                onKeep = { tabManager.dismissReloadTab(reloadTarget.id) },
            )
        }

        if (isSettingsOpen) {
            WriterSettingsDialog(
                selectedTextSizeLevel = textSizeLevel,
                onSelectTextSizeLevel = { level ->
                    textSizeLevel = level
                    writerSettings.saveTextSizeLevel(level)
                },
                selectedLineHeightLevel = lineHeightLevel,
                onSelectLineHeightLevel = { level ->
                    lineHeightLevel = level
                    writerSettings.saveLineHeightLevel(level)
                },
                selectedFontFamily = editorFontFamily,
                onSelectFontFamily = { fontOption ->
                    editorFontFamily = fontOption
                    writerSettings.saveFontFamily(fontOption)
                },
                onSetDefaultMarkdownApp = effectiveOnSetDefaultMarkdownApp,
                onDismiss = dismissSettingsAction,
            )
        }
    }
}

private val LINK_URI_SCHEME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]+:")

internal fun normalizeExternalLinkUrl(url: String): String {
    val cleanUrl = MarkdownConstants.cleanDestinationUrl(url).trim()
    if (cleanUrl.isEmpty()) return ""
    return if (cleanUrl.startsWith("//") || LINK_URI_SCHEME_REGEX.containsMatchIn(cleanUrl)) {
        cleanUrl
    } else {
        "https://$cleanUrl"
    }
}

private fun isMarkdownFileExtension(path: String): Boolean {
    val lower = path.lowercase()
    return lower.endsWith(".md") || lower.endsWith(".markdown")
}

internal fun resolveMarkdownLinkFile(url: String, baseDir: File?): File? {
    val cleanUrl = MarkdownConstants.cleanDestinationUrl(url).trim()
    if (cleanUrl.isEmpty() || cleanUrl.startsWith("#")) return null

    if (cleanUrl.startsWith("file:", ignoreCase = true)) {
        val withoutFragment = cleanUrl.substringBefore('#').substringBefore('?')
        val file = try {
            File(URI(withoutFragment)).normalize()
        } catch (_: Exception) {
            File(withoutFragment.substringAfter(':').removePrefix("//")).normalize()
        }
        return if (isMarkdownFileExtension(file.name) && file.isFile) file else null
    }

    if (cleanUrl.startsWith("//") || LINK_URI_SCHEME_REGEX.containsMatchIn(cleanUrl)) {
        return null
    }

    val pathPart = cleanUrl.substringBefore('#').substringBefore('?').trim()
    if (pathPart.isEmpty() || !isMarkdownFileExtension(pathPart)) return null

    val directFile = File(pathPart)
    if (directFile.isAbsolute) {
        val normalized = directFile.normalize()
        return if (normalized.isFile) normalized else null
    }

    if (baseDir == null) return null

    val relativePath = pathPart.removePrefix("./")
    val candidate = File(baseDir, relativePath).normalize()
    if (candidate.isFile) return candidate

    if (relativePath.contains('%')) {
        val decoded = try {
            URLDecoder.decode(relativePath.replace("+", "%2B"), "UTF-8")
        } catch (_: Exception) {
            null
        }
        if (decoded != null) {
            val decodedCandidate = File(baseDir, decoded).normalize()
            if (decodedCandidate.isFile) return decodedCandidate
        }
    }

    return null
}
