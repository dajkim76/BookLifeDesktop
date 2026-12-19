package com.denser.hyphen.ui.image

import androidx.compose.runtime.Composable

@Composable
internal expect fun rememberPlatformImageAttacher(
    getTarget: () -> HyphenImageTarget?,
    onAttached: (fileName: String, urlPrefix: String) -> Unit,
): (() -> Unit)?
