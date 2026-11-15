package com.mdiwebma.writer.document

actual fun createPlatformDocumentStorage(): DocumentStorage = InMemoryDocumentStorage()
