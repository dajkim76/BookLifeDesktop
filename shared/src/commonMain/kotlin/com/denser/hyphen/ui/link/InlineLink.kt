package com.denser.hyphen.ui.link

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextRange
import com.denser.hyphen.markdown.MarkdownConstants
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.LocalHyphenReadOnly
import com.denser.hyphen.ui.internal.HyphenPointerSurface


@Composable
internal fun InlineLink(
    span: MarkupStyleRange,
    state: HyphenTextState,
    linkConfig: HyphenLinkConfig,
) {
    val isReadOnly = LocalHyphenReadOnly.current
    val linkStyle = span.style as? MarkupStyle.Link ?: return
    val uriHandler = LocalUriHandler.current

    var showMenu by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(Offset.Zero) }

    var spanForDialog by remember { mutableStateOf<MarkupStyleRange?>(null) }

    val openUrl: () -> Unit = {
        val rawUrl = MarkdownConstants.cleanDestinationUrl(linkStyle.url)
        if (rawUrl.isNotBlank()) {
            try {
                if (linkConfig.onFollowLink != null) {
                    linkConfig.onFollowLink.invoke(rawUrl)
                } else {
                    val normalizedUrl = if (rawUrl.matches(Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:.*"))) {
                        rawUrl
                    } else {
                        "https://$rawUrl"
                    }
                    uriHandler.openUri(normalizedUrl)
                }
            } catch (_: Throwable) {
                // Catch ActivityNotFoundException wrapped in IllegalArgumentException, or any other launch failure
            }
        }
    }

    val requestEdit: (MarkupStyleRange) -> Unit = { target ->
        if (linkConfig.dialogContent != null) {
            spanForDialog = target
        } else {
            state.activeLinkForEditing = target
        }
    }

    HyphenPointerSurface(
        span = span,
        onHoverChanged = { },
        onClick = { isCtrl, isRight, offset ->
            when {
                isRight -> {
                    if (isReadOnly) {
                        false
                    } else {
                        val targetPos = span.start.coerceIn(0, state.textFieldState.text.length)
                        state.textFieldState.edit {
                            selection = TextRange(targetPos)
                        }
                        menuOffset = offset
                        showMenu = true
                        true
                    }
                }

                isCtrl -> {
                    openUrl()
                    true
                }

                else -> {
                    if (isReadOnly || linkConfig.openOnTap) {
                        openUrl()
                        true
                    } else {
                        false
                    }
                }
            }
        },
    ) {
        if (showMenu) {
            if (linkConfig.dropdownContent != null) {
                linkConfig.dropdownContent.invoke(
                    span,
                    menuOffset,
                    { showMenu = false },
                    { target ->
                        showMenu = false
                        requestEdit(target)
                    },
                )
            } else {
                LinkDropdown(
                    span = span,
                    menuOffset = menuOffset,
                    onDismiss = { showMenu = false },
                    onFollowLink = {
                        showMenu = false
                        openUrl()
                    },
                    onEditLink = { target ->
                        showMenu = false
                        requestEdit(target)
                    },
                )
            }
        }

        val dialogSpan = spanForDialog
        if (dialogSpan != null && linkConfig.dialogContent != null) {
            linkConfig.dialogContent.invoke(
                dialogSpan,
                { spanForDialog = null },
                { newText, newUrl ->
                    state.updateLink(dialogSpan, newText, newUrl)
                    spanForDialog = null
                },
            )
        }
    }
}

