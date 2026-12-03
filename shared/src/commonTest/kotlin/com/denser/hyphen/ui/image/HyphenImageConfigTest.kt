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
}
