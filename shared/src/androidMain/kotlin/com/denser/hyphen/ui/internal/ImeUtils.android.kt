package com.denser.hyphen.ui.internal

internal actual fun commitActiveImeComposition(onCommitted: () -> Unit) {
    onCommitted()
}
