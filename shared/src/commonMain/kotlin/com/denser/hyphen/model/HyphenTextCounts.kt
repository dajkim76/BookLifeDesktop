package com.denser.hyphen.model

/**
 * Text statistics for visible editor body content.
 *
 * @property lineCount Number of visible body lines (`0` when empty).
 * @property wordCount Number of whitespace-delimited words.
 * @property charCount Number of characters including spaces (excluding line breaks).
 * @property charCountWithoutSpaces Number of non-whitespace characters.
 */
data class HyphenTextCounts(
    val lineCount: Int = 0,
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val charCountWithoutSpaces: Int = 0,
)
