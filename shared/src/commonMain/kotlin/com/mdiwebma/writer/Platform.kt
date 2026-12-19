package com.mdiwebma.writer

interface Platform {
    val name: String
    val isMac: Boolean get() = false
}

expect fun getPlatform(): Platform