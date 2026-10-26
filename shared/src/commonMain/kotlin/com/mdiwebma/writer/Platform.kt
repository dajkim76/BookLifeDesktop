package com.mdiwebma.writer

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform