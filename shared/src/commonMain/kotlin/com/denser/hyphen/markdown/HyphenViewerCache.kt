package com.denser.hyphen.markdown

import com.denser.hyphen.model.FootnoteParseResult
import com.denser.hyphen.model.MarkupStyleRange

/**
 * Cached parsed representations of a Markdown string for [com.denser.hyphen.ui.HyphenViewer].
 */
internal data class HyphenViewerParsedData(
    val footnoteResult: FootnoteParseResult,
    val markdownResult: MarkdownProcessor.ProcessResult?,
    val blockSpans: List<MarkupStyleRange>
)

/**
 * Thread-safe LRU cache for parsed Markdown structures to eliminate repeated parsing overhead
 * during scrolling in list views (e.g. RecyclerView / LazyColumn).
 */
internal object HyphenViewerCache {
    private const val DEFAULT_MAX_ENTRIES = 300

    private var maxEntries: Int = DEFAULT_MAX_ENTRIES
    private val cache = object : LinkedHashMap<String, HyphenViewerParsedData>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, HyphenViewerParsedData>?): Boolean {
            return size > maxEntries
        }
    }

    @Synchronized
    fun get(markdown: String): HyphenViewerParsedData? = cache[markdown]

    @Synchronized
    fun put(markdown: String, data: HyphenViewerParsedData) {
        cache[markdown] = data
    }

    @Synchronized
    fun getOrPut(markdown: String, compute: (String) -> HyphenViewerParsedData): HyphenViewerParsedData {
        cache[markdown]?.let { return it }
        val data = compute(markdown)
        cache[markdown] = data
        return data
    }

    @Synchronized
    fun size(): Int = cache.size

    @Synchronized
    fun clear() {
        cache.clear()
    }

    // For testing purposes
    @Synchronized
    internal fun setMaxEntriesForTesting(limit: Int) {
        maxEntries = limit
        while (cache.size > maxEntries) {
            val iterator = cache.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            } else {
                break
            }
        }
    }

    @Synchronized
    internal fun resetMaxEntriesForTesting() {
        maxEntries = DEFAULT_MAX_ENTRIES
    }
}
