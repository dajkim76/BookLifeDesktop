package com.denser.hyphen.model

/**
 * Represents a heading entry extracted from the editor outline.
 *
 * @property level Heading level from 1 (`H1`) to 6 (`H6`).
 * @property title Display text of the heading without Markdown `#` prefix.
 * @property offset Character offset of the heading start in the active document mode
 *   ([com.denser.hyphen.state.HyphenTextState.text] in rich mode, or Raw Markdown string in raw mode).
 */
data class HyphenHeadingItem(
    val level: Int,
    val title: String,
    val offset: Int
)
