package com.denser.hyphen.ui.internal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import java.awt.AWTEvent
import java.awt.Toolkit
import java.awt.event.AWTEventListener
import java.awt.event.InputEvent
import java.awt.event.InputMethodEvent
import java.awt.event.KeyEvent
import javax.swing.SwingUtilities

private val IME_ORPHAN_NAV_KEY_CODES = setOf(
    KeyEvent.VK_HOME,
    KeyEvent.VK_END,
    KeyEvent.VK_LEFT,
    KeyEvent.VK_RIGHT,
    KeyEvent.VK_UP,
    KeyEvent.VK_DOWN,
    KeyEvent.VK_PAGE_UP,
    KeyEvent.VK_PAGE_DOWN,
    KeyEvent.VK_DELETE,
)

private const val IME_COMMIT_WINDOW_MS = 2_000L

private val IS_MAC_OS: Boolean by lazy {
    System.getProperty("os.name").orEmpty().lowercase().contains("mac")
}

private object GlobalOrphanNavigationKeyDispatcher {
    private val lock = Any()
    private var refCount = 0
    private val sawKeyDown = HashSet<Int>()
    private var lastImeCommitTimeMs = 0L
    private var isDispatchingSynthetic = false
    private val blockedMask = InputEvent.CTRL_DOWN_MASK or InputEvent.META_DOWN_MASK or InputEvent.ALT_DOWN_MASK

    private val listener = AWTEventListener { event ->
        if (isDispatchingSynthetic) return@AWTEventListener
        when (event) {
            is InputMethodEvent -> {
                if (event.id == InputMethodEvent.INPUT_METHOD_TEXT_CHANGED && event.committedCharacterCount > 0) {
                    lastImeCommitTimeMs = System.currentTimeMillis()
                }
            }
            is KeyEvent -> {
                val code = event.keyCode
                when (event.id) {
                    KeyEvent.KEY_PRESSED -> {
                        lastImeCommitTimeMs = 0L
                        if (code in IME_ORPHAN_NAV_KEY_CODES) {
                            sawKeyDown.add(code)
                        }
                    }
                    KeyEvent.KEY_RELEASED -> {
                        if (code !in IME_ORPHAN_NAV_KEY_CODES) return@AWTEventListener
                        if (sawKeyDown.remove(code)) return@AWTEventListener
                        val commitAt = lastImeCommitTimeMs
                        if (commitAt == 0L) return@AWTEventListener
                        val now = System.currentTimeMillis()
                        if (now - commitAt > IME_COMMIT_WINDOW_MS) {
                            lastImeCommitTimeMs = 0L
                            return@AWTEventListener
                        }
                        if ((event.modifiersEx and blockedMask) != 0) return@AWTEventListener
                        lastImeCommitTimeMs = 0L
                        val target = event.component ?: return@AWTEventListener
                        val modifiers = event.modifiersEx
                        val location = event.keyLocation
                        SwingUtilities.invokeLater {
                            if (!target.isDisplayable) return@invokeLater
                            isDispatchingSynthetic = true
                            try {
                                val dispatchTime = System.currentTimeMillis()
                                target.dispatchEvent(
                                    KeyEvent(
                                        target,
                                        KeyEvent.KEY_PRESSED,
                                        dispatchTime,
                                        modifiers,
                                        code,
                                        KeyEvent.CHAR_UNDEFINED,
                                        location,
                                    ),
                                )
                                target.dispatchEvent(
                                    KeyEvent(
                                        target,
                                        KeyEvent.KEY_RELEASED,
                                        dispatchTime,
                                        modifiers,
                                        code,
                                        KeyEvent.CHAR_UNDEFINED,
                                        location,
                                    ),
                                )
                            } finally {
                                isDispatchingSynthetic = false
                            }
                        }
                    }
                }
            }
        }
    }

    fun acquire() {
        synchronized(lock) {
            if (refCount == 0) {
                sawKeyDown.clear()
                lastImeCommitTimeMs = 0L
                runCatching {
                    Toolkit.getDefaultToolkit().addAWTEventListener(
                        listener,
                        AWTEvent.KEY_EVENT_MASK or AWTEvent.INPUT_METHOD_EVENT_MASK,
                    )
                }
            }
            refCount++
        }
    }

    fun release() {
        synchronized(lock) {
            if (refCount <= 0) return
            refCount--
            if (refCount == 0) {
                sawKeyDown.clear()
                lastImeCommitTimeMs = 0L
                runCatching {
                    Toolkit.getDefaultToolkit().removeAWTEventListener(listener)
                }
            }
        }
    }
}

@Composable
actual fun OrphanNavigationKeyEffect(enabled: Boolean) {
    DisposableEffect(enabled) {
        if (!enabled || !IS_MAC_OS) {
            return@DisposableEffect onDispose {}
        }
        GlobalOrphanNavigationKeyDispatcher.acquire()
        onDispose {
            GlobalOrphanNavigationKeyDispatcher.release()
        }
    }
}
