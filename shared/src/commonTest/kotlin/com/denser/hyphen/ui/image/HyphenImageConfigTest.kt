package com.denser.hyphen.ui.image

import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.state.HyphenTextState
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class HyphenImageConfigTest {

    @Test
    fun keepsSchemeAndReservedUrlsUnchanged() {
        val baseDir = File("/tmp/docs")
        val urls = listOf(
            "https://example.com/a.png",
            "http://example.com/a.png",
            "data:image/png;base64,iVBORw0KGgo=",
            "content://com.example.provider/1",
            "android.resource://com.example/drawable/ic",
            "//cdn.example.com/a.png",
        )
        for (url in urls) {
            assertEquals(url, resolveImageModel(url, baseDir))
        }
    }

    @Test
    fun resolvesFileUriAndAbsolutePath() {
        val baseDir = File("/tmp/docs")
        assertEquals(File("/tmp/other/pic.png"), resolveImageModel("file:///tmp/other/pic.png", baseDir))
        assertEquals(File("/tmp/other/pic.png"), resolveImageModel("/tmp/other/pic.png", baseDir))
    }

    @Test
    fun resolvesRelativePathsAgainstMarkdownBaseDir() {
        val baseDir = File("/tmp/workspace/notes")

        assertEquals(
            File("/tmp/workspace/notes/photo.png"),
            resolveImageModel("photo.png", baseDir),
        )
        assertEquals(
            File("/tmp/workspace/notes/images/photo.png"),
            resolveImageModel("./images/photo.png", baseDir),
        )
        assertEquals(
            File("/tmp/workspace/assets/photo.png"),
            resolveImageModel("../assets/photo.png", baseDir),
        )
    }

    @Test
    fun resolvesPercentEncodedRelativePathWhenFileExists() {
        val tempDir = createTempDirectory("hyphen-img-test").toFile()
        try {
            val imgFile = File(tempDir, "my photo+1.png").apply { writeText("stub") }
            assertEquals(
                imgFile.normalize(),
                resolveImageModel("my%20photo+1.png", tempDir),
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun parsesEmptyAndSpaceAltAndResolvesRelativeDocsImage() {
        val stateEmptyAlt = HyphenTextState("# Title\n\n![](Docs/nc.png)\n\nBody")
        val imgStyleEmpty = stateEmptyAlt.spans.mapNotNull { it.style as? MarkupStyle.Image }.single()
        assertEquals("Docs/nc.png", imgStyleEmpty.url)

        val state = HyphenTextState("![ ](Docs/nc.png)")
        val imgStyle = state.spans.mapNotNull { it.style as? MarkupStyle.Image }.single()
        assertEquals("Docs/nc.png", imgStyle.url)

        val tempDir = createTempDirectory("한글 폴더 test").toFile()
        try {
            val docsDir = File(tempDir, "Docs").apply { mkdirs() }
            val imgFile = File(docsDir, "nc.png").apply { writeText("stub") }

            assertEquals(imgFile.normalize(), resolveImageModel(imgStyle.url, tempDir))
            assertEquals(imgFile.normalize(), resolveImageModel("./Docs/nc.png", tempDir))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun defaultImageSizeKeepsIntrinsicWhenSmallerThanFrameAndScalesDownWhenLarger() {
        // Smaller than frame (120x30px at density 1.0, frame width 800px) -> keeps 120x30dp
        val (smallW, smallH) = calculateDefaultImageDisplaySizeDp(
            intrinsicWidthPx = 120f,
            intrinsicHeightPx = 30f,
            maxWidthPx = 800f,
            density = 1f,
        )
        assertEquals(120f, smallW, 0.01f)
        assertEquals(30f, smallH, 0.01f)

        // Larger than frame (1600x800px at density 2.0 -> 800x400dp, frame width 1000px -> 500dp) -> scales to 500x250dp
        val (largeW, largeH) = calculateDefaultImageDisplaySizeDp(
            intrinsicWidthPx = 1600f,
            intrinsicHeightPx = 800f,
            maxWidthPx = 1000f,
            density = 2f,
        )
        assertEquals(500f, largeW, 0.01f)
        assertEquals(250f, largeH, 0.01f)
    }

    @Test
    fun emptyAltImageDoesNotShiftSubsequentMarkdownSpans() {
        val md = """
            # Title

            ![](Docs/nc.png)

            **Bold** and [Link](https://example.com)

            ## Section Two
        """.trimIndent()
        val state = HyphenTextState(md)
        val text = state.text

        val h1 = state.spans.first { it.style == MarkupStyle.H1 }
        assertEquals("Title", text.substring(h1.start, h1.end))

        val bold = state.spans.first { it.style == MarkupStyle.Bold }
        assertEquals("Bold", text.substring(bold.start, bold.end))

        val link = state.spans.first { it.style is MarkupStyle.Link }
        assertEquals("Link", text.substring(link.start, link.end))

        val h2 = state.spans.first { it.style == MarkupStyle.H2 }
        assertEquals("Section Two", text.substring(h2.start, h2.end))
    }
}
