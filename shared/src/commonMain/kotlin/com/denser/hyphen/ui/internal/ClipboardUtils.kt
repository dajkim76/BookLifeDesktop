package com.denser.hyphen.ui.internal

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.Clipboard
import com.denser.hyphen.state.HyphenTextState

@Composable
internal expect fun rememberMarkdownClipboard(
    state: HyphenTextState,
    clipboardLabel: String,
): Clipboard
