package com.mdiwebma.booklife.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.denser.hyphen.ui.image.HyphenImageConfig
import com.denser.hyphen.ui.image.HyphenImageTarget
import com.denser.hyphen.ui.link.HyphenLinkConfig
import com.mdiwebma.booklife.data.PostRecord
import com.mdiwebma.writer.editor.BookLineMarkdownEditor
import com.mdiwebma.writer.editor.createBookLineHyphenState
import com.mdiwebma.writer.editor.toggleHyphenRawMode
import com.mdiwebma.writer.editor.toMarkdownClean
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BOOK_LINK_REGEX = Regex("book:([0-9a-zA-Z_]+)")
private val HEADING_LINE_REGEX = Regex("^(#{1,6})\\s+(.+)$")

@Composable
fun WritingListPane(
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val dateFormat = remember { SimpleDateFormat("MM.dd HH:mm", Locale.getDefault()) }

    Column(modifier = modifier.fillMaxHeight().background(MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = state.writingSearchQuery,
                onValueChange = {
                    state.writingSearchQuery = it
                    state.reloadWritings()
                },
                placeholder = { Text("글 FTS 검색", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = { state.createNewWriting() }) {
                Text("+ 새 글", style = MaterialTheme.typography.labelSmall)
            }
        }
        HorizontalDivider()

        if (state.writings.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("작성된 글이 없습니다.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { state.createNewWriting() }) { Text("+ 새 글 쓰기") }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(state.writings, key = { it.id }) { post ->
                    val selected = state.selectedWriting?.id == post.id
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surface,
                            )
                            .clickable { state.selectedWriting = post }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = post.title.ifBlank { "제목 없음" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val preview = post.text.lineSequence().firstOrNull { it.isNotBlank() }?.take(60).orEmpty()
                        if (preview.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = preview,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = dateFormat.format(Date(post.updatedTime)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
fun WritingEditorPane(
    post: PostRecord,
    state: BookLifeAppState,
    onMarkdownSnapshotChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var titleDraft by remember(post.id) { mutableStateOf(post.title) }
    val hyphenState = remember(post.id) {
        createBookLineHyphenState().apply { setMarkdown(post.text) }
    }
    var isRawMode by remember(post.id) { mutableStateOf(false) }
    val rawTextFieldState = rememberTextFieldState(initialText = post.text)
    var dirtyCounter by remember(post.id) { mutableStateOf(0) }
    var showBookLinkPicker by remember(post.id) { mutableStateOf(false) }

    val postImagesDir = remember(post.id, post.type) {
        File(state.repository.imagesRootDir, post.postDir).also { if (!it.exists()) it.mkdirs() }
    }

    LaunchedEffect(post.id) {
        onMarkdownSnapshotChanged(post.text)
    }

    // 500ms 디바운스 자동 저장
    LaunchedEffect(post.id, titleDraft, dirtyCounter) {
        if (dirtyCounter == 0 && titleDraft == post.title) return@LaunchedEffect
        delay(500)
        val md = hyphenState.toMarkdownClean()
        onMarkdownSnapshotChanged(md)
        state.saveWriting(post.id, titleDraft, md)
    }

    // 다른 글 전환 시 즉시 플러시
    DisposableEffect(post.id) {
        onDispose {
            val md = hyphenState.toMarkdownClean()
            if (md != post.text || titleDraft != post.title) {
                state.saveWriting(post.id, titleDraft, md)
            }
        }
    }

    val linkConfig = remember(post.id) {
        HyphenLinkConfig(
            onFollowLink = { url ->
                if (url.startsWith("book:")) {
                    state.openBookInSplitViewBySyncId(url.removePrefix("book:").trim())
                }
            },
        )
    }

    val imageConfig = remember(postImagesDir) {
        HyphenImageConfig(
            baseDir = postImagesDir,
            targetProvider = { HyphenImageTarget(directory = postImagesDir, urlPrefix = "./") },
        )
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Editor Header (Title + Actions)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = titleDraft,
                onValueChange = { titleDraft = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (titleDraft.isEmpty()) {
                        Text(
                            "제목을 입력하세요",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        )
                    }
                    inner()
                },
            )
            TextButton(onClick = { showBookLinkPicker = true }) {
                Text("📚 책 연결", style = MaterialTheme.typography.labelMedium)
            }
            TextButton(onClick = {
                state.repository.deletePost(post.id)
                state.reloadWritings()
            }) {
                Text("삭제", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
            }
        }
        HorizontalDivider()

        val scrollState = rememberScrollState()
        BookLineMarkdownEditor(
            state = hyphenState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            showToolbar = true,
            isRawMode = isRawMode,
            rawTextFieldState = rawTextFieldState,
            onToggleRawMode = {
                isRawMode = toggleHyphenRawMode(
                    state = hyphenState,
                    currentIsRawMode = isRawMode,
                    rawTextFieldState = rawTextFieldState,
                    onMarkdownChange = {
                        dirtyCounter++
                        onMarkdownSnapshotChanged(hyphenState.toMarkdownClean())
                    },
                )
            },
            imageConfig = imageConfig,
            linkConfig = linkConfig,
            editorScrollState = scrollState,
            onMarkdownChange = {
                dirtyCounter++
                onMarkdownSnapshotChanged(hyphenState.toMarkdownClean())
            },
        )
    }

    if (showBookLinkPicker) {
        AlertDialog(
            onDismissRequest = { showBookLinkPicker = false },
            title = { Text("책 링크 삽입 (book:<syncId>)") },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp).fillMaxWidth()) {
                    items(state.books, key = { it.id }) { book ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val linkMd = "[${book.title}](book:${book.syncId})"
                                    val current = hyphenState.toMarkdownClean()
                                    val next = if (current.isBlank()) linkMd else "$current\n$linkMd"
                                    hyphenState.setMarkdown(next)
                                    dirtyCounter++
                                    onMarkdownSnapshotChanged(next)
                                    showBookLinkPicker = false
                                }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                        ) {
                            Text("📖 ${book.title}", style = MaterialTheme.typography.bodyMedium)
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBookLinkPicker = false }) { Text("닫기") } },
        )
    }
}

@Composable
fun WritingInspectorPane(
    post: PostRecord,
    markdownText: String,
    state: BookLifeAppState,
    modifier: Modifier = Modifier,
) {
    val headings = remember(markdownText) {
        markdownText.lineSequence().mapNotNull { line ->
            val match = HEADING_LINE_REGEX.matchEntire(line.trim()) ?: return@mapNotNull null
            match.groupValues[1].length to match.groupValues[2].trim()
        }.toList()
    }
    val linkedBookSyncIds = remember(markdownText) {
        BOOK_LINK_REGEX.findAll(markdownText).map { it.groupValues[1] }.distinct().toList()
    }
    val linkedBooks = remember(linkedBookSyncIds, state.books) {
        linkedBookSyncIds.mapNotNull { state.repository.getPostBySyncId(it) }
    }
    val charCount = markdownText.length
    val charNoSpace = markdownText.count { !it.isWhitespace() }
    val wordCount = remember(markdownText) {
        markdownText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val images = remember(post.id, markdownText) {
        state.repository.listPostImages(post.type, post.id)
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("인스펙터", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        HorizontalDivider()

        // Stats
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("문서 통계", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("글자수(공백 포함): $charCount", style = MaterialTheme.typography.bodySmall)
            Text("글자수(공백 제외): $charNoSpace", style = MaterialTheme.typography.bodySmall)
            Text("단어수: $wordCount", style = MaterialTheme.typography.bodySmall)
        }
        HorizontalDivider()

        // Outline
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("목차 (${headings.size})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (headings.isEmpty()) {
                Text("헤딩(#)이 없습니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                headings.forEach { (level, text) ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = ((level - 1) * 10).dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        HorizontalDivider()

        // Linked books
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("연결된 책 (${linkedBooks.size})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (linkedBooks.isEmpty()) {
                Text("연결된 책이 없습니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                linkedBooks.forEach { book ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { state.splitViewBook = book },
                    ) {
                        Text(
                            text = "📖 ${book.title}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(8.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        HorizontalDivider()

        // Images
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("첨부 파일 (${images.size})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (images.isEmpty()) {
                Text("첨부된 파일이 없습니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                images.forEach { file ->
                    Text("• ${file.name}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
