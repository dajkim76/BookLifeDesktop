package com.mdiwebma.writer

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SharedLogicDesktopTest {

    @Test
    fun example() {
        assertEquals(3, 1 + 2)
    }

    @Test
    fun testCoilNetworkImageLoading() = runBlocking {
        val context = PlatformContext.INSTANCE
        val imageLoader = ImageLoader.Builder(context).build()
        val request = ImageRequest.Builder(context)
            .data("https://raw.githubusercontent.com/JetBrains/compose-multiplatform/master/artwork/compose-logo.png")
            .build()

        val result = imageLoader.execute(request)
        println("Coil test result: $result")
        assertTrue(result is SuccessResult, "Image should be successfully loaded from network: $result")
    }

    @Test
    fun testCoilSvgLoading() {
        runBlocking {
            val context = PlatformContext.INSTANCE
            val imageLoader = ImageLoader.Builder(context).build()
            val svgContent = """<svg xmlns="http://www.w3.org/2000/svg" width="32" height="32"><rect width="32" height="32" fill="#3b82f6"/></svg>"""
            val tempFile = kotlin.io.path.createTempFile("coil-svg-test", ".svg").toFile()
            try {
                tempFile.writeText(svgContent)
                val fileResult = imageLoader.execute(
                    ImageRequest.Builder(context)
                        .data(tempFile)
                        .size(coil3.size.Size.ORIGINAL)
                        .build()
                )
                assertTrue(fileResult is SuccessResult, "SVG file should be decoded by Coil3: $fileResult")
                assertEquals(32, (fileResult as SuccessResult).image.width)
                assertEquals(32, fileResult.image.height)

                val base64Svg = java.util.Base64.getEncoder().encodeToString(svgContent.toByteArray())
                val dataUriResult = imageLoader.execute(
                    ImageRequest.Builder(context)
                        .data("data:image/svg+xml;base64,$base64Svg")
                        .build()
                )
                assertTrue(dataUriResult is SuccessResult, "SVG data URI should be decoded by Coil3: $dataUriResult")
            } finally {
                tempFile.delete()
            }
        }
    }
}
