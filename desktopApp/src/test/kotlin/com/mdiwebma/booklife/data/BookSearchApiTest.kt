package com.mdiwebma.booklife.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BookSearchApiTest {

    @Test
    fun parseYes24ResponseHandlesNullContentDetailAndNullData() {
        val nullDetailJson = """
            {
              "success": true,
              "data": {
                "items": [
                  {
                    "title": "Walden",
                    "author": "Henry David Thoreau",
                    "publisher": "Penguin",
                    "publishDate": "20200102",
                    "isbn13": "9780140390445",
                    "cover": "https://example.com/walden.jpg",
                    "contentDetail": null,
                    "link": "https://example.com/walden"
                  }
                ]
              }
            }
        """.trimIndent()

        val items = BookSearchApi.parseYes24Response(nullDetailJson)
        assertEquals(1, items.size)
        assertEquals("Walden", items[0].title)
        assertEquals("2020-01-02", items[0].pubdate)
        assertEquals("", items[0].description)

        val nullDataJson = """{"success": true, "data": null}"""
        assertTrue(BookSearchApi.parseYes24Response(nullDataJson).isEmpty())

        val nullItemsJson = """{"success": true, "data": {"items": null}}"""
        assertTrue(BookSearchApi.parseYes24Response(nullItemsJson).isEmpty())
    }
}
