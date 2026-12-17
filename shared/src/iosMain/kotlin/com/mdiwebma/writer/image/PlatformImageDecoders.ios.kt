package com.mdiwebma.writer.image

import coil3.decode.Decoder
import coil3.disk.DiskCache

actual fun platformAvifHeifDecoderFactory(): Decoder.Factory? = null

actual fun platformImageDiskCache(): DiskCache? = null
