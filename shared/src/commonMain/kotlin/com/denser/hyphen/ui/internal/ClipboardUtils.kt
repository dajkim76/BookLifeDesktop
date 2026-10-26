package com.denser.hyphen.ui.internal

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import com.denser.hyphen.state.HyphenTextState

@Composable
internal fun rememberMarkdownClipboard(
    state: HyphenTextState,
    clipboardLabel: String,
): Clipboard {
    return LocalClipboard.current
}
