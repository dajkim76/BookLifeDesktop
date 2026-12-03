package com.denser.hyphen.ui.code

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.LocalHyphenReadOnly
import com.denser.hyphen.ui.style.HyphenStyleConfig
import org.jetbrains.compose.resources.stringResource
import writer.shared.generated.resources.Res
import writer.shared.generated.resources.hyphen_code_copy
import writer.shared.generated.resources.hyphen_code_edit
import writer.shared.generated.resources.hyphen_empty_code_block

@Composable
internal fun InlineCodeBlock(
    span: MarkupStyleRange,
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig = HyphenStyleConfig(),
    textStyle: TextStyle = TextStyle.Default,
    modifier: Modifier = Modifier,
) {
    val isReadOnly = LocalHyphenReadOnly.current
    val currentSpan = androidx.compose.runtime.rememberUpdatedState(span)
    val style = span.style as? MarkupStyle.CodeBlock ?: return
    val currentHeight = state.getCodeBlockHeight(style)
    val clipboardManager = LocalClipboardManager.current
    val density = LocalDensity.current

    val isDark = isSystemInDarkTheme()
    val emptyCodeBlockLabel = stringResource(Res.string.hyphen_empty_code_block)
    val highlightedContent = remember(style.content, style.language, isDark, emptyCodeBlockLabel) {
        if (style.content.isEmpty()) {
            AnnotatedString(emptyCodeBlockLabel)
        } else {
            SyntaxHighlighter.highlight(style.content, style.language, isDark)
        }
    }

    val resolvedFontSize = if (styleConfig.codeBlockFontSize.isSpecified) styleConfig.codeBlockFontSize else 11.sp
    val resolvedFontFamily = styleConfig.codeBlockFontFamily ?: FontFamily.Monospace
    val codeTextStyle = remember(resolvedFontSize, resolvedFontFamily) {
        TextStyle(
            fontFamily = resolvedFontFamily,
            fontSize = resolvedFontSize,
            lineHeight = (resolvedFontSize.value * (17f / 11f)).sp,
            fontWeight = FontWeight.Normal
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(currentHeight.dp)
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .onSizeChanged { size ->
                    val actualDp = with(density) { size.height.toDp().value } + 8f
                    if (actualDp > 0f) {
                        state.updateCodeBlockHeight(style, actualDp)
                    }
                }
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
        ) {
            // Header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = style.language.ifEmpty { "plaintext" }.uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Copy button
                    Text(
                        text = stringResource(Res.string.hyphen_code_copy),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable {
                                clipboardManager.setText(AnnotatedString(style.content))
                            }
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )

                    // Edit button (only in editor mode)
                    if (!isReadOnly) {
                        Text(
                            text = stringResource(Res.string.hyphen_code_edit),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable {
                                    state.activeCodeBlockForEditing = currentSpan.value
                                }
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            // Code content body
            val hScrollState = rememberScrollState()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(hScrollState)
                    .then(
                        if (!isReadOnly) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { state.activeCodeBlockForEditing = currentSpan.value }
                        } else Modifier
                    )
                    .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Text(
                    text = highlightedContent,
                    style = codeTextStyle,
                    softWrap = false,
                    color = if (style.content.isEmpty()) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }
    }
}
