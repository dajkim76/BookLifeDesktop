package com.mdiwebma.writer

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import com.denser.hyphen.model.MarkupStyle
import com.mdiwebma.writer.editor.BookLineMarkdownEditor
import com.mdiwebma.writer.editor.HeadingOutlineDrawerPanel
import com.mdiwebma.writer.editor.HyphenToolbarDefaults
import com.mdiwebma.writer.editor.createBookLineHyphenState
import com.mdiwebma.writer.editor.toggleHyphenRawMode
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MigratedFeaturesUiTest {

    private inline fun withEnglishLocale(block: () -> Unit) {
        val previous = Locale.getDefault()
        Locale.setDefault(Locale.ENGLISH)
        try {
            block()
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun appRendersTopBarAndTogglesRightOutlineDrawer() = withEnglishLocale {
        runComposeUiTest {
            setContent {
                WriterScreen(
                    writerSettings = com.mdiwebma.writer.settings.WriterSettings(
                        com.russhwolf.settings.MapSettings()
                    ),
                    documentStorage = com.mdiwebma.writer.document.InMemoryDocumentStorage(),
                )
            }
            waitForIdle()

            onNodeWithText("BookLife Desktop").assertIsDisplayed()
            val outlineButton = onNode(
                hasContentDescription("Outline") and hasAnySibling(hasText("Settings"))
            )
            outlineButton.assertIsDisplayed()

            // Open right-side outline drawer
            outlineButton.performClick()
            waitForIdle()

            // Headings inside HeadingOutlineDrawerPanel are visible while drawer is open
            onNodeWithText("이미지 로드 테스트").assertIsDisplayed()

            // Clicking a heading inside the drawer selects it and closes the drawer
            onNodeWithText("이미지 로드 테스트").performClick()
            waitForIdle()
            onNodeWithText("이미지 로드 테스트").assertIsNotDisplayed()
            onAllNodes(hasSetTextAction())[0].assertIsFocused()

            // Re-open drawer and close via Escape key
            outlineButton.performClick()
            waitForIdle()
            onNodeWithText("이미지 로드 테스트").assertIsDisplayed()

            onNodeWithContentDescription("Close").performKeyInput {
                pressKey(Key.Escape)
            }
            waitForIdle()
            onNodeWithText("이미지 로드 테스트").assertIsNotDisplayed()
        }
    }

    @Test
    fun findAndReplaceShortcutSearchReplaceAllPreservingStylesAndEscapeClose() = withEnglishLocale {
        runComposeUiTest {
            val state = createBookLineHyphenState().apply {
                setMarkdown("**alpha** beta\nalpha gamma\nalpha delta")
            }
            val overlayState = HyphenToolbarDefaults.getOverlayState(state)

            setContent {
                Column(modifier = Modifier.fillMaxSize()) {
                    BookLineMarkdownEditor(
                        state = state,
                        showToolbar = true,
                        showBorder = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            waitForIdle()

            // Focus editor and press Ctrl+F to open Find & Replace bar
            onNode(hasSetTextAction()).performClick()
            waitForIdle()
            onNode(hasSetTextAction()).performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.F)
                }
            }
            waitForIdle()

            assertTrue(overlayState.findReplaceVisible.value, "Ctrl+F should open Find & Replace bar")

            // Find input is the first Popup text field inside FindReplaceBar
            val findInput = onAllNodes(hasSetTextAction())[1]
            findInput.performTextInput("alpha")
            waitForIdle()

            onNodeWithText("1/3").assertIsDisplayed()

            // Navigate next match
            onNodeWithContentDescription("Next").performClick()
            waitForIdle()
            onNodeWithText("2/3").assertIsDisplayed()

            // Replace all with "omega" and verify bold formatting is preserved
            val replaceInput = onAllNodes(hasSetTextAction()).onLast()
            replaceInput.performClick()
            replaceInput.performTextReplacement("omega")
            waitForIdle()

            onNodeWithText("All").performClick()
            waitForIdle()

            assertEquals("**omega** beta\nomega gamma\nomega delta", state.toMarkdown())

            // Pressing Escape closes the Find & Replace bar (even when inside Popup)
            replaceInput.performKeyInput {
                pressKey(Key.Escape)
            }
            waitForIdle()

            assertFalse(overlayState.findReplaceVisible.value, "Escape should close Find & Replace bar")
        }
    }

    @Test
    fun slashCommandMenuFiltersAndExecutesHeadingFormatting() = withEnglishLocale {
        runComposeUiTest {
            val state = createBookLineHyphenState()

            setContent {
                Column(modifier = Modifier.fillMaxSize()) {
                    BookLineMarkdownEditor(
                        state = state,
                        showToolbar = true,
                        showBorder = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            waitForIdle()

            val editor = onNode(hasSetTextAction())
            editor.performClick()
            editor.performTextInput("/head")
            waitForIdle()

            onNodeWithText("Heading 1").assertIsDisplayed()
            onNodeWithText("Heading 1").performClick()
            waitForIdle()

            assertEquals("", state.text)
            editor.performTextInput("Title")
            waitForIdle()
            assertEquals("# Title", state.toMarkdown())
        }
    }

    @Test
    fun headingOutlineDialogRawJumpAndTextCountDialogWork() = withEnglishLocale {
        runComposeUiTest {
            val state = createBookLineHyphenState().apply {
                setMarkdown("# First\nHello world\n## Second\nMore words")
            }
            val overlayState = HyphenToolbarDefaults.getOverlayState(state)
            val rawState = TextFieldState()
            var isRawMode by mutableStateOf(false)

            setContent {
                Column(modifier = Modifier.fillMaxSize()) {
                    BookLineMarkdownEditor(
                        state = state,
                        showToolbar = true,
                        showBorder = false,
                        isRawMode = isRawMode,
                        rawTextFieldState = rawState,
                        onToggleRawMode = {
                            isRawMode = toggleHyphenRawMode(
                                state = state,
                                currentIsRawMode = isRawMode,
                                rawTextFieldState = rawState,
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                    HeadingOutlineDrawerPanel(
                        state = state,
                        isRawMode = isRawMode,
                        rawTextFieldState = rawState,
                        onSelectHeading = { item ->
                            state.scrollToOffset(item.offset)
                        },
                        onClose = {},
                    )
                }
            }
            waitForIdle()

            // Verify HeadingOutlineDialog displays headings and closes cleanly
            overlayState.outlineDialogVisible.value = true
            waitForIdle()
            onAllNodesWithText("Second").onFirst().performClick()
            waitForIdle()
            assertFalse(overlayState.outlineDialogVisible.value)

            // Switch to Raw mode and verify drawer jump updates rawTextFieldState cursor offset
            isRawMode = toggleHyphenRawMode(
                state = state,
                currentIsRawMode = isRawMode,
                rawTextFieldState = rawState,
            )
            waitForIdle()

            val headings = state.getHeadingOutline()
            assertEquals(2, headings.size)
            val expectedRawSecondOffset = rawState.text.toString().indexOf("## Second")
            onNodeWithText("Second").performClick()
            waitForIdle()
            assertEquals(expectedRawSecondOffset, rawState.selection.start)

            // Verify TextCountDialog displays accurate line/word counts and dismisses
            val counts = state.getTextCounts()
            overlayState.textCountDialogVisible.value = true
            waitForIdle()

            onNodeWithText("Text Count").assertIsDisplayed()
            onNodeWithText(counts.lineCount.toString()).assertIsDisplayed()
            onNodeWithText("OK").performClick()
            waitForIdle()
            assertFalse(overlayState.textCountDialogVisible.value)
        }
    }

    @Test
    fun slashCommandMenuNavigatesWithArrowsScrollsAndExecutesWithEnter() = withEnglishLocale {
        runComposeUiTest {
            val state = createBookLineHyphenState()

            setContent {
                Column(modifier = Modifier.fillMaxSize()) {
                    BookLineMarkdownEditor(
                        state = state,
                        showToolbar = true,
                        showBorder = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            waitForIdle()

            // Focus editor and open '/' menu
            val editor = onNode(hasSetTextAction())
            editor.performClick()
            waitForIdle()
            editor.performTextInput("/")
            waitForIdle()

            assertEquals(23, state.suggestionCount)
            assertEquals(0, state.suggestionSelectedIndex)
            onNodeWithText("Bold").assertIsDisplayed()
            onNodeWithText("/bold").assertIsDisplayed()
            onNodeWithText("/italic").assertIsDisplayed()

            // Navigate Down x2 (0 -> 1 -> 2), then Up x1 (2 -> 1 = Italic), and execute with Enter
            editor.performKeyInput {
                pressKey(Key.DirectionDown)
                pressKey(Key.DirectionDown)
                pressKey(Key.DirectionUp)
            }
            waitForIdle()
            assertEquals(1, state.suggestionSelectedIndex)

            editor.performKeyInput {
                pressKey(Key.Enter)
            }
            waitForIdle()
            assertEquals(null, state.activeTrigger)
            assertEquals(0, state.suggestionCount)

            editor.performTextInput("hello")
            waitForIdle()
            assertEquals("*hello*", state.toMarkdown())

            // Re-open '/' menu on clean content, wrap Up from 0 -> last item (22), and execute with Enter
            state.setMarkdown("")
            waitForIdle()
            editor.performClick()
            editor.performTextInput("/")
            waitForIdle()
            assertEquals(0, state.suggestionSelectedIndex)

            editor.performKeyInput {
                pressKey(Key.DirectionUp)
            }
            waitForIdle()
            assertEquals(22, state.suggestionSelectedIndex)
            onNodeWithText("Insert Current Time").assertIsDisplayed()

            editor.performKeyInput {
                pressKey(Key.Enter)
            }
            waitForIdle()
            assertEquals(null, state.activeTrigger)
            assertTrue(state.toMarkdown().isNotEmpty(), "Executing Insert Current Time should insert text")

            // Navigate Down past initial viewport to Heading 1 (7) and execute via NumPadEnter
            state.setMarkdown("")
            waitForIdle()
            editor.performClick()
            editor.performTextInput("/")
            waitForIdle()
            editor.performKeyInput {
                repeat(7) {
                    pressKey(Key.DirectionDown)
                }
            }
            waitForIdle()
            assertEquals(7, state.suggestionSelectedIndex)
            onNodeWithText("Heading 1").assertIsDisplayed()

            editor.performKeyInput {
                pressKey(Key.NumPadEnter)
            }
            waitForIdle()
            editor.performTextInput("Title")
            waitForIdle()
            assertEquals("# Title", state.toMarkdown())

            // When filtered list is empty, Enter must not be swallowed (inserts newline instead)
            state.setMarkdown("")
            waitForIdle()
            editor.performClick()
            editor.performTextInput("/zzz")
            waitForIdle()
            assertEquals(0, state.suggestionCount)

            editor.performKeyInput {
                pressKey(Key.Enter)
            }
            waitForIdle()
            assertTrue(state.text.contains('\n'), "Enter on empty filtered slash menu should insert newline")
        }
    }

    @Test
    fun outlineDrawerScrollsUnfocusedEditorInRichAndRawModes() = withEnglishLocale {
        runComposeUiTest {
            val filler = (1..35).joinToString("\n") { "Filler line $it for scroll overflow" }
            val markdown = "# Top Heading\n\n$filler\n\n## Bottom Heading\n\nTail line"
            val state = createBookLineHyphenState().apply {
                setMarkdown(markdown)
            }
            val rawState = TextFieldState()
            var isRawMode by mutableStateOf(false)
            val editorScrollState = ScrollState(0)

            setContent {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.height(300.dp)) {
                        BookLineMarkdownEditor(
                            state = state,
                            showToolbar = true,
                            showBorder = false,
                            isRawMode = isRawMode,
                            rawTextFieldState = rawState,
                            editorScrollState = editorScrollState,
                            onToggleRawMode = {
                                isRawMode = toggleHyphenRawMode(
                                    state = state,
                                    currentIsRawMode = isRawMode,
                                    rawTextFieldState = rawState,
                                )
                            },
                        )
                    }
                    HeadingOutlineDrawerPanel(
                        state = state,
                        isRawMode = isRawMode,
                        rawTextFieldState = rawState,
                        onSelectHeading = { item ->
                            state.scrollToOffset(item.offset)
                        },
                        onClose = {},
                    )
                }
            }
            waitForIdle()

            assertTrue(editorScrollState.maxValue > 0, "Long document should overflow editor viewport")
            assertEquals(0, editorScrollState.value)

            // Rich mode, unfocused editor: clicking Bottom Heading in drawer panel must scroll down
            onNodeWithText("Bottom Heading").performClick()
            waitForIdle()
            assertTrue(
                editorScrollState.value > 0,
                "Drawer heading selection in Rich mode should scroll editor when unfocused (value=${editorScrollState.value})",
            )

            // Jump back to Top Heading -> must scroll back up to 0
            onNodeWithText("Top Heading").performClick()
            waitForIdle()
            assertEquals(0, editorScrollState.value)

            // Raw mode, unfocused editor: clicking Bottom Heading must also scroll down
            isRawMode = toggleHyphenRawMode(
                state = state,
                currentIsRawMode = isRawMode,
                rawTextFieldState = rawState,
            )
            waitForIdle()
            assertTrue(editorScrollState.maxValue > 0)

            onNodeWithText("Bottom Heading").performClick()
            waitForIdle()
            assertTrue(
                editorScrollState.value > 0,
                "Drawer heading selection in Raw mode should scroll editor when unfocused (value=${editorScrollState.value})",
            )
        }
    }

    @Test
    fun hardwareShortcutsReorganizedAndConflictFree() = withEnglishLocale {
        runComposeUiTest {
            val state = createBookLineHyphenState()

            setContent {
                Column(modifier = Modifier.fillMaxSize()) {
                    BookLineMarkdownEditor(
                        state = state,
                        showToolbar = true,
                        showBorder = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            waitForIdle()

            val editor = onNode(hasSetTextAction())

            // Ctrl+Space no longer clears styles; Ctrl+N clears styles
            state.setMarkdown("**bold**")
            waitForIdle()
            editor.performClick()
            state.textFieldState.edit { selection = TextRange(0, length) }
            waitForIdle()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.Spacebar)
                }
            }
            waitForIdle()
            assertTrue(state.spans.any { it.style == MarkupStyle.Bold })

            state.textFieldState.edit { selection = TextRange(0, length) }
            waitForIdle()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.N)
                }
            }
            waitForIdle()
            assertTrue(state.spans.none { it.style == MarkupStyle.Bold })
            assertEquals("bold", state.toMarkdown())

            // Ctrl+I stays Italic
            state.setMarkdown("")
            waitForIdle()
            editor.performClick()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.I)
                }
            }
            editor.performTextInput("ital")
            waitForIdle()
            assertEquals("*ital*", state.toMarkdown())

            // Ctrl+J toggles InlineCode
            state.setMarkdown("")
            waitForIdle()
            editor.performClick()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.J)
                }
            }
            editor.performTextInput("code")
            waitForIdle()
            assertEquals("`code`", state.toMarkdown())

            // Ctrl+K and Ctrl+Shift+H both toggle Highlight
            state.setMarkdown("")
            waitForIdle()
            editor.performClick()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.K)
                }
            }
            editor.performTextInput("hl1")
            waitForIdle()
            assertEquals("==hl1==", state.toMarkdown())

            state.setMarkdown("")
            waitForIdle()
            editor.performClick()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    withKeyDown(Key.ShiftLeft) {
                        pressKey(Key.H)
                    }
                }
            }
            editor.performTextInput("hl2")
            waitForIdle()
            assertEquals("==hl2==", state.toMarkdown())

            // Ctrl+L toggles Link
            state.setMarkdown("site")
            waitForIdle()
            editor.performClick()
            state.textFieldState.edit { selection = TextRange(0, length) }
            waitForIdle()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.L)
                }
            }
            waitForIdle()
            assertTrue(state.spans.any { it.style is MarkupStyle.Link })
            state.activeLinkForEditing = null
            waitForIdle()

            // Ctrl+Shift+N -> OrderedList; Ctrl+Shift+L -> BulletList; Ctrl+Shift+C -> Checkbox (+ Ctrl+Enter toggle)
            state.setMarkdown("item")
            waitForIdle()
            editor.performClick()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    withKeyDown(Key.ShiftLeft) {
                        pressKey(Key.N)
                    }
                }
            }
            waitForIdle()
            assertTrue(state.toMarkdown().startsWith("1. "), "Actual: ${state.toMarkdown()}")

            state.setMarkdown("item")
            waitForIdle()
            editor.performClick()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    withKeyDown(Key.ShiftLeft) {
                        pressKey(Key.L)
                    }
                }
            }
            waitForIdle()
            assertTrue(state.toMarkdown().startsWith("- "), "Actual: ${state.toMarkdown()}")

            state.setMarkdown("todo")
            waitForIdle()
            editor.performClick()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    withKeyDown(Key.ShiftLeft) {
                        pressKey(Key.C)
                    }
                }
            }
            waitForIdle()
            assertTrue(state.toMarkdown().startsWith("- [ ] "), "Actual: ${state.toMarkdown()}")

            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.Enter)
                }
            }
            waitForIdle()
            assertTrue(state.toMarkdown().startsWith("- [x] "), "Actual: ${state.toMarkdown()}")

            // Ctrl+Shift+J -> CodeBlock
            state.setMarkdown("")
            waitForIdle()
            editor.performClick()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    withKeyDown(Key.ShiftLeft) {
                        pressKey(Key.J)
                    }
                }
            }
            waitForIdle()
            assertTrue(state.spans.any { it.style is MarkupStyle.CodeBlock })

            // Ctrl+Shift+T no longer inserts a table (reserved for reopening closed file tab)
            state.setMarkdown("")
            waitForIdle()
            editor.performClick()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    withKeyDown(Key.ShiftLeft) {
                        pressKey(Key.T)
                    }
                }
            }
            waitForIdle()
            assertTrue(state.spans.none { it.style is MarkupStyle.Table })

            // Ctrl+Shift+I -> Image insert alert dialog
            state.setMarkdown("")
            waitForIdle()
            editor.performClick()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    withKeyDown(Key.ShiftLeft) {
                        pressKey(Key.I)
                    }
                }
            }
            waitForIdle()
            assertTrue(state.showImageInsertDialog)
            onNodeWithText("Insert Image").assertIsDisplayed()
        }
    }

    @Test
    fun outlineShortcutFindSelectionSeedingAndLinkUrlFocusEnterApply() = withEnglishLocale {
        runComposeUiTest {
            val state = createBookLineHyphenState().apply {
                setMarkdown("# First Heading\n\nalpha beta\ngamma delta\n\n## Second Heading\n\nsite")
            }
            val overlayState = HyphenToolbarDefaults.getOverlayState(state)

            setContent {
                Column(modifier = Modifier.fillMaxSize()) {
                    BookLineMarkdownEditor(
                        state = state,
                        showToolbar = true,
                        showBorder = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            waitForIdle()

            val editor = onAllNodes(hasSetTextAction()).onFirst()
            editor.performClick()
            waitForIdle()

            // 1. Ctrl+Shift+O opens HeadingOutlineDialog
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    withKeyDown(Key.ShiftLeft) {
                        pressKey(Key.O)
                    }
                }
            }
            waitForIdle()
            assertTrue(overlayState.outlineDialogVisible.value, "Ctrl+Shift+O should open outline dialog")
            onNodeWithText("Second Heading").assertIsDisplayed()
            onNodeWithText("Second Heading").performClick()
            waitForIdle()
            assertFalse(overlayState.outlineDialogVisible.value)

            // 2. Ctrl+F seeds find keyword from multi-line selection up to line separator
            editor.performClick()
            val multiLineStart = state.text.indexOf("beta")
            val multiLineEnd = state.text.indexOf("delta")
            state.textFieldState.edit { selection = TextRange(multiLineStart, multiLineEnd) }
            waitForIdle()

            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.F)
                }
            }
            waitForIdle()
            assertTrue(overlayState.findReplaceVisible.value)
            assertEquals("beta", overlayState.findQuery.value)

            // Collapsed selection on re-trigger must keep existing find query
            state.textFieldState.edit { selection = TextRange(0, 0) }
            waitForIdle()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.F)
                }
            }
            waitForIdle()
            assertEquals("beta", overlayState.findQuery.value)

            // Selection starting with '\n' yields empty prefix before separator, so preserves existing query
            val nlStart = state.text.indexOf("\ngamma")
            state.textFieldState.edit { selection = TextRange(nlStart, nlStart + 4) }
            waitForIdle()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.F)
                }
            }
            waitForIdle()
            assertEquals("beta", overlayState.findQuery.value)

            // Close Find bar
            onAllNodes(hasSetTextAction())[1].performKeyInput {
                pressKey(Key.Escape)
            }
            waitForIdle()
            assertFalse(overlayState.findReplaceVisible.value)

            // Opening Find via toolbar button also seeds find query up to line separator
            editor.performClick()
            val alphaStart = state.text.indexOf("alpha")
            val gammaEnd = state.text.indexOf("gamma") + 2
            state.textFieldState.edit { selection = TextRange(alphaStart, gammaEnd) }
            waitForIdle()
            onNodeWithContentDescription("Find & Replace").performScrollTo().performClick()
            waitForIdle()
            assertTrue(overlayState.findReplaceVisible.value)
            assertEquals("alpha beta", overlayState.findQuery.value)
            onAllNodes(hasSetTextAction())[1].performKeyInput {
                pressKey(Key.Escape)
            }
            waitForIdle()
            assertFalse(overlayState.findReplaceVisible.value)

            // 3. Ctrl+L opens Link dialog -> focuses URL input (not Display Text) -> Enter applies link
            editor.performClick()
            val siteStart = state.text.indexOf("site")
            state.textFieldState.edit { selection = TextRange(siteStart, siteStart + 4) }
            waitForIdle()
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.L)
                }
            }
            waitForIdle()
            assertTrue(state.activeLinkForEditing != null, "Ctrl+L should open link edit dialog")

            val linkDialogInputs = onAllNodes(hasSetTextAction())
            val displayTextInput = linkDialogInputs[1]
            val urlInput = linkDialogInputs[2]
            displayTextInput.assertIsNotFocused()
            urlInput.assertIsFocused()

            urlInput.performTextInput("example.com")
            waitForIdle()

            urlInput.performKeyInput {
                pressKey(Key.Enter)
            }
            waitForIdle()
            assertEquals(null, state.activeLinkForEditing, "Enter in URL field should apply and close link dialog")
            assertTrue(
                state.toMarkdown().contains("[site](https://example.com)"),
                "Expected [site](https://example.com) in ${state.toMarkdown()}",
            )
        }
    }

    @Test
    fun tabBarSupportsNewTabDirtyDotAndCloseConfirmAlert() = withEnglishLocale {
        runComposeUiTest {
            setContent {
                WriterScreen(
                    writerSettings = com.mdiwebma.writer.settings.WriterSettings(
                        com.russhwolf.settings.MapSettings()
                    ),
                    documentStorage = com.mdiwebma.writer.document.InMemoryDocumentStorage(),
                )
            }
            waitForIdle()

            onNodeWithText("Settings").assertIsDisplayed()
            onNodeWithContentDescription("New Tab").performClick()
            waitForIdle()

            onNodeWithText("Untitled 2").assertIsDisplayed()

            val editor = onAllNodes(hasSetTextAction())[0]
            editor.performClick()
            editor.performTextInput("Hello tab")
            waitUntil(timeoutMillis = 2000) {
                onAllNodes(hasContentDescription("Unsaved changes: Untitled 2"))
                    .fetchSemanticsNodes().isNotEmpty()
            }

            onNodeWithContentDescription("Unsaved changes: Untitled 2").assertIsDisplayed()

            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.W)
                }
            }
            waitForIdle()

            onNodeWithText("Save").assertIsDisplayed()
            onNodeWithText("Don't Save").assertIsDisplayed()
            onNodeWithText("Cancel").assertIsDisplayed()

            onNodeWithText("Don't Save").performClick()
            waitForIdle()

            onNodeWithText("Untitled 2").assertDoesNotExist()
        }
    }

    @Test
    fun settingsDialogAllowsSelectingTextSizeAndDefaultAppButton() = withEnglishLocale {
        runComposeUiTest {
            val backing = com.russhwolf.settings.MapSettings()
            val settings = com.mdiwebma.writer.settings.WriterSettings(backing)
            setContent {
                WriterScreen(
                    writerSettings = settings,
                    documentStorage = com.mdiwebma.writer.document.InMemoryDocumentStorage(),
                )
            }
            waitForIdle()

            onNodeWithText("Settings").performClick()
            waitForIdle()

            onNodeWithText("Set as default app for .md files").assertIsDisplayed()
            onNodeWithText("Large").performClick()
            waitForIdle()

            assertEquals(3, settings.loadTextSizeLevel())
            onNodeWithText("Text Size (Large, Body 23sp)").assertIsDisplayed()

            onNodeWithText("Close").performClick()
            waitForIdle()
            onNodeWithText("Set as default app for .md files").assertDoesNotExist()
        }
    }

    @Test
    fun newTabAutomaticallyFocusesEditor() = withEnglishLocale {
        runComposeUiTest {
            val settings = com.mdiwebma.writer.settings.WriterSettings(com.russhwolf.settings.MapSettings())
            setContent {
                WriterScreen(
                    writerSettings = settings,
                    documentStorage = com.mdiwebma.writer.document.InMemoryDocumentStorage(),
                )
            }
            waitForIdle()

            onNodeWithContentDescription("New Tab").performClick()
            waitForIdle()

            onNodeWithText("Untitled 2").assertIsDisplayed()
            onAllNodes(hasSetTextAction())[0].assertIsFocused()
        }
    }

    @Test
    fun switchingTabsPreservesScrollPositionAndCursor() = withEnglishLocale {
        runComposeUiTest {
            val settings = com.mdiwebma.writer.settings.WriterSettings(com.russhwolf.settings.MapSettings())
            val storage = com.mdiwebma.writer.document.InMemoryDocumentStorage()
            val longMarkdown = (1..120).joinToString("\n\n") { "Line $it with enough text to scroll vertically." }
            val tabManager = com.mdiwebma.writer.document.WriterTabManager(settings, storage, longMarkdown)
            setContent {
                WriterScreen(
                    writerSettings = settings,
                    documentStorage = storage,
                    tabManager = tabManager,
                )
            }
            waitForIdle()

            val firstTab = tabManager.tabs.first()
            val targetOffset = 30
            runOnIdle {
                firstTab.editorState!!.textFieldState.edit {
                    selection = androidx.compose.ui.text.TextRange(targetOffset)
                }
            }
            waitForIdle()

            runOnIdle {
                kotlinx.coroutines.runBlocking {
                    firstTab.scrollState.scrollTo(400)
                }
            }
            waitForIdle()
            val scrolledBeforeSwitch = firstTab.scrollState.value
            assertTrue(scrolledBeforeSwitch > 0, "Expected scrollState.value > 0 before switching tabs, got $scrolledBeforeSwitch")

            onNodeWithContentDescription("New Tab").performClick()
            waitForIdle()
            onNodeWithText("Untitled 2").assertIsDisplayed()

            onNodeWithText(firstTab.title).performClick()
            waitForIdle()

            assertEquals(scrolledBeforeSwitch, firstTab.scrollState.value)
            assertEquals(androidx.compose.ui.text.TextRange(targetOffset), firstTab.editorState!!.textFieldState.selection)
            onAllNodes(hasSetTextAction())[0].assertIsFocused()
        }
    }

    @Test
    fun openFilePlacesCursorAtStartOfFirstLineAndKeepsTopScroll() = withEnglishLocale {
        runComposeUiTest {
            val settings = com.mdiwebma.writer.settings.WriterSettings(com.russhwolf.settings.MapSettings())
            val storage = com.mdiwebma.writer.document.InMemoryDocumentStorage()
            val longMarkdown = (1..120).joinToString("\n\n") { "Line $it with enough text to scroll vertically." }
            storage.writeFile("/docs/long.md", longMarkdown)
            val tabManager = com.mdiwebma.writer.document.WriterTabManager(settings, storage, "# Initial")
            setContent {
                WriterScreen(
                    writerSettings = settings,
                    documentStorage = storage,
                    tabManager = tabManager,
                )
            }
            waitForIdle()

            runOnIdle {
                tabManager.openFile("/docs/long.md")
            }
            waitForIdle()

            val openedTab = tabManager.activeTab
            assertEquals("long.md", openedTab.title)
            assertEquals(androidx.compose.ui.text.TextRange.Zero, openedTab.editorState!!.textFieldState.selection)
            assertEquals(0, openedTab.scrollState.value)
            onAllNodes(hasSetTextAction())[0].assertIsFocused()
        }
    }

    @Test
    fun initialLaunchAndClosingTabWithShortcutFocusActiveEditor() = withEnglishLocale {
        runComposeUiTest {
            val settings = com.mdiwebma.writer.settings.WriterSettings(com.russhwolf.settings.MapSettings())
            setContent {
                WriterScreen(
                    writerSettings = settings,
                    documentStorage = com.mdiwebma.writer.document.InMemoryDocumentStorage(),
                )
            }
            waitForIdle()

            onAllNodes(hasSetTextAction())[0].assertIsFocused()

            onNodeWithContentDescription("New Tab").performClick()
            waitForIdle()
            onNodeWithText("Untitled 2").assertIsDisplayed()
            onAllNodes(hasSetTextAction())[0].assertIsFocused()

            onAllNodes(hasSetTextAction())[0].performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.W)
                }
            }
            waitForIdle()

            onNodeWithText("Untitled 2").assertDoesNotExist()
            onAllNodes(hasSetTextAction())[0].assertIsFocused()
        }
    }

    @Test
    fun draggingTabReordersTabs() = withEnglishLocale {
        runComposeUiTest {
            val settings = com.mdiwebma.writer.settings.WriterSettings(com.russhwolf.settings.MapSettings())
            val storage = com.mdiwebma.writer.document.InMemoryDocumentStorage()
            val tabManager = com.mdiwebma.writer.document.WriterTabManager(settings, storage, "# Tab 1")
            setContent {
                WriterScreen(
                    writerSettings = settings,
                    documentStorage = storage,
                    tabManager = tabManager,
                )
            }
            waitForIdle()

            onNodeWithContentDescription("New Tab").performClick()
            waitForIdle()
            assertEquals(listOf("Untitled", "Untitled 2"), tabManager.tabs.map { it.title })

            val tab1Node = onNodeWithText("Untitled")
            val tab2Bounds = onNodeWithText("Untitled 2").fetchSemanticsNode().boundsInRoot
            tab1Node.performTouchInput {
                down(center)
                moveBy(androidx.compose.ui.geometry.Offset(tab2Bounds.width + 80f, 0f))
                up()
            }
            waitForIdle()

            assertEquals(listOf("Untitled 2", "Untitled"), tabManager.tabs.map { it.title })
            onAllNodes(hasSetTextAction())[0].assertIsFocused()
        }
    }

    @Test
    fun desktopModeDefersMenuShortcutsToMenuBarWithoutDoubleTrigger() = withEnglishLocale {
        runComposeUiTest {
            var openCalls = 0
            var saveCalls = 0
            var saveAsCalls = 0
            val settings = com.mdiwebma.writer.settings.WriterSettings(com.russhwolf.settings.MapSettings())
            val storage = com.mdiwebma.writer.document.InMemoryDocumentStorage()
            val tabManager = com.mdiwebma.writer.document.WriterTabManager(settings, storage, "# Tab 1")
            setContent {
                WriterScreen(
                    writerSettings = settings,
                    documentStorage = storage,
                    tabManager = tabManager,
                    onRequestOpenFile = { openCalls++ },
                    onRequestSave = { saveCalls++ },
                    onRequestSaveAs = { _, onComplete ->
                        saveAsCalls++
                        onComplete(false)
                    },
                    handleFileShortcuts = false,
                )
            }
            waitForIdle()

            val editor = onAllNodes(hasSetTextAction())[0]
            editor.performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    pressKey(Key.O)
                    pressKey(Key.T)
                    pressKey(Key.S)
                    withKeyDown(Key.ShiftLeft) {
                        pressKey(Key.S)
                    }
                }
            }
            waitForIdle()

            assertEquals(0, openCalls)
            assertEquals(0, saveCalls)
            assertEquals(0, saveAsCalls)
            assertEquals(1, tabManager.tabs.size)
        }
    }

    @Test
    fun shiftHomeAndShiftEndSelectWithinCurrentLine() = withEnglishLocale {
        runComposeUiTest {
            val settings = com.mdiwebma.writer.settings.WriterSettings(com.russhwolf.settings.MapSettings())
            val storage = com.mdiwebma.writer.document.InMemoryDocumentStorage()
            val tabManager = com.mdiwebma.writer.document.WriterTabManager(
                settings,
                storage,
                "first line\nsecond line here\nthird line",
            )
            setContent {
                WriterScreen(
                    writerSettings = settings,
                    documentStorage = storage,
                    tabManager = tabManager,
                )
            }
            waitForIdle()

            val editorState = tabManager.activeTab.editorState!!
            // Place cursor in the middle of "second line here" ("second |line here")
            val middleOffset = "first line\nsecond ".length
            runOnIdle {
                editorState.textFieldState.edit {
                    selection = TextRange(middleOffset)
                }
            }
            waitForIdle()

            val editor = onAllNodes(hasSetTextAction())[0]
            editor.performKeyInput {
                withKeyDown(Key.ShiftLeft) {
                    pressKey(Key.MoveHome)
                }
            }
            waitForIdle()
            assertEquals(
                TextRange(middleOffset, "first line\n".length),
                editorState.textFieldState.selection,
            )

            runOnIdle {
                editorState.textFieldState.edit {
                    selection = TextRange(middleOffset)
                }
            }
            waitForIdle()

            editor.performKeyInput {
                withKeyDown(Key.ShiftLeft) {
                    pressKey(Key.MoveEnd)
                }
            }
            waitForIdle()
            assertEquals(
                TextRange(middleOffset, "first line\nsecond line here".length),
                editorState.textFieldState.selection,
            )
        }
    }

    @Test
    fun shiftCmdOrCtrlTReopensLastClosedFileTab() = withEnglishLocale {
        runComposeUiTest {
            val settings = com.mdiwebma.writer.settings.WriterSettings(com.russhwolf.settings.MapSettings())
            val storage = com.mdiwebma.writer.document.InMemoryDocumentStorage()
            storage.writeFile("/docs/closed.md", "# Closed Doc")
            val tabManager = com.mdiwebma.writer.document.WriterTabManager(settings, storage, "# Main")
            setContent {
                WriterScreen(
                    writerSettings = settings,
                    documentStorage = storage,
                    tabManager = tabManager,
                )
            }
            waitForIdle()

            runOnIdle {
                val opened = tabManager.openFile("/docs/closed.md")!!
                tabManager.closeTab(opened.id)
            }
            waitForIdle()
            onNodeWithText("closed.md").assertDoesNotExist()

            onAllNodes(hasSetTextAction())[0].performKeyInput {
                withKeyDown(Key.CtrlLeft) {
                    withKeyDown(Key.ShiftLeft) {
                        pressKey(Key.T)
                    }
                }
            }
            waitForIdle()

            onNodeWithText("closed.md").assertIsDisplayed()
            assertEquals("/docs/closed.md", tabManager.activeTab.filePath)
        }
    }

    @Test
    fun boldSpaceBetweenBulletListsMovesCursor() = withEnglishLocale {
        runComposeUiTest {
            val state = createBookLineHyphenState()
            state.setMarkdown("- a\n\n- bbb")
            var lastLayout: androidx.compose.ui.text.TextLayoutResult? = null
            setContent {
                Column(modifier = Modifier.fillMaxSize()) {
                    com.denser.hyphen.ui.HyphenBasicTextEditor(
                        state = state,
                        onTextLayout = { lastLayout = it() },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            waitForIdle()

            val emptyLineOffset = "- a\n".length
            val editor = onNode(hasSetTextAction())
            editor.performClick()
            runOnIdle {
                state.textFieldState.edit { selection = TextRange(emptyLineOffset) }
                state.toggleStyle(MarkupStyle.Bold)
            }
            waitForIdle()
            val rectBefore = lastLayout!!.getCursorRect(emptyLineOffset)

            editor.performTextInput("   ")
            waitForIdle()
            val rectAfter = lastLayout!!.getCursorRect(emptyLineOffset + 3)

            assertEquals("- a\n   \n- bbb", state.text)
            assertEquals(TextRange(emptyLineOffset + 3), state.selection)
            assertTrue(rectAfter.left > rectBefore.left, "Expected cursor X to advance: before=$rectBefore after=$rectAfter")
        }
    }
}
