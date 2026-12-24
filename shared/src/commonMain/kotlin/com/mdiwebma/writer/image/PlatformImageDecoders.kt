package com.mdiwebma.writer.image

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.compose.setSingletonImageLoaderFactory
import coil3.decode.Decoder
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.crossfade
import coil3.svg.SvgDecoder

expect fun platformAvifHeifDecoderFactory(): Decoder.Factory?

expect fun platformImageDiskCache(): DiskCache?

private var singletonImageLoaderInstalled = false

/**
 * 다중 윈도우(메인 창 + 외부 마크다운 편집기 창)가 동시에 또는 순차적으로 열릴 때
 * Coil의 `setSingletonImageLoaderFactory`가 중복 호출되어 예외가 발생하는 것을 방지한다.
 */
@Composable
fun InstallWriterImageLoader() {
    val shouldInstall = remember {
        if (singletonImageLoaderInstalled) {
            false
        } else {
            singletonImageLoaderInstalled = true
            true
        }
    }
    if (shouldInstall) {
        setSingletonImageLoaderFactory { context ->
            createWriterImageLoader(context)
        }
    }
}

fun createWriterImageLoader(context: PlatformContext): ImageLoader {
    return ImageLoader.Builder(context)
        .components {
            platformAvifHeifDecoderFactory()?.let { add(it) }
            add(SvgDecoder.Factory(scaleToDensity = true))
        }
        .memoryCache {
            MemoryCache.Builder()
                .maxSizePercent(context, 0.25)
                .strongReferencesEnabled(true)
                .build()
        }
        .apply {
            platformImageDiskCache()?.let { cache ->
                diskCache { cache }
            }
        }
        .crossfade(false)
        .build()
}
