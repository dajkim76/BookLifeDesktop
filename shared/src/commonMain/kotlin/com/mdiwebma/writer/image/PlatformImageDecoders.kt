package com.mdiwebma.writer.image

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.decode.Decoder
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.crossfade
import coil3.svg.SvgDecoder

expect fun platformAvifHeifDecoderFactory(): Decoder.Factory?

expect fun platformImageDiskCache(): DiskCache?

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
