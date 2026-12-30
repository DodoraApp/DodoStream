package app.dodora.dodostream.shared

import app.dodora.dodostream.core.data.testing.AddonCall
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

/** Invented add-on answers for the collection flows. No real title, account or add-on is involved. */
class CollectionFixture {
    enum class Mode {
        Tabs,
        One,
        Nested,
        Rows,
        ItemsRows,
        RowStates,
        ShownRows,
        Paged,
        Empty,
        NotInstalled,
        EmptyPart,
        Failed,
        Loading,
    }

    /** What the collection says about itself. */
    enum class Header {
        None,

        /** A description, and artwork that cannot be loaded. */
        Broken,

        /** A long description and the pictures of the invented cinema, which also fill its parts. */
        Pictured,

        /** The same without a background and a logo. */
        Described,
    }

    var mode = Mode.Tabs
    var header = Header.None
    var failCatalog = true

    /** How many titles a part with pictures has. */
    var shownTitles = 14

    /** The name that the logo of the pictured collection says. */
    private val name get() = if (header == Header.Pictured) "Small Hours Ferry" else "Winter Lights"

    private val isShown get() = header == Header.Pictured || header == Header.Described

    val addon =
        ScriptedAddon("collection", Manifest) { call ->
            when {
                call.resource == "catalog" && call.id == "pick" -> AddonReply.Json(pick())
                call.resource == "catalog" -> catalog(call)
                call.resource == "meta" && call.id == COLLECTION_ID -> AddonReply.Json(meta())
                call.resource == "meta" -> AddonReply.Json("""{"meta":{"id":"${call.id}","type":"movie","name":"Title ${call.id}"}}""")
                else -> AddonReply.Status(404)
            }
        }

    private fun pick() =
        """{"metas":[{"id":"n1","type":"movie","name":"Northern Sky"},{"id":"c1","type":"collection","name":"$name","collection":{"sources":[{"type":"movie","catalogId":"first"}]}}]}"""

    private fun catalog(call: AddonCall): AddonReply =
        when {
            mode == Mode.Loading || (mode == Mode.RowStates && call.id == "first") -> AddonReply.Silence
            mode == Mode.Failed && failCatalog -> AddonReply.Status(500)
            (mode == Mode.RowStates && call.id == "second") || (mode == Mode.ShownRows && call.id == "third") -> AddonReply.Status(500)
            mode == Mode.EmptyPart || (mode == Mode.RowStates && call.id == "third") -> AddonReply.Json("""{"metas":[]}""")
            mode == Mode.Paged && call.extra["skip"] != null -> AddonReply.Status(500)
            mode == Mode.Paged -> AddonReply.Json(metas((1..PAGE).map { shaped(it) }))
            isShown -> AddonReply.Json(metas(shown(call.id)))
            else -> AddonReply.Json(titles(call.id))
        }

    private fun meta(): String {
        val words =
            when (header) {
                Header.None -> {
                    ""
                }

                Header.Broken -> {
                    ""","description":"Four invented films for a quiet evening","background":"https://artwork.test/collection-backdrop.jpg","logo":"https://artwork.test/collection-logo.png""""
                }

                Header.Pictured -> {
                    ""","description":"$LONG","background":"${Cinema.art("backdrop", "ferry")}","logo":"${Cinema.art("logo", "ferry")}""""
                }

                Header.Described -> {
                    ""","description":"$LONG""""
                }
            }
        return """{"meta":{"id":"$COLLECTION_ID","type":"collection","name":"$name"$words,"collection":${block()}}}"""
    }

    private fun block(): String =
        when (mode) {
            Mode.Empty -> {
                "{}"
            }

            Mode.NotInstalled -> {
                """{"sources":[{"type":"movie","catalogId":"first","addonId":"missing.collection"}]}"""
            }

            Mode.One, Mode.EmptyPart, Mode.Failed, Mode.Loading -> {
                """{"sources":[${source("first")}]}"""
            }

            Mode.Tabs -> {
                """{"sources":[${source("first", "First")},${source("second", "Second")}]}"""
            }

            Mode.Nested -> {
                """{"items":[${nested()}],"sources":[${source("first", "First")},${source("second", "Second")}]}"""
            }

            Mode.Rows -> {
                """{"layout":"rows","sources":[${source("first")},${source("second")},${source("third")},${source("fourth")}]}"""
            }

            Mode.ItemsRows -> {
                """{"layout":"rows","items":[${inlineItems()}],"sources":[${source("second")}]}"""
            }

            Mode.RowStates -> {
                """{"layout":"rows","sources":[${source("first", "First")},${source("second", "Second")},${source("third", "Third")}]}"""
            }

            Mode.ShownRows -> {
                """{"layout":"rows","items":[${nested()}],"sources":[${source("first", "Crossings")},${source("second", "Late shows")},${
                    source("third", "From the archive")
                }]}"""
            }

            Mode.Paged -> {
                """{"sources":[${source("paged")}]}"""
            }
        }

    private fun source(
        id: String,
        name: String? = null,
    ) = buildString {
        append("{\"type\":\"movie\",\"catalogId\":\"$id\"")
        if (name != null) append(",\"name\":\"$name\"")
        append("}")
    }

    private fun inlineItems(): String =
        (1..25).joinToString { number ->
            """{"id":"i$number","type":"movie","name":"Inline $number"}"""
        }

    private fun nested(): String =
        listOf("moth" to "Porch Light Nights", "neon" to "Rain Stories", "kite" to "Windless Days").joinToString { (art, name) ->
            val poster = if (isShown) ""","poster":"${Cinema.art("poster", art)}"""" else ""
            """{"id":"c-$art","type":"collection","name":"$name"$poster}"""
        }

    private fun metas(all: List<String>) = """{"metas":[${all.joinToString()}]}"""

    /** Titles with pictures; the first part of the rows has wide ones. */
    private fun shown(id: String): List<String> {
        val wide = mode == Mode.ShownRows && id == "first"
        val start = if (id == "first") 0 else 3
        return (0 until shownTitles).map { index ->
            val art = Art[(start + index) % Art.size]
            // The pictures repeat under further invented names.
            val further = index - Art.size
            val name =
                if (further < 0) {
                    Names[(start + index) % Art.size]
                } else {
                    MoreNames[further % MoreNames.size] + " ${further / MoreNames.size + 1}".takeIf { further >= MoreNames.size }.orEmpty()
                }
            val poster = Cinema.art(if (wide) "backdrop" else "poster", art)
            val shape = if (wide) ""","posterShape":"landscape"""" else ""
            val number = index + 1 + if (id == "first") 0 else shownTitles
            """{"id":"t$number","type":"movie","name":"$name","releaseInfo":"${2019 + index % 8}","poster":"$poster"$shape}"""
        }
    }

    private fun titles(id: String): String {
        val first = mapOf("first" to 1, "second" to 3, "third" to 5, "fourth" to 7).getValue(id)
        val repeated = if (id == "first") listOf(shaped(first)) else emptyList()
        // The first row of the rows has more titles than a row shows.
        val more = if (mode == Mode.Rows && id == "first") (101..120).map { shaped(it) } else emptyList()
        return metas((first..first + 1).map { shaped(it) } + more + repeated)
    }

    /** Square artwork belongs to its title; every other shape keeps the size of the grid. */
    private fun shaped(number: Int): String {
        val shape =
            when (number % 3) {
                1 -> ""","posterShape":"square""""
                2 -> ""","posterShape":"landscape""""
                else -> ""
            }
        return """{"id":"t$number","type":"movie","name":"Title $number"$shape}"""
    }

    private companion object {
        const val COLLECTION_ID = "c1"
        const val PAGE = 20
        const val LONG =
            "Films for the long nights: a ferry that carries one passenger too many, a house whose porch light never goes " +
                "out, and a glasshouse that somebody still heats. Watch them in any order, one at a time or all of them " +
                "before the thaw."
        val Art = listOf("ferry", "moth", "carto", "neon", "salt", "thunder", "glasshouse", "engine", "kite")
        val Names =
            listOf(
                "Small Hours Ferry",
                "Moth Season",
                "The Last Cartographer",
                "Neon Monsoon",
                "Salt & Static",
                "A Field Guide to Thunder",
                "Glasshouse Nine",
                "The Quiet Engine",
                "Kite Weather",
            )
        val MoreNames =
            listOf(
                "Paper Harbor",
                "The Long Thaw",
                "North Pier",
                "Tin Moon",
                "Lantern Road",
            )
        val Manifest =
            Json
                .parseToJsonElement(
                    """{"id":"test.collection","name":"Collection fixture","version":"1.0.0","types":["movie","collection"],
                "idPrefixes":["c","n","t"],"resources":["catalog","meta"],"catalogs":[
                {"type":"movie","id":"pick","name":"Pick"},
                {"type":"movie","id":"paged","name":"Paged","extra":[{"name":"genre","isRequired":true,"options":["All"]},{"name":"skip"}]}]}""",
                ).jsonObject
    }
}
