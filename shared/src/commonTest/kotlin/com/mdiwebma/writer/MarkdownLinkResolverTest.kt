package com.mdiwebma.writer

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MarkdownLinkResolverTest {

    @Test
    fun resolvesRelativeAndFileUriMarkdownLinks() {
        val root = createTempDirectory("md-link-test").toFile()
        try {
            val docsDir = File(root, "Docs").apply { mkdirs() }
            val helpMd = File(docsDir, "Help.md").apply { writeText("# Help") }
            val spacedMd = File(docsDir, "My Guide.markdown").apply { writeText("# Guide") }
            val rootChangelog = File(root, "CHANGELOG.md").apply { writeText("# Changelog") }

            assertEquals(helpMd.normalize(), resolveMarkdownLinkFile("Docs/Help.md", root))
            assertEquals(helpMd.normalize(), resolveMarkdownLinkFile("./Docs/Help.md", root))
            assertEquals(helpMd.normalize(), resolveMarkdownLinkFile("Docs/Help.md#section-1", root))
            assertEquals(spacedMd.normalize(), resolveMarkdownLinkFile("Docs/My%20Guide.markdown", root))
            assertEquals(rootChangelog.normalize(), resolveMarkdownLinkFile("../CHANGELOG.md", docsDir))
            assertEquals(helpMd.normalize(), resolveMarkdownLinkFile(helpMd.toURI().toString(), root))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun ignoresExternalSchemesNonMarkdownAndMissingFiles() {
        val root = createTempDirectory("md-link-test-ignore").toFile()
        try {
            File(root, "image.png").writeText("png")

            assertNull(resolveMarkdownLinkFile("https://github.com/user/repo/blob/main/README.md", root))
            assertNull(resolveMarkdownLinkFile("http://example.com/test.md", root))
            assertNull(resolveMarkdownLinkFile("mailto:test@example.com", root))
            assertNull(resolveMarkdownLinkFile("#heading", root))
            assertNull(resolveMarkdownLinkFile("image.png", root))
            assertNull(resolveMarkdownLinkFile("Docs/Missing.md", root))
            assertNull(resolveMarkdownLinkFile("Docs/Help.md", null))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun normalizesExternalLinkUrls() {
        assertEquals("https://example.com", normalizeExternalLinkUrl("https://example.com"))
        assertEquals("mailto:a@b.com", normalizeExternalLinkUrl("mailto:a@b.com"))
        assertEquals("https://google.com", normalizeExternalLinkUrl("google.com"))
    }
}
