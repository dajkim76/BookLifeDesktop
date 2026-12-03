package com.denser.hyphen.markdown

import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.model.StyleSets
import com.denser.hyphen.model.TriggerConfig
import com.denser.hyphen.state.SpanManager

internal object MarkdownProcessor {

    data class ProcessResult(
        val cleanText: String,
        val newSpans: List<MarkupStyleRange>,
        val newCursorPosition: Int,
        val explicitlyClosedStyles: Set<MarkupStyle> = emptySet(),
    )

    private const val PUA_ESCAPE_BASE = 0xE100

    private fun isAsciiPunctuation(c: Char): Boolean =
        c in '!'..'/' || c in ':'..'@' || c in '['..'`' || c in '{'..'~'

    private fun isEscapePlaceholder(c: Char): Boolean =
        c.code in (PUA_ESCAPE_BASE + 33)..(PUA_ESCAPE_BASE + 126)

    private fun decodeEscapePlaceholder(c: Char): Char =
        (c.code - PUA_ESCAPE_BASE).toChar()

    private fun findClosingBacktick(text: String, startIndex: Int, count: Int): Int {
        var i = startIndex
        val len = text.length
        while (i < len) {
            val nextBacktick = text.indexOf('`', i)
            if (nextBacktick == -1) return -1
            if (text.substring(i, nextBacktick).contains("\n\n")) return -1
            var runLength = 0
            var j = nextBacktick
            while (j < len && text[j] == '`') {
                runLength++
                j++
            }
            if (runLength == count) {
                return j
            }
            i = j
        }
        return -1
    }

    private fun findCodeRanges(text: String, inlineOnly: Boolean): List<IntRange> {
        val ranges = mutableListOf<IntRange>()
        if (!inlineOnly) {
            MarkdownConstants.FENCED_CODE_REGEX.findAll(text).forEach { match ->
                ranges.add(match.range)
            }
            MarkdownConstants.TABLE_BLOCK_REGEX.findAll(text).forEach { match ->
                ranges.add(match.range)
            }
        }
        var i = 0
        val len = text.length
        while (i < len) {
            val block = ranges.firstOrNull { i in it }
            if (block != null) {
                i = block.last + 1
                continue
            }
            if (text[i] == '`') {
                val start = i
                while (i < len && text[i] == '`') {
                    i++
                }
                val backtickCount = i - start
                val matchEnd = findClosingBacktick(text, i, backtickCount)
                if (matchEnd != -1) {
                    ranges.add(start until matchEnd)
                    i = matchEnd
                }
            } else if (text[i] == '\\' && i + 1 < len) {
                i += 2
            } else {
                i++
            }
        }
        return ranges
    }

    fun process(
        rawText: String,
        cursorPosition: Int,
        triggerConfigs: List<TriggerConfig> = emptyList(),
        parseRange: IntRange? = null,
        inlineOnly: Boolean = false,
        existingSpans: List<MarkupStyleRange> = emptyList()
    ): ProcessResult? {
        if (parseRange != null) {
            val rangeStart = parseRange.first.coerceIn(0, rawText.length)
            val rangeEnd = if (parseRange.isEmpty()) rangeStart else (parseRange.last + 1).coerceIn(rangeStart, rawText.length)
            val lineText = rawText.substring(rangeStart, rangeEnd)

            val localCursor = (cursorPosition - rangeStart).coerceIn(0, lineText.length)
            val localExistingSpans = existingSpans.mapNotNull { span ->
                val s = maxOf(0, span.start - rangeStart)
                val e = minOf(lineText.length, span.end - rangeStart)
                if (s < e) span.copy(start = s, end = e) else null
            }

            val localResult = process(
                rawText = lineText,
                cursorPosition = localCursor,
                triggerConfigs = triggerConfigs,
                parseRange = null,
                inlineOnly = inlineOnly,
                existingSpans = localExistingSpans
            ) ?: return null

            val shiftedSpans = localResult.newSpans.map { span ->
                span.copy(start = span.start + rangeStart, end = span.end + rangeStart)
            }

            return ProcessResult(
                cleanText = rawText.substring(0, rangeStart) + localResult.cleanText + rawText.substring(rangeEnd),
                newSpans = shiftedSpans,
                newCursorPosition = localResult.newCursorPosition + rangeStart,
                explicitlyClosedStyles = localResult.explicitlyClosedStyles
            )
        }

        var processedText = rawText
        var extractedSpans = listOf<MarkupStyleRange>()
        var currentCursor = cursorPosition
        var hasChanges = false
        val closedStyles = mutableSetOf<MarkupStyle>()

        val hasBackslash = rawText.contains('\\')
        val existingEscapes = existingSpans.filter { it.style is MarkupStyle.Escape }
        val hasExistingEscapes = existingEscapes.isNotEmpty()
        var hasEscapes = false

        if (hasBackslash || hasExistingEscapes) {
            val codeRanges = findCodeRanges(rawText, inlineOnly)
            val sb = StringBuilder(rawText.length)
            var i = 0
            val len = rawText.length
            var newCursor = currentCursor

            while (i < len) {
                val codeRange = codeRanges.firstOrNull { i in it }
                if (codeRange != null) {
                    val end = minOf(codeRange.last + 1, len)
                    sb.append(rawText, i, end)
                    i = end
                    continue
                }

                val existingEscapeSpan = existingEscapes.firstOrNull { i in it.start until it.end }
                if (existingEscapeSpan != null && isAsciiPunctuation(rawText[i])) {
                    hasEscapes = true
                    val escapedChar = rawText[i]
                    val placeholder = (PUA_ESCAPE_BASE + escapedChar.code).toChar()
                    sb.append(placeholder)
                    i++
                } else if (rawText[i] == '\\' && i + 1 < len && isAsciiPunctuation(rawText[i + 1])) {
                    hasEscapes = true
                    hasChanges = true
                    val escapedChar = rawText[i + 1]
                    val placeholder = (PUA_ESCAPE_BASE + escapedChar.code).toChar()
                    sb.append(placeholder)
                    if (currentCursor > i) {
                        newCursor--
                    }
                    i += 2
                } else {
                    sb.append(rawText[i])
                    i++
                }
            }

            if (hasEscapes) {
                processedText = sb.toString()
                currentCursor = newCursor
            }
        }

        fun applyRule(
            regex: Regex,
            styleFactory: (MatchResult) -> MarkupStyle,
            getPrefixRemoved: (MatchResult) -> Int,
            getSuffixRemoved: (MatchResult) -> Int = { 0 },
            getPrefixAdded: (MatchResult) -> String = { "" },
            getSuffixAdded: (MatchResult) -> String = { "" },
            getInnerText: (MatchResult) -> String = { it.groupValues[1] }
        ) {
            var match = regex.find(processedText)

            while (match != null) {
                val style = styleFactory(match)
                val matchRange = match.range.first..(match.range.last + 1)
                var overlapPrefixEnd = -1

                val overlaps = extractedSpans.any { existing ->
                    if (existing.style in StyleSets.allHeadings) return@any false
                    if (StyleSets.isBlock(existing.style)) {
                        val lineStart = existing.start.coerceIn(0, processedText.length)
                        val lineEnd = existing.end.coerceIn(lineStart, processedText.length)
                        val lineText = processedText.substring(lineStart, lineEnd)
                        val prefixLen = when (existing.style) {
                            is MarkupStyle.BulletList -> {
                                val m = MarkdownConstants.BULLET_LIST_REGEX.find(lineText)
                                m?.let { it.value.takeWhile { c -> c == ' ' || c == '\t' || c == '\u00A0' }.length + 2 } ?: 0
                            }
                            is MarkupStyle.OrderedList -> {
                                val m = MarkdownConstants.ORDERED_LIST_REGEX.find(lineText)
                                m?.let {
                                    val indent = it.value.takeWhile { c -> c == ' ' || c == '\t' || c == '\u00A0' }.length
                                    val dot = it.value.indexOf('.', indent)
                                    if (dot != -1) dot + 2 else 0
                                } ?: 0
                            }
                            is MarkupStyle.CheckboxUnchecked, is MarkupStyle.CheckboxChecked -> {
                                val indent = lineText.takeWhile { it == ' ' || it == '\t' || it == '\u00A0' }.length
                                indent + 6
                            }
                            is MarkupStyle.Blockquote -> {
                                val m = MarkdownConstants.BLOCKQUOTE_REGEX.find(lineText)
                                m?.let { it.value.length - it.groupValues[2].length } ?: 0
                            }
                            else -> 0
                        }
                        val prefixEnd = lineStart + prefixLen
                        val matchStart = match.range.first
                        val matchEnd = match.range.last + 1
                        if (matchStart < prefixEnd && matchEnd > lineStart) {
                            overlapPrefixEnd = maxOf(overlapPrefixEnd, prefixEnd)
                            return@any true
                        }
                        return@any false
                    }
                    val existStart = existing.start
                    val existEnd = existing.end
                    val matchStart = match.range.first
                    val matchEnd = match.range.last + 1

                    if (matchEnd <= existStart || matchStart >= existEnd) return@any false

                    val partialOverlap = matchStart < existEnd && matchEnd > existStart &&
                            !(matchStart >= existStart && matchEnd <= existEnd) &&
                            !(existStart >= matchStart && existEnd <= matchEnd)
                    if (partialOverlap) return@any true

                    if (existing.style::class == style::class) return@any true

                    val isExistingOpaque = existing.style is MarkupStyle.CodeBlock ||
                            existing.style is MarkupStyle.InlineCode ||
                            existing.style is MarkupStyle.Mention ||
                            existing.style is MarkupStyle.Image ||
                            existing.style is MarkupStyle.Passthrough ||
                            existing.style is MarkupStyle.HorizontalRule ||
                            existing.style is MarkupStyle.Table

                    if (isExistingOpaque && matchStart >= existStart && matchEnd <= existEnd) {
                        return@any true
                    }

                    val isMatchOpaque = style is MarkupStyle.CodeBlock ||
                            style is MarkupStyle.InlineCode ||
                            style is MarkupStyle.Mention ||
                            style is MarkupStyle.Image ||
                            style is MarkupStyle.Passthrough ||
                            style is MarkupStyle.HorizontalRule ||
                            style is MarkupStyle.Table

                    if (isMatchOpaque && existStart >= matchStart && existEnd <= matchEnd) {
                        return@any true
                    }

                    false
                }

                if (overlaps) {
                    val nextSearchStart = if (overlapPrefixEnd > match.range.first) {
                        maxOf(match.range.first + 1, overlapPrefixEnd)
                    } else {
                        match.range.last + 1
                    }
                    match = regex.find(processedText, nextSearchStart)
                    continue
                }
                val innerText = getInnerText(match)
                val startIndex = match.range.first

                if (currentCursor == startIndex + match.value.length) {
                    closedStyles.add(style)
                }

                val prefixRemoved = getPrefixRemoved(match)
                val suffixRemoved = getSuffixRemoved(match)
                val prefixAdded = getPrefixAdded(match)
                val suffixAdded = getSuffixAdded(match)
                val transformedContent = prefixAdded + innerText + suffixAdded

                if (transformedContent == match.value) {
                    hasChanges = true
                    val spanEnd = startIndex + transformedContent.length
                    extractedSpans = extractedSpans + MarkupStyleRange(style, startIndex, spanEnd)
                    match = regex.find(processedText, match.range.last + 1)
                    continue
                }

                hasChanges = true

                val originalInnerLength = (match.value.length - prefixRemoved - suffixRemoved).coerceAtLeast(0)
                val innerLengthDelta = innerText.length - originalInnerLength
                val innerShift = prefixAdded.length - prefixRemoved
                val suffixShift = (suffixAdded.length - suffixRemoved) + innerLengthDelta
                val totalShift = innerShift + suffixShift

                extractedSpans = SpanManager.shiftSpans(extractedSpans, startIndex, innerShift)
                val suffixChangeStart = startIndex + match.value.length - suffixRemoved + innerShift
                extractedSpans = SpanManager.shiftSpans(
                    extractedSpans,
                    suffixChangeStart,
                    suffixShift,
                )

                when {
                    currentCursor > startIndex && currentCursor <= startIndex + prefixRemoved ->
                        currentCursor = startIndex + prefixAdded.length

                    currentCursor > startIndex + prefixRemoved &&
                            currentCursor <= startIndex + match.value.length - suffixRemoved ->
                        currentCursor += innerShift

                    currentCursor > startIndex + match.value.length - suffixRemoved &&
                            currentCursor <= startIndex + match.value.length ->
                        currentCursor =
                            startIndex + prefixAdded.length + innerText.length + suffixAdded.length

                    currentCursor > startIndex + match.value.length ->
                        currentCursor += totalShift
                }

                processedText = processedText.replaceRange(match.range, transformedContent)

                val spanEnd = startIndex + transformedContent.length
                extractedSpans = extractedSpans + MarkupStyleRange(style, startIndex, spanEnd)

                val nextSearchIndex = spanEnd.coerceIn(0, processedText.length)
                match = regex.find(processedText, nextSearchIndex)
            }
        }

        if (!inlineOnly) {
            if (processedText.contains("```") || processedText.contains("~~~")) {
                MarkdownConstants.FENCED_CODE_REGEX.findAll(processedText).forEach { match ->
                    val start = match.range.first
                    val end = match.range.last + 1
                    val overlaps = extractedSpans.any { existing ->
                        start < existing.end && existing.start < end
                    }
                    if (!overlaps) {
                        val fence = match.groupValues[1]
                        val language = match.groupValues[2]
                        val content = match.groupValues[3]
                        hasChanges = true
                        extractedSpans = extractedSpans + MarkupStyleRange(
                            MarkupStyle.CodeBlock(language = language, content = content, fence = fence),
                            start,
                            end
                        )
                    }
                }
            }

            if (processedText.contains('|')) {
                MarkdownConstants.TABLE_BLOCK_REGEX.findAll(processedText).forEach { match ->
                    val start = match.range.first
                    val end = match.range.last + 1
                    val overlaps = extractedSpans.any { existing ->
                        start < existing.end && existing.start < end
                    }
                    if (!overlaps) {
                        val tableData = com.denser.hyphen.model.TableData.parse(match.value)
                        if (tableData != null) {
                            hasChanges = true
                            extractedSpans = extractedSpans + MarkupStyleRange(MarkupStyle.Table(tableData), start, end)
                        }
                    }
                }
            }

            val hasHrPattern = processedText.contains("---") ||
                    processedText.contains("***") ||
                    processedText.contains("___") ||
                    processedText.contains("- - -") ||
                    processedText.contains("* * *") ||
                    processedText.contains("_ _ _")
            if (hasHrPattern) {
                MarkdownConstants.HORIZONTAL_RULE_REGEX.findAll(processedText).forEach { match ->
                    val start = match.range.first
                    val end = match.range.last + 1
                    val overlaps = extractedSpans.any { existing ->
                        start < existing.end && existing.start < end
                    }
                    if (!overlaps) {
                        hasChanges = true
                        extractedSpans = extractedSpans + MarkupStyleRange(
                            MarkupStyle.HorizontalRule(raw = match.value.trim()),
                            start,
                            end
                        )
                    }
                }
            }

            if (processedText.contains('#')) {
                applyRule(MarkdownConstants.H6_REGEX, { MarkupStyle.H6 }, getPrefixRemoved = { 7 })
                applyRule(MarkdownConstants.H5_REGEX, { MarkupStyle.H5 }, getPrefixRemoved = { 6 })
                applyRule(MarkdownConstants.H4_REGEX, { MarkupStyle.H4 }, getPrefixRemoved = { 5 })
                applyRule(MarkdownConstants.H3_REGEX, { MarkupStyle.H3 }, getPrefixRemoved = { 4 })
                applyRule(MarkdownConstants.H2_REGEX, { MarkupStyle.H2 }, getPrefixRemoved = { 3 })
                applyRule(MarkdownConstants.H1_REGEX, { MarkupStyle.H1 }, getPrefixRemoved = { 2 })
            }

            applyRule(
                MarkdownConstants.CHECKBOX_UNCHECKED_REGEX,
                { MarkupStyle.CheckboxUnchecked },
                getPrefixRemoved = { match ->
                    val leadingSpaces = match.value.takeWhile { it == ' ' || it == '\t' }.length
                    leadingSpaces + 6
                },
                getPrefixAdded = { match ->
                    val leadingSpaces = match.value.takeWhile { it == ' ' || it == '\t' }.length
                    match.value.substring(0, leadingSpaces + 6)
                }
            )
            applyRule(
                MarkdownConstants.CHECKBOX_CHECKED_REGEX,
                { MarkupStyle.CheckboxChecked },
                getPrefixRemoved = { match ->
                    val leadingSpaces = match.value.takeWhile { it == ' ' || it == '\t' }.length
                    leadingSpaces + 6
                },
                getPrefixAdded = { match ->
                    val leadingSpaces = match.value.takeWhile { it == ' ' || it == '\t' }.length
                    match.value.substring(0, leadingSpaces + 6)
                }
            )

            extractedSpans = extractedSpans.map { span ->
                if (span.style is MarkupStyle.CheckboxUnchecked || span.style is MarkupStyle.CheckboxChecked) {
                    val rawStart = span.start.coerceIn(0, processedText.length)
                    val indentLen = processedText.substring(rawStart).takeWhile { it == ' ' || it == '\t' }.length
                    if (indentLen > 0) span.copy(start = span.start + indentLen) else span
                } else span
            }

            applyRule(
                MarkdownConstants.BULLET_LIST_REGEX,
                { MarkupStyle.BulletList },
                getPrefixRemoved = { match ->
                    val leadingSpaces = match.value.takeWhile { it == ' ' || it == '\t' }.length
                    leadingSpaces + 2
                },
                getPrefixAdded = { match -> match.value.substring(0, match.value.takeWhile { it == ' ' || it == '\t' }.length + 2) }
            )
            applyRule(
                MarkdownConstants.BLOCKQUOTE_REGEX,
                { match ->
                    val level = match.groupValues[1].count { it == '>' }.coerceIn(1, 3)
                    MarkupStyle.Blockquote(level)
                },
                getPrefixRemoved = { match -> match.value.length - match.groupValues[2].length },
                getPrefixAdded = { match -> match.value.substring(0, match.value.length - match.groupValues[2].length) },
                getInnerText = { match -> match.groupValues[2] }
            )
            applyRule(
                MarkdownConstants.ORDERED_LIST_REGEX,
                { MarkupStyle.OrderedList },
                getPrefixRemoved = { match ->
                    val leadingSpaces = match.value.takeWhile { it == ' ' || it == '\t' }.length
                    match.value.indexOf('.', leadingSpaces) + 2
                },
                getPrefixAdded = { match ->
                    val leadingSpaces = match.value.takeWhile { it == ' ' || it == '\t' }.length
                    val dotIndex = match.value.indexOf('.', leadingSpaces)
                    match.value.substring(0, dotIndex + 2)
                }
            )

            extractedSpans = extractedSpans.filterNot { span ->
                span.style is MarkupStyle.BulletList && extractedSpans.any { other ->
                    (other.style is MarkupStyle.CheckboxUnchecked || other.style is MarkupStyle.CheckboxChecked) &&
                            other.start <= span.end && span.start <= other.end
                }
            }
        }

        applyRule(
            regex = MarkdownConstants.INLINE_CODE_REGEX,
            styleFactory = { MarkupStyle.InlineCode },
            getPrefixRemoved = { match ->
                val delimLen = match.groupValues[1].length
                val content = match.groupValues[2]
                val hasSpaces = content.startsWith(" ") && content.endsWith(" ") && content.length >= 2 && content.isNotBlank()
                delimLen + if (hasSpaces) 1 else 0
            },
            getSuffixRemoved = { match ->
                val delimLen = match.groupValues[1].length
                val content = match.groupValues[2]
                val hasSpaces = content.startsWith(" ") && content.endsWith(" ") && content.length >= 2 && content.isNotBlank()
                delimLen + if (hasSpaces) 1 else 0
            },
            getInnerText = { match ->
                val content = match.groupValues[2]
                val hasSpaces = content.startsWith(" ") && content.endsWith(" ") && content.length >= 2 && content.isNotBlank()
                if (hasSpaces) content.substring(1, content.length - 1) else content
            }
        )

        triggerConfigs.forEach { config ->
            val escapedTrigger = Regex.escape(config.trigger)
            val longerTriggers = triggerConfigs.filter { it.trigger.length > config.trigger.length && it.trigger.contains(config.trigger) }

            val lookaheads = mutableSetOf<String>()
            val lookbehinds = mutableSetOf<String>()

            longerTriggers.forEach { longer ->
                var idx = longer.trigger.indexOf(config.trigger)
                while (idx != -1) {
                    val prefix = longer.trigger.substring(0, idx)
                    val suffix = longer.trigger.substring(idx + config.trigger.length)

                    if (prefix.isNotEmpty()) lookbehinds.add(Regex.escape(prefix))
                    if (suffix.isNotEmpty()) lookaheads.add(Regex.escape(suffix))
                    idx = longer.trigger.indexOf(config.trigger, idx + 1)
                }
            }

            val lookahead = if (lookaheads.isNotEmpty()) "(?!${lookaheads.joinToString("|")})" else ""
            val lookbehind = if (lookbehinds.isNotEmpty()) "(?<!${lookbehinds.joinToString("|")})" else ""

            if (config.isMention && config.scheme != "book" && !config.trigger.startsWith("[")) {    // 멘션기능을 이용해서 문서 링크 자동 완성을 사용하기 때문에 멘션처리로 타지 않도록 여기서 처리한다.
                val pattern = if (config.endTrigger.isNullOrEmpty()) {
                    """(?<![\w\[])$lookbehind$escapedTrigger$lookahead([^\s]+)"""
                } else {
                    val escapedEnd = Regex.escape(config.endTrigger)
                    """(?<!\[)$lookbehind$escapedTrigger$lookahead((?:(?!$escapedEnd).)+?)$escapedEnd"""
                }

                val autoMentionRegex = Regex(pattern)
                var match = autoMentionRegex.find(processedText)
                while (match != null) {
                    val isTyping = cursorPosition >= match.range.first && cursorPosition <= match.range.last + 1
                    val isFormallyClosed = !config.endTrigger.isNullOrEmpty()

                    if (isTyping && !isFormallyClosed) {
                        match = autoMentionRegex.find(processedText, match.range.last + 1)
                        continue
                    }

                    val overlaps = extractedSpans.any { span ->
                        if (span.style in StyleSets.allHeadings || StyleSets.isBlock(span.style)) return@any false
                        val matchRange = match.range.first..(match.range.last + 1)
                        val spanRange = span.start until span.end
                        matchRange.first < spanRange.last && spanRange.first < matchRange.last
                    }

                    if (overlaps) {
                        match = autoMentionRegex.find(processedText, match.range.last + 1)
                        continue
                    }

                    val style = MarkupStyle.Mention(
                        display = match.value,
                        scheme = config.scheme,
                        id = match.groupValues[1]
                    )

                    hasChanges = true
                    extractedSpans = extractedSpans + MarkupStyleRange(style, match.range.first, match.range.last + 1)
                    match = autoMentionRegex.find(processedText, match.range.last + 1)
                }
            }
        }

        applyRule(MarkdownConstants.BOLD_REGEX, { MarkupStyle.Bold }, { 2 }, { 2 })
        applyRule(MarkdownConstants.UNDERLINE_REGEX, { MarkupStyle.Underline }, { 2 }, { 2 })
        applyRule(MarkdownConstants.STRIKETHROUGH_REGEX, { MarkupStyle.Strikethrough }, { 2 }, { 2 })
        applyRule(MarkdownConstants.SUBSCRIPT_REGEX, { MarkupStyle.Subscript }, { 1 }, { 1 })
        applyRule(MarkdownConstants.SUPERSCRIPT_REGEX, { MarkupStyle.Superscript }, { 1 }, { 1 })
        applyRule(MarkdownConstants.HIGHLIGHT_REGEX, { MarkupStyle.Highlight }, { 2 }, { 2 })
        applyRule(
            regex = MarkdownConstants.CUSTOM_COLOR_REGEX,
            styleFactory = { match -> MarkupStyle.CustomColor(match.groupValues[1][0]) },
            getPrefixRemoved = { 3 },
            getSuffixRemoved = { 2 },
            getInnerText = { it.groupValues[2] }
        )
        applyRule(MarkdownConstants.ITALIC_ASTERISK_REGEX, { MarkupStyle.Italic }, { 1 }, { 1 })
        applyRule(MarkdownConstants.ITALIC_UNDERSCORE_REGEX, { MarkupStyle.Italic }, { 1 }, { 1 })

        // 멘션기능을 이용해서 문서 링크 자동 완성을 사용하기 때문에 멘션처리로 타지 않도록 여기서 처리한다. (book은 북라인에서 [제목](book:234) 으로 예약되어서 여기서 예외처리한다.
        val mentionSchemes = triggerConfigs.map { it.scheme }.filter { it != "book" }.distinct()
        if (mentionSchemes.isNotEmpty()) {
            val mentionPattern = mentionSchemes.joinToString("|") { Regex.escape(it) }
            val dynamicMentionRegex = Regex(MarkdownConstants.MENTION_REGEX_TEMPLATE.replace("%s", mentionPattern))

            applyRule(
                regex = dynamicMentionRegex,
                styleFactory = { match ->
                    MarkupStyle.Mention(
                        display = match.groupValues[1],
                        scheme = match.groupValues[2],
                        id = match.groupValues[3]
                    )
                },
                getPrefixRemoved = { 1 },
                getSuffixRemoved = { match -> match.groupValues[2].length + match.groupValues[3].length + 4 }
            )
        }

        if (!inlineOnly) {
            if (processedText.contains("![")) {
                applyRule(
                    regex = MarkdownConstants.IMAGE_REGEX,
                    styleFactory = { match ->
                        val (alt, width, height) = MarkdownConstants.parseImageAltAndDimensions(match.groupValues[1])
                        MarkupStyle.Image(
                            url = MarkdownConstants.cleanDestinationUrl(match.groupValues[2]),
                            alt = alt,
                            width = width,
                            height = height
                        )
                    },
                    getPrefixRemoved = { 2 },
                    getSuffixRemoved = { match -> match.groupValues[2].length + 3 },
                    getInnerText = { match -> match.groupValues[1].ifEmpty { " " } }
                )
            }
        }

        applyRule(
            regex = MarkdownConstants.LINK_REGEX,
            styleFactory = { match ->
                MarkupStyle.Link(MarkdownConstants.cleanDestinationUrl(match.groupValues[2]))
            },
            getPrefixRemoved = { 1 },
            getSuffixRemoved = { match -> match.groupValues[2].length + 3 }
        )

        if (processedText.contains('<') && processedText.contains('>')) {
            applyRule(
                regex = MarkdownConstants.AUTOLINK_URI_REGEX,
                styleFactory = { match ->
                    MarkupStyle.Link(MarkdownConstants.cleanDestinationUrl(match.groupValues[1]))
                },
                getPrefixRemoved = { 1 },
                getSuffixRemoved = { 1 }
            )

            applyRule(
                regex = MarkdownConstants.AUTOLINK_EMAIL_REGEX,
                styleFactory = { match ->
                    MarkupStyle.Link("mailto:${match.groupValues[1]}")
                },
                getPrefixRemoved = { 1 },
                getSuffixRemoved = { 1 }
            )
        }

        if (hasEscapes) {
            val restoredBuilder = StringBuilder(processedText.length)
            val escapeSpans = mutableListOf<MarkupStyleRange>()
            for (idx in 0 until processedText.length) {
                val c = processedText[idx]
                if (isEscapePlaceholder(c)) {
                    val origChar = decodeEscapePlaceholder(c)
                    restoredBuilder.append(origChar)
                    escapeSpans.add(
                        MarkupStyleRange(
                            MarkupStyle.Escape("\\$origChar"),
                            idx,
                            idx + 1
                        )
                    )
                } else {
                    restoredBuilder.append(c)
                }
            }
            processedText = restoredBuilder.toString()
            extractedSpans = extractedSpans + escapeSpans
        }

        if (!hasChanges) return null

        return ProcessResult(
            cleanText = processedText,
            newSpans = extractedSpans,
            newCursorPosition = currentCursor,
            explicitlyClosedStyles = closedStyles
        )
    }
}