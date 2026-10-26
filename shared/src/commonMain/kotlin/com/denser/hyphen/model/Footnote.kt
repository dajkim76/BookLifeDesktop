package com.denser.hyphen.model

import androidx.compose.runtime.Immutable

/**
 * Represents a footnote definition extracted from Markdown (e.g. `[^1]: Footnote content`).
 *
 * @property id The raw identifier from Markdown (e.g. "1", "note").
 * @property label The display label/number assigned based on reference order (e.g. "1", "2").
 * @property content The description text of the footnote.
 */
@Immutable
data class FootnoteDefinition(
    val id: String,
    val label: String,
    val content: String,
)

/**
 * Result of parsing footnotes from raw Markdown.
 *
 * @property bodyMarkdown Markdown text with footnote definition blocks removed.
 * @property footnotes List of footnote definitions in order of appearance in the body.
 * @property labelMap Map from raw footnote id to display label.
 */
@Immutable
data class FootnoteParseResult(
    val bodyMarkdown: String,
    val footnotes: List<FootnoteDefinition>,
    val labelMap: Map<String, String>,
)
