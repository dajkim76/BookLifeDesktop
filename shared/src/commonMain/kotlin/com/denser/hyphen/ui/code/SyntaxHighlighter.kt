package com.denser.hyphen.ui.code

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle

internal object SyntaxHighlighter {

    private data class HighlightColors(
        val keyword: Color,
        val string: Color,
        val comment: Color,
        val number: Color,
        val literal: Color,
        val type: Color,
    )

    private val LightColors = HighlightColors(
        keyword = Color(0xFF8E24AA), // Purple
        string = Color(0xFF2E7D32),  // Forest Green
        comment = Color(0xFF757575), // Gray
        number = Color(0xFF0277BD),  // Blue
        literal = Color(0xFFE65100), // Deep Orange
        type = Color(0xFF1565C0),    // Blue
    )

    private val DarkColors = HighlightColors(
        keyword = Color(0xFFFF7B72), // Soft Red/Pink
        string = Color(0xFF7EE787),  // Mint Green
        comment = Color(0xFF8B949E), // Muted Gray
        number = Color(0xFF79C0FF),  // Sky Blue
        literal = Color(0xFFFFA657), // Soft Orange
        type = Color(0xFFD2A8FF),    // Lavender
    )

    private val KOTLIN_JAVA_KEYWORDS = setOf(
        "abstract", "actual", "annotation", "as", "break", "by", "catch", "class",
        "companion", "const", "constructor", "continue", "crossinline", "data", "do",
        "dynamic", "else", "enum", "expect", "extends", "external", "final", "finally",
        "for", "fun", "get", "if", "implements", "import", "in", "infix", "init",
        "inline", "inner", "interface", "internal", "is", "lateinit", "native", "new",
        "noinline", "object", "open", "operator", "out", "override", "package", "private",
        "protected", "public", "reified", "return", "sealed", "set", "static", "super",
        "suspend", "tailrec", "this", "throw", "throws", "try", "typealias", "val",
        "var", "vararg", "void", "when", "where", "while", "yield"
    )

    private val PYTHON_KEYWORDS = setOf(
        "and", "as", "assert", "async", "await", "break", "class", "continue", "def",
        "del", "elif", "else", "except", "finally", "for", "from", "global", "if",
        "import", "in", "is", "lambda", "nonlocal", "not", "or", "pass", "raise",
        "return", "try", "while", "with", "yield", "self", "cls"
    )

    private val JS_TS_KEYWORDS = setOf(
        "abstract", "any", "as", "async", "await", "boolean", "break", "case", "catch",
        "class", "const", "constructor", "continue", "debugger", "declare", "default",
        "delete", "do", "else", "enum", "export", "extends", "finally", "for", "from",
        "function", "get", "if", "implements", "import", "in", "instanceof", "interface",
        "is", "keyof", "let", "module", "namespace", "never", "new", "number", "of",
        "package", "private", "protected", "public", "readonly", "require", "return",
        "set", "static", "string", "super", "switch", "symbol", "this", "throw", "try",
        "type", "typeof", "unknown", "var", "void", "while", "with", "yield"
    )

    private val SQL_KEYWORDS = setOf(
        "alter", "and", "as", "asc", "between", "by", "create", "delete", "desc",
        "distinct", "drop", "exists", "from", "group", "having", "in", "inner",
        "insert", "into", "is", "join", "left", "like", "limit", "not", "null",
        "on", "or", "order", "primary", "right", "select", "set", "table", "union",
        "update", "values", "where"
    )

    private val GENERIC_KEYWORDS = KOTLIN_JAVA_KEYWORDS + PYTHON_KEYWORDS + JS_TS_KEYWORDS

    private val LITERALS = setOf(
        "true", "false", "null", "none", "nil", "undefined", "nan"
    )

    fun highlight(code: String, language: String, isDark: Boolean): AnnotatedString {
        if (code.isEmpty()) return AnnotatedString("")

        val lang = language.lowercase().trim()
        if (lang.isEmpty() || lang == "plaintext" || lang == "plain" || lang == "text" || lang == "txt" || lang == "none") {
            return AnnotatedString(code)
        }

        val colors = if (isDark) DarkColors else LightColors

        return when (lang) {
            "json" -> highlightJson(code, colors)
            "html", "xml", "svg" -> highlightHtmlXml(code, colors)
            "python", "py" -> highlightCodeWithKeywords(code, PYTHON_KEYWORDS, colors, hashComment = true)
            "sql" -> highlightCodeWithKeywords(code, SQL_KEYWORDS, colors, caseInsensitive = true, hashComment = false, dashDashComment = true)
            "javascript", "js", "typescript", "ts", "jsx", "tsx" -> highlightCodeWithKeywords(code, JS_TS_KEYWORDS, colors)
            "kotlin", "kt", "java" -> highlightCodeWithKeywords(code, KOTLIN_JAVA_KEYWORDS, colors)
            else -> highlightCodeWithKeywords(code, GENERIC_KEYWORDS, colors, hashComment = true)
        }
    }

    private fun highlightJson(code: String, colors: HighlightColors): AnnotatedString {
        val builder = AnnotatedString.Builder(code)
        // Matches "key":
        val keyRegex = Regex(""""([^"\\]*(\\.[^"\\]*)*)"\s*:""")
        keyRegex.findAll(code).forEach { match ->
            val range = match.groups[1]?.range ?: return@forEach
            builder.addStyle(SpanStyle(color = colors.keyword), range.first, range.last + 1)
        }
        // Matches string values: : "value"
        val stringValRegex = Regex(""":\s*"([^"\\]*(\\.[^"\\]*)*)"""")
        stringValRegex.findAll(code).forEach { match ->
            val range = match.groups[1]?.range ?: return@forEach
            builder.addStyle(SpanStyle(color = colors.string), range.first - 1, range.last + 2)
        }
        // Matches numbers
        val numberRegex = Regex("""\b-?\d+(\.\d+)?([eE][+-]?\d+)?\b""")
        numberRegex.findAll(code).forEach { match ->
            builder.addStyle(SpanStyle(color = colors.number), match.range.first, match.range.last + 1)
        }
        // Matches booleans / null
        val literalRegex = Regex("""\b(true|false|null)\b""")
        literalRegex.findAll(code).forEach { match ->
            builder.addStyle(SpanStyle(color = colors.literal), match.range.first, match.range.last + 1)
        }
        return builder.toAnnotatedString()
    }

    private fun highlightHtmlXml(code: String, colors: HighlightColors): AnnotatedString {
        val builder = AnnotatedString.Builder(code)
        // XML / HTML comments <!-- ... -->
        val commentRegex = Regex("""<!--[\s\S]*?-->""")
        commentRegex.findAll(code).forEach { match ->
            builder.addStyle(SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic), match.range.first, match.range.last + 1)
        }
        // Tags: </?[a-zA-Z0-9:-]+
        val tagRegex = Regex("""</?([a-zA-Z0-9:-]+)""")
        tagRegex.findAll(code).forEach { match ->
            val tagGroup = match.groups[1] ?: return@forEach
            builder.addStyle(SpanStyle(color = colors.keyword), tagGroup.range.first, tagGroup.range.last + 1)
        }
        // Attributes: attr="val"
        val attrRegex = Regex("""([a-zA-Z0-9:-]+)\s*=\s*"([^"]*)"""")
        attrRegex.findAll(code).forEach { match ->
            val nameGroup = match.groups[1]
            val valGroup = match.groups[2]
            if (nameGroup != null) {
                builder.addStyle(SpanStyle(color = colors.literal), nameGroup.range.first, nameGroup.range.last + 1)
            }
            if (valGroup != null) {
                builder.addStyle(SpanStyle(color = colors.string), valGroup.range.first - 1, valGroup.range.last + 2)
            }
        }
        return builder.toAnnotatedString()
    }

    private fun highlightCodeWithKeywords(
        code: String,
        keywords: Set<String>,
        colors: HighlightColors,
        hashComment: Boolean = false,
        dashDashComment: Boolean = false,
        caseInsensitive: Boolean = false
    ): AnnotatedString {
        val builder = AnnotatedString.Builder(code)
        val masked = BooleanArray(code.length)

        fun markMasked(start: Int, end: Int) {
            for (i in start until end.coerceAtMost(code.length)) {
                masked[i] = true
            }
        }

        // 1. Comments
        // Multi-line comments /* ... */
        val blockCommentRegex = Regex("""/\*[\s\S]*?\*/""")
        blockCommentRegex.findAll(code).forEach { match ->
            builder.addStyle(SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic), match.range.first, match.range.last + 1)
            markMasked(match.range.first, match.range.last + 1)
        }

        // Line comments: // ...
        val lineCommentRegex = Regex("""//[^\n]*""")
        lineCommentRegex.findAll(code).forEach { match ->
            if (!masked[match.range.first]) {
                builder.addStyle(SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic), match.range.first, match.range.last + 1)
                markMasked(match.range.first, match.range.last + 1)
            }
        }

        if (hashComment) {
            val hashRegex = Regex("""#[^\n]*""")
            hashRegex.findAll(code).forEach { match ->
                if (!masked[match.range.first]) {
                    builder.addStyle(SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic), match.range.first, match.range.last + 1)
                    markMasked(match.range.first, match.range.last + 1)
                }
            }
        }

        if (dashDashComment) {
            val dashRegex = Regex("""--[^\n]*""")
            dashRegex.findAll(code).forEach { match ->
                if (!masked[match.range.first]) {
                    builder.addStyle(SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic), match.range.first, match.range.last + 1)
                    markMasked(match.range.first, match.range.last + 1)
                }
            }
        }

        // 2. Strings: triple quotes, double quotes, single quotes, backticks
        val tripleQuoteRegex = Regex(""""{3}[\s\S]*?"{3}|'{3}[\s\S]*?'{3}""")
        tripleQuoteRegex.findAll(code).forEach { match ->
            if (!masked[match.range.first]) {
                builder.addStyle(SpanStyle(color = colors.string), match.range.first, match.range.last + 1)
                markMasked(match.range.first, match.range.last + 1)
            }
        }

        val stringRegex = Regex(""""([^"\\]*(\\.[^"\\]*)*)"|'([^'\\]*(\\.[^'\\]*)*)'|`([^`\\]*(\\.[^`\\]*)*)`""")
        stringRegex.findAll(code).forEach { match ->
            if (!masked[match.range.first]) {
                builder.addStyle(SpanStyle(color = colors.string), match.range.first, match.range.last + 1)
                markMasked(match.range.first, match.range.last + 1)
            }
        }

        // 3. Numbers
        val numberRegex = Regex("""\b(0x[0-9a-fA-F]+|\d+(\.\d+)?([eE][+-]?\d+)?[fFLuU]?)\b""")
        numberRegex.findAll(code).forEach { match ->
            if (!masked[match.range.first]) {
                builder.addStyle(SpanStyle(color = colors.number), match.range.first, match.range.last + 1)
            }
        }

        // 4. Identifiers: keywords, literals, types
        val identRegex = Regex("""\b[a-zA-Z_][a-zA-Z0-9_]*\b""")
        identRegex.findAll(code).forEach { match ->
            if (!masked[match.range.first]) {
                val word = match.value
                val lookupWord = if (caseInsensitive) word.lowercase() else word

                when {
                    lookupWord in keywords -> {
                        builder.addStyle(
                            SpanStyle(color = colors.keyword),
                            match.range.first,
                            match.range.last + 1
                        )
                    }

                    lookupWord in LITERALS -> {
                        builder.addStyle(
                            SpanStyle(color = colors.literal),
                            match.range.first,
                            match.range.last + 1
                        )
                    }

                    word.first().isUpperCase() && word.any { it.isLowerCase() } -> {
                        // PascalCase identifier (likely a Type/Class)
                        builder.addStyle(
                            SpanStyle(color = colors.type),
                            match.range.first,
                            match.range.last + 1
                        )
                    }
                }
            }
        }

        return builder.toAnnotatedString()
    }
}
