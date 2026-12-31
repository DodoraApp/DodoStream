package app.dodora.dodostream.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CollectionTest {
    @Test
    fun `a block marks preview and detail as a collection even when empty`() {
        val preview = DodoJson.decodeFromString(MetaPreview.serializer(), """{"id":"one","type":"movie","collection":{}}""")
        val detail = DodoJson.decodeFromString(MetaDetail.serializer(), """{"id":"one","type":"movie","collection":{}}""")
        assertTrue(preview.isCollection)
        assertTrue(detail.isCollection)
        val block = assertNotNull(preview.collection)
        assertEquals(CollectionBlock(), block)
        assertEquals(block, detail.toPreview().collection)
        assertTrue(block.showAll == true)
        assertEquals(CollectionLayout.Tabs, block.effectiveLayout)
        assertNull(block.merge)
    }

    @Test
    fun `the type marks a collection in any case`() {
        assertTrue(MetaPreview(type = "Collection").isCollection)
        assertTrue(MetaDetail(type = "COLLECTION").isCollection)
        assertFalse(MetaPreview(type = "movie").isCollection)
        assertFalse(MetaDetail(type = "series").isCollection)
    }

    @Test
    fun `wrong collection values are dropped field by field`() {
        val preview =
            DodoJson.decodeFromString(
                MetaPreview.serializer(),
                """
                {
                  "id":"one",
                  "type":"movie",
                  "name":"Invented title",
                  "collection":{
                    "items":[
                      {"id":"film","type":"movie","name":"Film","genres":"wrong"},
                      {"id":"nested","type":"collection","collection":{}},
                      "wrong",
                      null
                    ],
                    "sources":[
                      {"type":"movie","catalogId":"films","genre":"Drama","addonId":"example.one","name":"Films"},
                      {"type":"series","catalogId":"shows","genre":7,"addonId":{},"name":false},
                      {"type":"movie"},
                      {"catalogId":"films"},
                      {"type":7,"catalogId":"films"},
                      {"type":"movie","catalogId":false},
                      "wrong"
                    ],
                    "layout":"wrong",
                    "showAll":"wrong",
                    "merge":"wrong",
                    "shuffle":{}
                  }
                }
                """.trimIndent(),
            )
        assertEquals("Invented title", preview.name)
        val block = assertNotNull(preview.collection)
        assertEquals(listOf("film", "nested"), block.items.map { it.id })
        assertNull(block.items.first().genres)
        assertTrue(block.items[1].isCollection)
        assertEquals(
            listOf(
                CollectionSource("movie", "films", "Drama", "example.one", "Films"),
                CollectionSource("series", "shows"),
            ),
            block.sources,
        )
        assertNull(block.layout)
        assertNull(block.showAll)
        assertNull(block.merge)
        assertNull(block.shuffle)
    }

    @Test
    fun `collection items without an ID are left out and their siblings remain`() {
        val preview =
            DodoJson.decodeFromString(
                MetaPreview.serializer(),
                """
                {
                  "id":"one",
                  "type":"collection",
                  "collection":{
                    "items":[
                      {"id":"film","type":"movie","name":"Film"},
                      {"type":"movie","name":"Missing ID"},
                      {"id":" ","type":"movie","name":"Blank ID"},
                      {
                        "id":"nested",
                        "type":"collection",
                        "name":"Nested",
                        "collection":{
                          "items":[
                            {"type":"movie","name":"Nested missing ID"},
                            {"id":"nested-film","type":"movie","name":"Nested film"}
                          ]
                        }
                      },
                      {"id":"","type":"collection","name":"Blank collection ID","collection":{}}
                    ]
                  }
                }
                """.trimIndent(),
            )

        val items = assertNotNull(preview.collection).items
        assertEquals(listOf("film", "nested"), items.map { it.id })
        assertEquals(listOf("Film", "Nested"), items.map { it.name })
        assertEquals(listOf("nested-film"), items[1].collection?.items?.map { it.id })
    }

    @Test
    fun `a wrong collection value does not take the title with it`() {
        val preview =
            DodoJson.decodeFromString(
                MetaPreview.serializer(),
                """{"id":"one","type":"movie","name":"Still here","collection":"wrong"}""",
            )
        assertEquals("Still here", preview.name)
        assertNull(preview.collection)
        assertFalse(preview.isCollection)
    }

    @Test
    fun `older collections show an ISO datetime as its year`() {
        assertEquals("2024", olderCollectionReleaseInfo("2024-10-11T00:00:00.000Z"))
    }

    @Test
    fun `older collections leave a plain release year untouched`() {
        assertEquals("2024", olderCollectionReleaseInfo("2024"))
    }

    @Test
    fun `older collections leave an unreadable release date untouched`() {
        assertEquals("not a date", olderCollectionReleaseInfo("not a date"))
    }

    @Test
    fun `present values survive a serialization round trip`() {
        val original =
            MetaDetail(
                id = "one",
                type = "collection",
                collection =
                    CollectionBlock(
                        items = listOf(MetaPreview(id = "film", type = "movie", name = "Film")),
                        sources = listOf(CollectionSource("movie", "films", "Drama", "example.one", "Films")),
                        layout = CollectionLayout.Rows,
                        showAll = false,
                        merge = CollectionMerge.Interleaved,
                        shuffle = true,
                    ),
            )
        val encoded = DodoJson.encodeToString(MetaDetail.serializer(), original)
        assertEquals(original, DodoJson.decodeFromString(MetaDetail.serializer(), encoded))
    }

    private fun olderCollectionReleaseInfo(released: String): String? =
        MetaDetail(
            id = "collection",
            type = "movie",
            videos = listOf(MetaVideo(id = "film", released = released)),
        ).olderCollectionBlock(fromCollectionCatalog = true)?.items?.single()?.releaseInfo
}
