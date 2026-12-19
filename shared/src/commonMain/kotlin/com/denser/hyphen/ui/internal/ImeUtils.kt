package com.denser.hyphen.ui.internal

/**
 * Finishes any active OS IME composition before running [onCommitted].
 * On JVM/macOS desktop, calling `endComposition()` may enqueue a deferred
 * `InputMethodEvent` on the EDT that resets the caret after a synchronous key
 * handler, so [onCommitted] is also re-applied on the next EDT turn.
 */
internal expect fun commitActiveImeComposition(onCommitted: () -> Unit)
