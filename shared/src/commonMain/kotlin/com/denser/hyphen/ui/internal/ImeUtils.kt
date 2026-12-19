package com.denser.hyphen.ui.internal

import androidx.compose.runtime.Composable

/**
 * On macOS, Korean IME consumes `KEY_PRESSED` for navigation keys (Home, End, Left, Right,
 * Up, Down, PageUp, PageDown) when committing an active composition and only delivers
 * `KEY_RELEASED` at the AWT level (which Compose drops).
 * This effect detects such orphan `KEY_RELEASED` events right after an IME commit and
 * replays a synthetic `KEY_PRESSED`/`KEY_RELEASED` pair so a single keypress both commits
 * the composition and performs the navigation.
 */
@Composable
internal expect fun OrphanNavigationKeyEffect(enabled: Boolean)
