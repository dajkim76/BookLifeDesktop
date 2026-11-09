package com.denser.hyphen.markdown

object MarkdownConstants {
    // **text**
    val BOLD_REGEX = Regex("""\*\*(?!\s)((?:(?!\n[ \t\u00A0]*\n)[^\*]|\*(?!\*))+?)(?<!\s)\*\*""")

    // *text*
    val ITALIC_ASTERISK_REGEX = Regex("""(?<!\*)\*(?!\s)((?:(?!\n[ \t\u00A0]*\n)[^\*])+?)(?<![\s\*])\*(?!\*)""")

    // _text_
    val ITALIC_UNDERSCORE_REGEX = Regex("""(?<![\w_])_(?!\s)((?:(?!\n[ \t\u00A0]*\n)[^_])+?)(?<![\s_])_(?![\w_])""")

    // ~~text~~
    val STRIKETHROUGH_REGEX = Regex("""~~(?!\s)((?:(?!\n[ \t\u00A0]*\n)[^~]|~(?!~))+?)(?<!\s)~~""")

    // ~text~
    val SUBSCRIPT_REGEX = Regex("""(?<!~)~(?![\s~])((?:(?!\n[ \t\u00A0]*\n)[^~])+?)(?<![\s~])~(?!~)""")

    // ^text^
    val SUPERSCRIPT_REGEX = Regex("""(?<![\[\^])\^(?![\s\^])((?:(?!\n[ \t\u00A0]*\n)[^\^])+?)(?<![\[\s\^])\^(?!\^)""")

    // __text__
    val UNDERLINE_REGEX = Regex("""(?<![\w_])__(?!\s)((?:(?!\n[ \t\u00A0]*\n)[^_]|_(?!_))+?)(?<![\s_])__(?![\w_])""")

    // `text` or `` `text` ``
    val INLINE_CODE_REGEX = Regex("""(`+)((?:(?!\n[ \t\u00A0]*\n).)+?)\1""")

    // ==text==
    val HIGHLIGHT_REGEX = Regex("""==(?!\s)((?:(?!\n[ \t\u00A0]*\n)[^=]|=(?!=))+?)(?<!\s)==""")

    // --rtext-- (custom color / style)
    val CUSTOM_COLOR_REGEX = Regex("""(?<!-)--([a-zA-Z0-9])((?:(?!\n[ \t\u00A0]*\n)(?:[^-]|-(?!-)))+?)(?<!-)--(?=--[a-zA-Z0-9]|(?!-))""")


    // [text](url)
    val LINK_REGEX = Regex("\\[(.+?)\\]\\((.+?)\\)")

    // <scheme:path> CommonMark Autolink URI
    val AUTOLINK_URI_REGEX = Regex("""<([a-zA-Z][a-zA-Z0-9+.-]{1,31}:[^\s<>]*)>""")
    val AUTOLINK_URI_CONTENT_REGEX = Regex("""^[a-zA-Z][a-zA-Z0-9+.-]{1,31}:[^\s<>]*$""")

    // <email@domain> CommonMark Autolink Email
    val AUTOLINK_EMAIL_REGEX = Regex("""<([a-zA-Z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(?:\.[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)*)>""")
    val AUTOLINK_EMAIL_CONTENT_REGEX = Regex("""^[a-zA-Z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(?:\.[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)*$""")

    // [display](scheme:id)
    const val MENTION_REGEX_TEMPLATE = """\[(.+?)\]\((%s):(.+?)\)"""

    // -, *, +, •, ●, ○, or ■ at line start (with optional leading indentation)
    val BULLET_LIST_REGEX = Regex(
        pattern = """^[ \t\u00A0]*[\-*+•●○■][ \u00A0](.*?)$""",
        option = RegexOption.MULTILINE
    )

    // 1. at line start (with optional leading indentation)
    val ORDERED_LIST_REGEX = Regex(
        pattern = """^[ \t\u00A0]*\d+\.[ \u00A0](.*?)$""",
        option = RegexOption.MULTILINE
    )

    // > or >> or >>> at line start (up to 3 levels)
    val BLOCKQUOTE_REGEX = Regex(
        pattern = """^[ \t\u00A0]*((?:>[ \u00A0]?){1,3})[ \u00A0]?(.*?)$""",
        option = RegexOption.MULTILINE
    )

    // - [ ], * [ ], or + [ ] at line start (with optional leading indentation)
    val CHECKBOX_UNCHECKED_REGEX = Regex(
        pattern = """^[ \t\u00A0]*[\-*+][ \u00A0]\[\s\][ \u00A0](.*?)$""",
        option = RegexOption.MULTILINE
    )

    // - [x], * [X], or + [x] at line start (with optional leading indentation)
    val CHECKBOX_CHECKED_REGEX = Regex(
        pattern = """^[ \t\u00A0]*[\-*+][ \u00A0]\[[xX]\][ \u00A0](.*?)$""",
        option = RegexOption.MULTILINE
    )


    // # Heading 1
    val H1_REGEX = Regex(
        pattern = """^# (.+?)$""",
        option = RegexOption.MULTILINE
    )

    // ## Heading 2
    val H2_REGEX = Regex(
        pattern = """^## (.+?)$""",
        option = RegexOption.MULTILINE
    )

    // ### Heading 3
    val H3_REGEX = Regex(
        pattern = """^### (.+?)$""",
        option = RegexOption.MULTILINE
    )

    // #### Heading 4
    val H4_REGEX = Regex(
        pattern = """^#### (.+?)$""",
        option = RegexOption.MULTILINE
    )

    // ##### Heading 5
    val H5_REGEX = Regex(
        pattern = """^##### (.+?)$""",
        option = RegexOption.MULTILINE
    )

    // ###### Heading 6
    val H6_REGEX = Regex(
        pattern = """^###### (.+?)$""",
        option = RegexOption.MULTILINE
    )

    // ``` or ~~~ at line start
    val FENCED_CODE_REGEX = Regex(
        pattern = """^(`{3,}|~{3,})[ \t]*([\w\-+#.]*)[ \t]*\n([\s\S]*?)\n\1[ \t]*$""",
        option = RegexOption.MULTILINE
    )

    // | at line start (at least 2 consecutive table lines)
    val TABLE_BLOCK_REGEX = Regex(
        pattern = """^\|[^\r\n]+\|[ \t]*(?:\r?\n\|[^\r\n]+\|[ \t]*)+$""",
        option = RegexOption.MULTILINE
    )

    // ---, ***, or ___ at line start (with optional leading indentation)
    val HORIZONTAL_RULE_REGEX = Regex(
        pattern = """^[ \t]*([*\-_][ \t]*){3,}$""",
        option = RegexOption.MULTILINE
    )

    // ![alt](url)
    val IMAGE_REGEX = Regex("""!\[(.*?)\]\((.+?)\)""")

    /**
     * Cleans destination URL by stripping optional Markdown titles (e.g. `(url "title")`, `(url 'title')`, `(url (title))`)
     * and enclosing angle brackets `<url>`.
     */
    fun cleanDestinationUrl(raw: String): String {
        var trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        if (trimmed.startsWith("<")) {
            val closeBracket = trimmed.indexOf('>')
            if (closeBracket != -1) {
                return trimmed.substring(1, closeBracket).trim()
            }
        }

        val firstSpace = trimmed.indexOfFirst { it.isWhitespace() }
        if (firstSpace != -1) {
            trimmed = trimmed.substring(0, firstSpace)
        }

        return trimmed
    }

    private val IMAGE_DIMENSION_REGEX = Regex("""^(?:(\d+)?[xX](\d+)|(\d+))$""")

    /**
     * Parses Obsidian-style image alt text and optional dimensions (e.g. `alt|300`, `alt|300x200`, `alt|x200`, `|300`, `|x200`).
     * Dimensions are only recognized if explicitly separated by `|`.
     *
     * @return A [Triple] of (altText, width, height).
     */
    fun parseImageAltAndDimensions(rawAlt: String): Triple<String, Int?, Int?> {
        val trimmed = rawAlt.trim()
        if (trimmed.isEmpty()) return Triple("", null, null)

        if (trimmed.contains('|')) {
            val lastPipeIndex = trimmed.lastIndexOf('|')
            val altPart = trimmed.substring(0, lastPipeIndex).trim()
            val dimPart = trimmed.substring(lastPipeIndex + 1).trim()
            val dimMatch = IMAGE_DIMENSION_REGEX.matchEntire(dimPart)
            if (dimMatch != null) {
                val width = dimMatch.groupValues[1].takeIf { it.isNotEmpty() }?.toIntOrNull()
                    ?: dimMatch.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull()
                val height = dimMatch.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull()
                return Triple(altPart, width, height)
            }
        }

        return Triple(trimmed, null, null)
    }

    /**
     * Formats alt text and optional dimensions into markdown image bracket content.
     */
    fun formatImageAltAndDimensions(alt: String, width: Int?, height: Int?): String {
        val dimStr = when {
            width != null && height != null -> "${width}x${height}"
            width != null -> "$width"
            height != null -> "x$height"
            else -> ""
        }
        return when {
            dimStr.isNotEmpty() && alt.isNotEmpty() -> "$alt|$dimStr"
            dimStr.isNotEmpty() -> "|$dimStr"
            else -> alt
        }
    }
}