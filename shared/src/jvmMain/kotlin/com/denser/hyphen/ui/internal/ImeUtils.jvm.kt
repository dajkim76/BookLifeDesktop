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
)

@Composable
internal actual fun OrphanNavigationKeyEffect(enabled: Boolean) {
    DisposableEffect(enabled) {
        if (!enabled) {
            return@DisposableEffect onDispose {}
        }
        val sawKeyDown = HashSet<Int>()
        var hadRecentImeCommit = false
        var isDispatchingSynthetic = false
        val blockedMask = InputEvent.CTRL_DOWN_MASK or InputEvent.META_DOWN_MASK or InputEvent.ALT_DOWN_MASK

        val listener = AWTEventListener { event ->
            if (isDispatchingSynthetic) return@AWTEventListener
            when (event) {
                is InputMethodEvent -> {
                    if (event.id == InputMethodEvent.INPUT_METHOD_TEXT_CHANGED && event.committedCharacterCount > 0) {
                        hadRecentImeCommit = true
                    }
                }
                is KeyEvent -> {
                    val code = event.keyCode
                    when (event.id) {
                        KeyEvent.KEY_PRESSED -> {
                            hadRecentImeCommit = false
                            if (code in IME_ORPHAN_NAV_KEY_CODES) {
                                sawKeyDown.add(code)
                            }
                        }
                        KeyEvent.KEY_RELEASED -> {
                            if (code !in IME_ORPHAN_NAV_KEY_CODES) return@AWTEventListener
                            if (sawKeyDown.remove(code)) return@AWTEventListener
                            if (!hadRecentImeCommit) return@AWTEventListener
                            if ((event.modifiersEx and blockedMask) != 0) return@AWTEventListener
                            hadRecentImeCommit = false
                            val target = event.component ?: return@AWTEventListener
                            val modifiers = event.modifiersEx
                            val location = event.keyLocation
                            SwingUtilities.invokeLater {
                                if (!target.isDisplayable) return@invokeLater
                                isDispatchingSynthetic = true
                                try {
                                    val now = System.currentTimeMillis()
                                    target.dispatchEvent(
                                        KeyEvent(
                                            target,
                                            KeyEvent.KEY_PRESSED,
                                            now,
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
                                            now,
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
        runCatching {
            Toolkit.getDefaultToolkit().addAWTEventListener(
                listener,
                AWTEvent.KEY_EVENT_MASK or AWTEvent.INPUT_METHOD_EVENT_MASK,
            )
        }
        onDispose {
            runCatching {
                Toolkit.getDefaultToolkit().removeAWTEventListener(listener)
            }
        }
    }
}
