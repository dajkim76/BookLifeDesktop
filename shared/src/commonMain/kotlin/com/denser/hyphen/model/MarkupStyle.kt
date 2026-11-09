package com.denser.hyphen.model

/**
 * Discriminated union of all formatting styles supported by the Hyphen editor.
 *
 * Styles are divided into two categories:
 *
 * **Inline & Heading styles** apply to text and are represented as [MarkupStyleRange] spans.
 * They can be toggled via [com.denser.hyphen.state.HyphenTextState.toggleStyle]. Headings
 * automatically expand their spans to cover the entire line they sit on, keeping their Markdown
 * syntax hidden from the raw text state.
 *
 * | Style | Markdown syntax | Visual effect |
 * |---|---|---|
 * | [Bold] | `**text**` | Heavy font weight |
 * | [Italic] | `*text*` or `_text_` | Oblique font style |
 * | [Underline] | `__text__` | Underline decoration |
 * | [Strikethrough] | `~~text~~` | Line-through decoration |
 * | [InlineCode] | `` `text` `` | Monospace, highlighted background |
 * | [Highlight] | `==text==` | Coloured background highlight |
 * | [H1]..[H6] | `# text` to `###### text` | Scaled, bold headings (line-spanning) |
 * | [Link] | `[text](url)` | Interactive hyperlink with custom URL |
 * | [Mention] | `[display](scheme:id)` | Interactive mention of an entity (e.g., user, tag) |
 *
 * **Block styles** apply to entire lines and are represented as line-prefix characters
 * inserted directly into [com.denser.hyphen.state.HyphenTextState.text] by [com.denser.hyphen.state.BlockStyleManager]. Smart Enter
 * continues or exits the block automatically.
 *
 * | Style | Markdown prefix | Behaviour |
 * |---|---|---|
 * | [BulletList] | `- `, `* `, or `• ` | Unordered list item |
 * | [OrderedList] | `1. `, `2. `, etc. | Auto-numbered ordered list |
 * | [Blockquote] | `> ` or `┃ ` | Indented quotation block |
 * | [CheckboxUnchecked] | `- [ ] ` or `* [ ] ` | Unchecked task list item |
 * | [CheckboxChecked] | `- [x] ` or `* [X] ` | Checked task list item |
 */
sealed interface MarkupStyle {

    /** Bold text. Serialized as `**text**`. */
    data object Bold : MarkupStyle

    /** Italic text. Serialized as `*text*` or `_text_`. */
    data object Italic : MarkupStyle

    /** Underlined text. Serialized as `__text__`. */
    data object Underline : MarkupStyle

    /** Struck-through text. Serialized as `~~text~~`. */
    data object Strikethrough : MarkupStyle

    /** Inline code fragment. Serialized as `` `text` ``. */
    data object InlineCode : MarkupStyle

    /** Highlighted text. Serialized as `==text==`. */
    data object Highlight : MarkupStyle

    /** Superscript text. Serialized as `^text^`. */
    data object Superscript : MarkupStyle

    /** Subscript text. Serialized as `~text~`. */
    data object Subscript : MarkupStyle

    /**
     * Unordered (bullet) list item. Represented by a `- `, `* `, or `• ` prefix on the line.
     *
     * Pressing Enter inside a bullet item inserts a new `- ` prefix on the next line.
     * Pressing Enter on an empty bullet item removes the prefix and exits the list.
     */
    data object BulletList : MarkupStyle

    /**
     * Ordered (numbered) list item. Represented by an auto-incrementing `N. ` prefix.
     *
     * Numbers are recalculated across the entire document whenever an ordered list is
     * modified. Pressing Enter inside an item inserts the next number; pressing Enter on
     * an empty item exits the list.
     */
    data object OrderedList : MarkupStyle

    /**
     * Block quotation. Represented by a `> ` or `┃ ` prefix on the line.
     *
     * Pressing Enter inside a blockquote continues it with another `> ` or `┃ ` prefix.
     * Pressing Enter on an empty prefix line exits the blockquote.
     */
    open class Blockquote(open val level: Int = 1) : MarkupStyle {
        fun copy(level: Int = this.level): Blockquote = Blockquote(level)

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Blockquote) return false
            return level == other.level
        }

        override fun hashCode(): Int = level.hashCode()

        override fun toString(): String = "Blockquote(level=$level)"

        companion object : Blockquote(1)
    }

    /**
     * Unchecked task list item. Represented by a `- [ ] ` or `* [ ] ` prefix on the line.
     */
    data object CheckboxUnchecked : MarkupStyle

    /**
     * Checked task list item. Represented by a `- [x] ` or `* [X] ` prefix on the line.
     */
    data object CheckboxChecked : MarkupStyle

    /** Heading level 1. Spans the entire line. Serialized as `# text`. */
    data object H1 : MarkupStyle

    /** Heading level 2. Spans the entire line. Serialized as `## text`. */
    data object H2 : MarkupStyle

    /** Heading level 3. Spans the entire line. Serialized as `### text`. */
    data object H3 : MarkupStyle

    /** Heading level 4. Spans the entire line. Serialized as `#### text`. */
    data object H4 : MarkupStyle

    /** Heading level 5. Spans the entire line. Serialized as `##### text`. */
    data object H5 : MarkupStyle

    /** Heading level 6. Spans the entire line. Serialized as `###### text`. */
    data object H6 : MarkupStyle

    /** Link with an external URL. Serialized as `[text](url)`. */
    data class Link(val url: String) : MarkupStyle

    /**
     * Mention of an entity (user, tag, etc.).
     * Serialized as `[display](scheme:id)`.
     *
     * @property id The unique identifier for the entity.
     * @property display The text shown in the editor.
     * @property scheme The URI scheme identifying the entity type (e.g., "mention", "tag").
     */
    data class Mention(val id: String, val display: String, val scheme: String = "mention") : MarkupStyle

    /**
     * Custom colored and styled text. Serialized as `--{colorCode}text--`.
     *
     * @property colorCode Character code indicating the color/style definition (e.g. 'r', 'g', 'b').
     */
    data class CustomColor(val colorCode: Char) : MarkupStyle

    /**
     * Inline or block image. Serialized as `![alt](url)` or `![alt|width](url)` or `![alt|widthxheight](url)`.
     *
     * @property url The URL or URI of the image.
     * @property alt The alternative description text of the image.
     * @property width Optional explicit width in dp.
     * @property height Optional explicit height in dp.
     */
    data class Image(
        val url: String,
        val alt: String = "",
        val width: Int? = null,
        val height: Int? = null,
    ) : MarkupStyle {
        val heightKey: String
            get() = "$url|w=$width|h=$height"
    }

    /**
     * Markdown table block. Holds structured [TableData] and is serialized verbatim with table delimiters.
     *
     * @property data The structured table data containing headers and rows.
     */
    data class Table(val data: TableData = TableData()) : MarkupStyle

    /**
     * Fenced code block. Holds programming language and code content.
     * Serialized verbatim with code fence delimiters (``` or ~~~).
     *
     * @property language The programming language identifier (e.g. "kotlin", "json").
     * @property content The raw code contents inside the block.
     * @property fence The fence string used (e.g. "```" or "~~~").
     */
    data class CodeBlock(
        val language: String = "",
        val content: String = "",
        val fence: String = "```"
    ) : MarkupStyle {
        fun toMarkdown(): String = buildString {
            append(fence)
            if (language.isNotEmpty()) append(language)
            append("\n")
            append(content)
            if (!content.endsWith("\n")) append("\n")
            append(fence)
        }
    }

    /**
     * Horizontal rule divider line. Serialized verbatim with delimiter (e.g. `---`, `***`, `___`).
     *
     * @property raw The raw delimiter string representing the rule. Defaults to "---".
     */
    data class HorizontalRule(val raw: String = "---") : MarkupStyle

    /**
     * Opaque passthrough region for unsupported Markdown constructs.
     * Serialized verbatim without delimiter modifications.
     *
     * @property rawMarkdown The raw Markdown string to emit verbatim during serialization.
     */
    data class Passthrough(val rawMarkdown: String) : MarkupStyle

    /**
     * Backslash-escaped ASCII punctuation character (e.g. `\*`, `\#`, `\\`).
     * Renders as normal text in the editor/viewer and serializes back to its escaped form.
     *
     * @property raw The raw escape sequence (e.g. "\\*", "\\#", "\\\\").
     */
    data class Escape(val raw: String) : MarkupStyle
}