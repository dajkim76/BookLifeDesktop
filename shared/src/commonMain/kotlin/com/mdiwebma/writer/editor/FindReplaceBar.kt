package com.mdiwebma.writer.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denser.hyphen.state.HyphenTextState
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.*

internal fun findTextMatches(
    source: String,
    query: String,
    caseSensitive: Boolean
): List<TextRange> {
    if (query.isEmpty() || source.isEmpty()) return emptyList()
    val matches = mutableListOf<TextRange>()
    var index = 0
    while (index <= source.length - query.length) {
        val found = source.indexOf(query, startIndex = index, ignoreCase = !caseSensitive)
        if (found == -1) break
        matches.add(TextRange(found, found + query.length))
        index = found + query.length
    }
    return matches
}

@Composable
fun EditorFindReplaceBar(
    state: HyphenTextState,
    overlayState: HyphenEditorOverlayState,
    isRawMode: Boolean,
    rawTextFieldState: TextFieldState?,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val colorScheme = writerEditorColorScheme(isDark)

    var findQuery by overlayState.findQuery
    var replaceQuery by overlayState.replaceQuery
    var caseSensitive by overlayState.caseSensitive
    var activeMatchIndex by overlayState.activeMatchIndex
    var searchNavigationNonce by overlayState.searchNavigationNonce

    val currentSourceText = if (isRawMode && rawTextFieldState != null) {
        rawTextFieldState.text.toString()
    } else {
        state.text
    }
    val findMatches = remember(currentSourceText, findQuery, caseSensitive) {
        findTextMatches(currentSourceText, findQuery, caseSensitive)
    }
    val coercedIndex = if (findMatches.isEmpty()) -1 else activeMatchIndex.coerceIn(0, findMatches.lastIndex)

    MaterialTheme(colorScheme = colorScheme) {
        FindReplaceBar(
            findQuery = findQuery,
            onFindQueryChange = {
                findQuery = it
                activeMatchIndex = 0
                searchNavigationNonce++
            },
            replaceQuery = replaceQuery,
            onReplaceQueryChange = { replaceQuery = it },
            caseSensitive = caseSensitive,
            onToggleCaseSensitive = {
                caseSensitive = !caseSensitive
                activeMatchIndex = 0
                searchNavigationNonce++
            },
            matchCount = findMatches.size,
            activeMatchIndex = coercedIndex,
            onPrevMatch = {
                if (findMatches.isNotEmpty()) {
                    activeMatchIndex = (coercedIndex - 1 + findMatches.size) % findMatches.size
                    searchNavigationNonce++
                }
            },
            onNextMatch = {
                if (findMatches.isNotEmpty()) {
                    activeMatchIndex = (coercedIndex + 1) % findMatches.size
                    searchNavigationNonce++
                }
            },
            onReplaceOne = {
                if (coercedIndex in findMatches.indices) {
                    val target = findMatches[coercedIndex]
                    if (isRawMode && rawTextFieldState != null) {
                        rawTextFieldState.edit {
                            val safeStart = target.start.coerceIn(0, length)
                            val safeEnd = target.end.coerceIn(safeStart, length)
                            replace(safeStart, safeEnd, replaceQuery)
                            selection = TextRange(safeStart + replaceQuery.length)
                        }
                    } else {
                        state.replaceRange(target.start, target.end, replaceQuery)
                        overlayState.onMarkdownChange()
                    }
                    activeMatchIndex = coercedIndex
                    searchNavigationNonce++
                }
            },
            onSkipMatch = {
                if (findMatches.isNotEmpty()) {
                    activeMatchIndex = (coercedIndex + 1) % findMatches.size
                    searchNavigationNonce++
                }
            },
            onReplaceAll = {
                if (findMatches.isNotEmpty()) {
                    if (isRawMode && rawTextFieldState != null) {
                        rawTextFieldState.edit {
                            for (range in findMatches.sortedByDescending { it.start }) {
                                val safeStart = range.start.coerceIn(0, length)
                                val safeEnd = range.end.coerceIn(safeStart, length)
                                replace(safeStart, safeEnd, replaceQuery)
                            }
                        }
                    } else {
                        state.replaceAll(findMatches, replaceQuery)
                        overlayState.onMarkdownChange()
                    }
                    activeMatchIndex = 0
                }
            },
            onClose = {
                overlayState.isFindReplaceVisible = false
                state.clearSearchHighlights()
            },
            modifier = modifier,
            findFocusRequester = overlayState.findFocusRequester
        )
    }
}

@Composable
fun FindReplaceBar(
    findQuery: String,
    onFindQueryChange: (String) -> Unit,
    replaceQuery: String,
    onReplaceQueryChange: (String) -> Unit,
    caseSensitive: Boolean,
    onToggleCaseSensitive: () -> Unit,
    matchCount: Int,
    activeMatchIndex: Int,
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onReplaceOne: () -> Unit,
    onSkipMatch: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    findFocusRequester: FocusRequester = remember { FocusRequester() }
) {
    LaunchedEffect(Unit) {
        try {
            findFocusRequester.requestFocus()
        } catch (_: Exception) {
        }
    }

    val hasMatches = matchCount > 0
    val countLabel = when {
        findQuery.isEmpty() -> ""
        matchCount == 0 -> "0/0"
        else -> "${activeMatchIndex + 1}/$matchCount"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    onClose()
                    true
                } else {
                    false
                }
            },
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Row 1: Find input + Case sensitive + Count + Prev / Next + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CompactInputField(
                        value = findQuery,
                        onValueChange = onFindQueryChange,
                        placeholder = stringResource(Res.string.find_hint),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(findFocusRequester)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown &&
                                    (event.key == Key.Enter || event.key == Key.NumPadEnter)
                                ) {
                                    if (event.isShiftPressed) onPrevMatch() else onNextMatch()
                                    true
                                } else {
                                    false
                                }
                            }
                    )

                    // Case-sensitive toggle ("Aa")
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (caseSensitive) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (caseSensitive) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = RoundedCornerShape(6.dp)
                            )
                            .focusProperties { canFocus = false }
                            .clickable(onClick = onToggleCaseSensitive),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Aa",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (caseSensitive) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    if (countLabel.isNotEmpty()) {
                        Text(
                            text = countLabel,
                            fontSize = 12.sp,
                            color = if (hasMatches) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    IconButton(
                        onClick = onPrevMatch,
                        enabled = hasMatches,
                        modifier = Modifier
                            .size(30.dp)
                            .focusProperties { canFocus = false }
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.fmt_arrow_up),
                            contentDescription = stringResource(Res.string.find_previous),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .alpha(if (hasMatches) 1f else 0.35f)
                        )
                    }

                    IconButton(
                        onClick = onNextMatch,
                        enabled = hasMatches,
                        modifier = Modifier
                            .size(30.dp)
                            .focusProperties { canFocus = false }
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.fmt_arrow_down),
                            contentDescription = stringResource(Res.string.find_next),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .alpha(if (hasMatches) 1f else 0.35f)
                        )
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(30.dp)
                            .focusProperties { canFocus = false }
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.fmt_close),
                            contentDescription = stringResource(Res.string.close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Row 2: Replace input + Replace / Skip / All
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CompactInputField(
                        value = replaceQuery,
                        onValueChange = onReplaceQueryChange,
                        placeholder = stringResource(Res.string.replace_hint),
                        modifier = Modifier.weight(1f)
                    )

                    CompactActionButton(
                        text = stringResource(Res.string.replace_one),
                        enabled = hasMatches,
                        onClick = onReplaceOne
                    )

                    CompactActionButton(
                        text = stringResource(Res.string.skip),
                        enabled = hasMatches,
                        onClick = onSkipMatch
                    )

                    CompactActionButton(
                        text = stringResource(Res.string.replace_all),
                        enabled = hasMatches,
                        onClick = onReplaceAll
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun CompactInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val textFieldState = rememberTextFieldState(initialText = value)
    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)

    LaunchedEffect(value) {
        if (textFieldState.text.toString() != value) {
            textFieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { current ->
            if (current != latestValue) {
                latestOnValueChange(current)
            }
        }
    }

    Box(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.background)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (textFieldState.text.isEmpty()) {
            Text(
                text = placeholder,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 1
            )
        }
        BasicTextField(
            state = textFieldState,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = TextStyle(
                fontSize = 13.sp,
                color = textColor
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CompactActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
        modifier = Modifier
            .height(30.dp)
            .focusProperties { canFocus = false }
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}
