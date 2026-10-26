package com.denser.hyphen.model

/**
 * Represents structured data of a Markdown table.
 *
 * @property headers Column headers of the table.
 * @property rows Data rows where each row contains cell strings.
 */
data class TableData(
    val headers: List<String> = emptyList(),
    val rows: List<List<String>> = emptyList()
) {
    /**
     * Converts the structured table data into valid GitHub Flavored Markdown table format.
     */
    fun toMarkdown(): String {
        val colCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
        val normHeaders = (0 until colCount).map { sanitizeCellForMarkdown(headers.getOrElse(it) { "" }) }
        val normRows = rows.map { row ->
            (0 until colCount).map { sanitizeCellForMarkdown(row.getOrElse(it) { "" }) }
        }

        val sb = StringBuilder()
        sb.append("| ").append(normHeaders.joinToString(" | ")).append(" |\n")
        sb.append("| ").append(List(colCount) { "---" }.joinToString(" | ")).append(" |\n")
        normRows.forEach { row ->
            sb.append("| ").append(row.joinToString(" | ")).append(" |\n")
        }
        return sb.toString()
    }

    companion object {
        private val BR_REGEX = Regex("""(?i)<br\s*/?>""")
        private val SPLIT_PIPE_REGEX = Regex("""(?<!\\)\|""")

        private fun sanitizeCellForMarkdown(cell: String): String {
            return cell.trim()
                .replace("\r\n", "<br>")
                .replace("\n", "<br>")
                .replace("|", "\\|")
        }

        private fun restoreCellFromMarkdown(cell: String): String {
            return cell.replace(BR_REGEX, "\n")
                .replace("\\|", "|")
                .trim()
        }

        /**
         * Parses a raw Markdown table text block into [TableData].
         * Returns `null` if the text does not match the minimum markdown table structure.
         */
        fun parse(markdown: String): TableData? {
            val lines = markdown.lines()
                .map { it.trim() }
                .filter { it.startsWith("|") && it.endsWith("|") }

            if (lines.size < 2) return null

            val headerCells = lines[0]
                .removeSurrounding("|")
                .split(SPLIT_PIPE_REGEX)
                .map { restoreCellFromMarkdown(it) }

            // lines[1] should be separator line (e.g., | --- | --- |)
            val separatorCells = lines[1]
                .removeSurrounding("|")
                .split(SPLIT_PIPE_REGEX)
                .map { it.trim() }

            if (separatorCells.none { it.contains("-") }) {
                return null
            }

            val dataRows = lines.drop(2).map { line ->
                line.removeSurrounding("|")
                    .split(SPLIT_PIPE_REGEX)
                    .map { restoreCellFromMarkdown(it) }
            }

            return TableData(headers = headerCells, rows = dataRows)
        }
    }
}
