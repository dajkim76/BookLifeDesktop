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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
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
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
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
                WriterScreen()
            }
            waitForIdle()

            onNodeWithText("Writer").assertIsDisplayed()
            val outlineButton = onNode(
                hasContentDescription("Outline") and hasAnySibling(hasText("Writer"))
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
}
