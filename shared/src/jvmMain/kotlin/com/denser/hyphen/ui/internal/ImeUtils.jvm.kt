package com.denser.hyphen.ui.internal

import java.awt.KeyboardFocusManager
import javax.swing.SwingUtilities

internal actual fun commitActiveImeComposition(onCommitted: () -> Unit) {
    val inputContext = runCatching {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner?.inputContext
    }.getOrNull()
    if (inputContext != null) {
        runCatching { inputContext.endComposition() }
    }
    onCommitted()
    if (inputContext != null && SwingUtilities.isEventDispatchThread()) {
        SwingUtilities.invokeLater {
            onCommitted()
        }
    }
}
