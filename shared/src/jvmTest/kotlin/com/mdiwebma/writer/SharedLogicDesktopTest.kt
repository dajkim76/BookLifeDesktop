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
}
