package com.mdiwebma.booklife.data

import com.mdiwebma.booklife.config.BookLifeProxyAuthMaterial
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.xml.parsers.DocumentBuilderFactory

enum class BookSearchProvider(val label: String) {
    KAKAO("카카오"),
    YES24("YES24"),
    NATIONAL_LIBRARY("국립도서관"),
    GOOGLE("Google"),
    OPEN_LIBRARY("Open Library"),
}

class OpenLibraryQueryTooShortException : IllegalArgumentException("Open Library query must be at least 3 characters.")

object BookSearchApi {
    private const val PROXY_HOST = "bookline-api-proxy.kimdaejeong.workers.dev"
    private const val PROXY_BASE_URL = "https://$PROXY_HOST/"
    private const val HEADER_TIMESTAMP = "X-Timestamp"
    private const val HEADER_SIGNATURE = "X-Signature"
    private val HEX_CHARS = "0123456789abcdef".toCharArray()

    private val json = Json { ignoreUnknownKeys = true }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(ProxyAuthInterceptor(PROXY_HOST))
        .build()

    suspend fun search(provider: BookSearchProvider, query: String): Result<List<BookItemData>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = query.trim()
                if (trimmed.isEmpty()) return@runCatching emptyList()
                when (provider) {
                    BookSearchProvider.KAKAO -> searchKakao(trimmed)
                    BookSearchProvider.YES24 -> searchYes24(trimmed)
                    BookSearchProvider.NATIONAL_LIBRARY -> searchNationalLibrary(trimmed)
                    BookSearchProvider.GOOGLE -> searchGoogle(trimmed)
                    BookSearchProvider.OPEN_LIBRARY -> searchOpenLibrary(trimmed)
                }
            }
        }

    private fun searchKakao(query: String): List<BookItemData> {
        val url = "${PROXY_BASE_URL}kakao/book".toHttpUrl().newBuilder()
            .addQueryParameter("size", "50")
            .addQueryParameter("query", query)
            .build()
        val body = executeGet(url.toString())
        val root = json.parseToJsonElement(body) as? JsonObject ?: return emptyList()
        val docs = root["documents"] as? JsonArray ?: return emptyList()
        return docs.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val authors = (obj["authors"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }?.joinToString(", ").orEmpty()
            val datetime = obj["datetime"]?.jsonPrimitive?.contentOrNull.orEmpty()
            BookItemData(
                title = stripHtml(obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()),
                author = authors,
                publisher = obj["publisher"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                pubdate = if (datetime.length >= 10) datetime.substring(0, 10) else datetime,
                isbn = obj["isbn"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                image = obj["thumbnail"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                description = stripHtml(obj["contents"]?.jsonPrimitive?.contentOrNull.orEmpty()),
                link = obj["url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            )
        }
    }

    private fun searchYes24(query: String): List<BookItemData> {
        val url = "${PROXY_BASE_URL}yes24/goods/itemList".toHttpUrl().newBuilder()
            .addQueryParameter("category", "BOOK")
            .addQueryParameter("pageSize", "50")
            .addQueryParameter("detail", "Y")
            .addQueryParameter("query", query)
            .build()
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (resp.code == 404 && raw.contains("SEARCH_001")) return emptyList()
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return parseYes24Response(raw)
        }
    }

    internal fun parseYes24Response(raw: String): List<BookItemData> {
        val root = json.parseToJsonElement(raw) as? JsonObject ?: return emptyList()
        if (root["success"]?.jsonPrimitive?.booleanOrNull == false) {
            error(root["message"]?.jsonPrimitive?.contentOrNull ?: "YES24 search failed")
        }
        val dataObj = root["data"] as? JsonObject ?: return emptyList()
        val items = dataObj["items"] as? JsonArray ?: return emptyList()
        return items.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val rawDate = obj["publishDate"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val pubdate = if (rawDate.length == 8 && rawDate.all(Char::isDigit)) {
                "${rawDate.substring(0, 4)}-${rawDate.substring(4, 6)}-${rawDate.substring(6, 8)}"
            } else {
                rawDate
            }
            val isbn13 = obj["isbn13"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            val isbn10 = obj["isbn10"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val contentDetail = obj["contentDetail"] as? JsonObject
            val intro = contentDetail?.get("bookIntroduction")?.jsonPrimitive?.contentOrNull
                ?.replace("\r\n", "\n")?.trim().orEmpty()
            BookItemData(
                title = stripHtml(obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()),
                author = obj["author"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                publisher = obj["publisher"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                pubdate = pubdate,
                isbn = isbn13 ?: isbn10,
                image = obj["cover"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                description = stripHtml(intro),
                link = obj["link"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            )
        }
    }

    private fun searchNationalLibrary(query: String): List<BookItemData> {
        val url = "${PROXY_BASE_URL}nl/search.do".toHttpUrl().newBuilder()
            .addQueryParameter("apiType", "xml")
            .addQueryParameter("pageSize", "30")
            .addQueryParameter("kwd", query)
            .addQueryParameter("category", "도서")
            .build()
        val xml = executeGet(url.toString())
        if (xml.isBlank()) return emptyList()
        val document = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(InputSource(StringReader(xml)))
        val itemNodes = document.getElementsByTagName("item")
        val items = mutableListOf<BookItemData>()
        for (i in 0 until itemNodes.length) {
            val el = itemNodes.item(i) as? Element ?: continue
            val title = stripHtml(el.childText("title_info"))
            if (title.isBlank()) continue
            val pubInfo = stripHtml(el.childText("pub_info"))
            items.add(
                BookItemData(
                    title = title,
                    author = stripHtml(el.childText("author_info")),
                    publisher = pubInfo,
                    pubdate = el.childText("pub_year_info"),
                    isbn = el.childText("isbn"),
                    image = sanitizeNlImageUrl(el.childText("image_url")),
                    description = "",
                    link = buildNlDetailUrl(el.childText("detail_link")),
                ),
            )
        }
        return items
    }

    private fun Element.childText(tagName: String): String {
        val nodes = getElementsByTagName(tagName)
        if (nodes.length == 0) return ""
        return nodes.item(0).textContent?.trim().orEmpty()
    }

    private fun buildNlDetailUrl(detailLink: String): String {
        val trimmed = detailLink.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        return "https://www.nl.go.kr/" + trimmed.trimStart('/')
    }

    private fun sanitizeNlImageUrl(imageUrl: String): String {
        val trimmed = imageUrl.trim()
        if (trimmed.isEmpty()) return ""
        val withoutTrailingSlash = trimmed.trimEnd('/')
        if (withoutTrailingSlash == "http://cover.nl.go.kr" || withoutTrailingSlash == "https://cover.nl.go.kr") {
            return ""
        }
        return trimmed
    }

    private fun searchGoogle(query: String): List<BookItemData> {
        val url = "${PROXY_BASE_URL}google/books/v1/volumes".toHttpUrl().newBuilder()
            .addQueryParameter("maxResults", "40")
            .addQueryParameter("q", query)
            .build()
        val body = executeGet(url.toString())
        val root = json.parseToJsonElement(body) as? JsonObject ?: return emptyList()
        val items = root["items"] as? JsonArray ?: return emptyList()
        return items.mapNotNull { el ->
            val vol = (el as? JsonObject)?.get("volumeInfo") as? JsonObject ?: return@mapNotNull null
            val authors = (vol["authors"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }?.joinToString(", ").orEmpty()
            val image = (vol["imageLinks"] as? JsonObject)?.get("thumbnail")?.jsonPrimitive?.contentOrNull
                ?.replace("http://", "https://").orEmpty()
            val isbn = (vol["industryIdentifiers"] as? JsonArray)?.firstNotNullOfOrNull { idEl ->
                val idObj = idEl as? JsonObject ?: return@firstNotNullOfOrNull null
                val type = idObj["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (type.startsWith("ISBN")) idObj["identifier"]?.jsonPrimitive?.contentOrNull else null
            }.orEmpty()
            BookItemData(
                title = stripHtml(vol["title"]?.jsonPrimitive?.contentOrNull ?: "Untitled"),
                author = authors,
                publisher = vol["publisher"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                pubdate = vol["publishedDate"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                isbn = isbn,
                image = image,
                description = stripHtml(vol["description"]?.jsonPrimitive?.contentOrNull.orEmpty()),
                link = vol["canonicalVolumeLink"]?.jsonPrimitive?.contentOrNull
                    ?: vol["infoLink"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            )
        }
    }

    private fun searchOpenLibrary(query: String): List<BookItemData> {
        if (query.length <= 2) {
            throw OpenLibraryQueryTooShortException()
        }
        val url = "https://openlibrary.org/search.json".toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("limit", "40")
            .build()
        val request = Request.Builder().url(url).get().build()
        val body = client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                if ((resp.code == 400 || resp.code == 422) &&
                    (raw.contains("too short", ignoreCase = true) || raw.contains("at least 3", ignoreCase = true))
                ) {
                    throw OpenLibraryQueryTooShortException()
                }
                error("HTTP ${resp.code}")
            }
            raw
        }
        val root = json.parseToJsonElement(body) as? JsonObject ?: return emptyList()
        val docs = root["docs"] as? JsonArray ?: return emptyList()
        return docs.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val title = obj["title"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val authors = (obj["author_name"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }?.joinToString(", ").orEmpty()
            val publisher = (obj["publisher"] as? JsonArray)?.firstOrNull()?.jsonPrimitive?.contentOrNull.orEmpty()
            val year = obj["first_publish_year"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val isbn = (obj["isbn"] as? JsonArray)?.firstOrNull()?.jsonPrimitive?.contentOrNull.orEmpty()
            val coverId = obj["cover_i"]?.jsonPrimitive?.contentOrNull
            val image = if (!coverId.isNullOrBlank()) "https://covers.openlibrary.org/b/id/$coverId-M.jpg" else ""
            val key = obj["key"]?.jsonPrimitive?.contentOrNull.orEmpty()
            BookItemData(
                title = title,
                author = authors,
                publisher = publisher,
                pubdate = year,
                isbn = isbn,
                image = image,
                description = "",
                link = if (key.isNotBlank()) "https://openlibrary.org$key" else "",
            )
        }
    }

    private fun executeGet(url: String): String {
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return body
        }
    }

    private fun stripHtml(raw: String): String = raw
        .replace(Regex("<[^>]+>"), "")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .trim()

    private class ProxyAuthInterceptor(
        private val targetHost: String,
    ) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            if (request.url.host != targetHost) return chain.proceed(request)
            val keyBytes = BookLifeProxyAuthMaterial.copyKeyBytes()
            if (keyBytes.isEmpty()) return chain.proceed(request)
            val timestamp = System.currentTimeMillis() / 1000L
            val pathAndQuery = if (request.url.encodedQuery != null) {
                "${request.url.encodedPath}?${request.url.encodedQuery}"
            } else {
                request.url.encodedPath
            }
            val payload = "${request.method}\n$pathAndQuery\n$timestamp"
            val signature = try {
                val mac = Mac.getInstance("HmacSHA256")
                mac.init(SecretKeySpec(keyBytes, "HmacSHA256"))
                toHex(mac.doFinal(payload.toByteArray(StandardCharsets.UTF_8)))
            } finally {
                keyBytes.fill(0)
            }
            val signed = request.newBuilder()
                .header(HEADER_TIMESTAMP, timestamp.toString())
                .header(HEADER_SIGNATURE, signature)
                .build()
            return chain.proceed(signed)
        }

        private fun toHex(bytes: ByteArray): String {
            val chars = CharArray(bytes.size * 2)
            for (i in bytes.indices) {
                val v = bytes[i].toInt() and 0xFF
                chars[i * 2] = HEX_CHARS[v ushr 4]
                chars[i * 2 + 1] = HEX_CHARS[v and 0x0F]
            }
            return String(chars)
        }
    }
}
