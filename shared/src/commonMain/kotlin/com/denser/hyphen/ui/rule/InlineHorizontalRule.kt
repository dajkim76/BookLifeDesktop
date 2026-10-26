package com.denser.hyphen.ui.rule

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.state.SpanManager

@Composable
internal fun InlineHorizontalRule(
    span: MarkupStyleRange,
    state: HyphenTextState,
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val currentSpan = rememberUpdatedState(span)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val isTopHalf = offset.y < size.height / 2f
                    val targetSpan = state.spans.find { it == currentSpan.value }
                        ?: state.spans.find { it.style is MarkupStyle.HorizontalRule && (it.start == currentSpan.value.start || it.end == currentSpan.value.end) }
                        ?: currentSpan.value

                    state.textFieldState.edit {
                        val text = asCharSequence()
                        var newCursor: Int
                        if (isTopHalf) {
                            if (targetSpan.start > 0 && text[targetSpan.start - 1] == '\n') {
                                newCursor = targetSpan.start - 1
                            } else {
                                replace(targetSpan.start, targetSpan.start, "\n")
                                newCursor = targetSpan.start
                                val shifted = SpanManager.shiftSpans(state.spans, targetSpan.start, 1)
                                state.replaceSpans(shifted)
                            }
                        } else {
                            if (targetSpan.end < text.length && text[targetSpan.end] == '\n') {
                                newCursor = targetSpan.end + 1
                            } else {
                                replace(targetSpan.end, targetSpan.end, "\n")
                                newCursor = targetSpan.end + 1
                                val shifted = SpanManager.shiftSpans(state.spans, targetSpan.end, 1)
                                state.replaceSpans(shifted)
                            }
                        }

                        selection = TextRange(newCursor.coerceIn(0, length))
                    }
                    state.requestFocus()
                    keyboardController?.show()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        HorizontalDivider(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            thickness = 2.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}
