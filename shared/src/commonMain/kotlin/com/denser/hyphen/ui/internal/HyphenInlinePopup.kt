package com.denser.hyphen.ui.internal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/**
 * A shared popup component for all inline elements.
 * Handles boundary detection, auto-flipping, and margin offsets.
 */
@Composable
fun HyphenInlinePopup(
    onDismiss: () -> Unit = {},
    focusable: Boolean = false,
    content: @Composable () -> Unit
) {
    val popupPositionProvider = remember {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val screenPadding = 8
                val verticalGap = 4

                val maxX = (windowSize.width - popupContentSize.width - screenPadding).coerceAtLeast(screenPadding)
                var x = anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
                x = x.coerceIn(screenPadding, maxX)

                var y = anchorBounds.bottom + verticalGap
                if (y + popupContentSize.height > windowSize.height - screenPadding) {
                    val aboveY = anchorBounds.top - popupContentSize.height - verticalGap
                    val spaceBelow = windowSize.height - screenPadding - (anchorBounds.bottom + verticalGap)
                    val spaceAbove = anchorBounds.top - verticalGap - screenPadding
                    y = if (aboveY >= screenPadding || spaceAbove > spaceBelow) {
                        aboveY
                    } else {
                        windowSize.height - screenPadding - popupContentSize.height
                    }
                }

                val maxY = (windowSize.height - popupContentSize.height - screenPadding).coerceAtLeast(screenPadding)
                y = y.coerceIn(screenPadding, maxY)

                return IntOffset(x, y)
            }
        }
    }

    Popup(
        popupPositionProvider = popupPositionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = focusable,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        content()
    }
}
