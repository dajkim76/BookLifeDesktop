package com.denser.hyphen.markdown

import com.denser.hyphen.model.FootnoteDefinition
import com.denser.hyphen.model.FootnoteParseResult

/**
 * Extracts and processes Markdown footnotes (e.g. `[^1]` reference and `[^1]: definition`).
 *
 * Footnote definitions are separated from the main body text so they can be rendered
 * as a dedicated footer section in [com.denser.hyphen.ui.HyphenViewer].
 *
 * Footnote references in the body text are replaced with unique inline tokens
 * to prevent Markdown parsers from mistakenly treating `^` as superscript.
 */
internal object FootnoteParser {

    private val FOOTNOTE_DEF_REGEX = Regex("""^\[\^([^\s\]]+)\]:[ \t]*(.*)$""")
    val FOOTNOTE_REF_REGEX = Regex("""\[\^([^\s\]]+)\](?!:)""")

    const val FN_TOKEN_PREFIX = "\uFFF9fn:"
    const val FN_TOKEN_SUFFIX = "\uFFFA"
    val FOOTNOTE_TOKEN_REGEX = Regex("""\uFFF9fn:([^:\uFFFA]+):([^\uFFFA]+)\uFFFA""")

    fun parse(rawMarkdown: String): FootnoteParseResult {
        if (!rawMarkdown.contains("[^")) {
            return FootnoteParseResult(
                bodyMarkdown = rawMarkdown,
                footnotes = emptyList(),
                labelMap = emptyMap()
            )
        }

        val lines = rawMarkdown.lines()
        val bodyLines = mutableListOf<String>()
        val rawDefs = mutableMapOf<String, StringBuilder>()
        var currentDefId: String? = null

        for (line in lines) {
            val defMatch = FOOTNOTE_DEF_REGEX.find(line)
            if (defMatch != null) {
                val id = defMatch.groupValues[1]
                val content = defMatch.groupValues[2]
                val sb = StringBuilder(content)
                rawDefs[id] = sb
                currentDefId = id
            } else if (currentDefId != null && (line.startsWith("    ") || line.startsWith("\t") || line.startsWith("  "))) {
                // Continuation line of multi-line footnote
                val continuation = line.trimIndent()
                rawDefs[currentDefId]?.append("\n")?.append(continuation)
            } else {
                currentDefId = null
                bodyLines.add(line)
            }
        }

        if (rawDefs.isEmpty()) {
            return FootnoteParseResult(
                bodyMarkdown = rawMarkdown,
                footnotes = emptyList(),
                labelMap = emptyMap()
            )
        }

        // Clean up trailing empty lines in body
        var rawBodyText = bodyLines.joinToString("\n").trimEnd()

        // Find reference order in body text
        val labelMap = mutableMapOf<String, String>()

        FOOTNOTE_REF_REGEX.findAll(rawBodyText).forEach { match ->
            val id = match.groupValues[1]
            if (rawDefs.containsKey(id) && !labelMap.containsKey(id)) {
                labelMap[id] = id
            }
        }

        // Build list of definitions in order of appearance in body, then any unreferenced ones
        val orderedFootnotes = mutableListOf<FootnoteDefinition>()
        val processedIds = mutableSetOf<String>()

        // 1. Referenced in body
        labelMap.forEach { (id, label) ->
            val content = rawDefs[id]?.toString()?.trim() ?: ""
            orderedFootnotes.add(FootnoteDefinition(id = id, label = label, content = content))
            processedIds.add(id)
        }

        // 2. Unreferenced definitions (if any)
        rawDefs.forEach { (id, sb) ->
            if (!processedIds.contains(id)) {
                val label = id
                labelMap[id] = label
                orderedFootnotes.add(FootnoteDefinition(id = id, label = label, content = sb.toString().trim()))
            }
        }

        // Replace footnote references in body text with token placeholders
        // e.g. [^1] -> \uFFF9fn:1:1\uFFFA
        val bodyWithTokens = FOOTNOTE_REF_REGEX.replace(rawBodyText) { match ->
            val id = match.groupValues[1]
            val label = labelMap[id]
            if (label != null) {
                "${FN_TOKEN_PREFIX}${id}:${label}${FN_TOKEN_SUFFIX}"
            } else {
                match.value
            }
        }

        return FootnoteParseResult(
            bodyMarkdown = bodyWithTokens,
            footnotes = orderedFootnotes,
            labelMap = labelMap
        )
    }
}
