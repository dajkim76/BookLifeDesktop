package com.example.writer

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform