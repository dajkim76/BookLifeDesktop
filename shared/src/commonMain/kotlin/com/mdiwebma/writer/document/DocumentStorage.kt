package com.mdiwebma.writer.document

interface DocumentStorage {
    fun readFile(path: String): String?
    fun writeFile(path: String, content: String): Boolean
    fun fileLastModified(path: String): Long? = null
    fun readDraft(draftFileName: String): String?
    fun writeDraft(draftFileName: String, content: String): Boolean
    fun deleteDraft(draftFileName: String)
    fun fileNameFromPath(path: String): String
}

class InMemoryDocumentStorage : DocumentStorage {
    private val files = mutableMapOf<String, String>()
    private val fileTimestamps = mutableMapOf<String, Long>()
    private val drafts = mutableMapOf<String, String>()
    private var clock = 0L

    override fun readFile(path: String): String? = files[path]

    override fun writeFile(path: String, content: String): Boolean {
        files[path] = content
        fileTimestamps[path] = ++clock
        return true
    }

    fun setFile(path: String, content: String, lastModified: Long) {
        files[path] = content
        fileTimestamps[path] = lastModified
        if (lastModified > clock) {
            clock = lastModified
        }
    }

    override fun fileLastModified(path: String): Long? = fileTimestamps[path]

    override fun readDraft(draftFileName: String): String? = drafts[draftFileName]

    override fun writeDraft(draftFileName: String, content: String): Boolean {
        drafts[draftFileName] = content
        return true
    }

    override fun deleteDraft(draftFileName: String) {
        drafts.remove(draftFileName)
    }

    override fun fileNameFromPath(path: String): String {
        val normalized = path.replace('\\', '/')
        val idx = normalized.lastIndexOf('/')
        return if (idx >= 0 && idx < normalized.length - 1) {
            normalized.substring(idx + 1)
        } else {
            normalized
        }
    }
}

expect fun createPlatformDocumentStorage(): DocumentStorage
