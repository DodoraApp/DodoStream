package app.dodora.dodostream.core.data.legacy

import app.dodora.dodostream.core.data.db.DatabaseTest
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.start.StartSettingsRepository
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.profile.PinCheck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** What the first start as an update of the old app (up to 0.12) takes over. The JSON is what that app wrote. */
class LegacyTakeoverTest : DatabaseTest() {
    private var content: LegacyContent = LegacyContent.None
    private var reads = 0

    private class Session(
        val takeover: LegacyTakeover,
        val profiles: ProfileStore,
        val store: UserStore,
    ) {
        val report get() = assertIs<Takeover.Taken>(takeover.state.value).report

        /** Name, place, users of each add-on, in order. */
        suspend fun addons(): List<Pair<String, List<String>>> =
            store.read {
                val names = profilesQueries.profiles().executeAsList().associate { it.id to it.name }
                addonQueriesQueries
                    .installedAddons()
                    .executeAsList()
                    .groupBy({ it.url }, { row -> names.getValue(row.profile_id).takeIf { row.enabled == 1L } })
                    .map { (url, users) -> url to users.filterNotNull() }
            }
    }

    /** One run of the app, from its start to its end. */
    private fun session(block: suspend Session.() -> Unit) =
        runBlocking {
            val job = SupervisorJob()
            val store = UserStore(drivers)
            val start = StartSettingsRepository(directory / "start.json", CoroutineScope(job + Dispatchers.IO))
            try {
                val storage = LegacyStorage { content.also { reads++ } }
                val takeover = LegacyTakeover(storage, store, start, { NOW_MILLIS })
                takeover.check()
                Session(takeover, ProfileStore(store, start) { NOW_MILLIS }, store).block()
                start.settings.filterNotNull().first()
            } finally {
                store.close()
                job.cancelAndJoin()
            }
        }

    private fun profile(
        id: String,
        lastUsedAt: Long,
        more: String = "",
    ) = """"$id":{"id":"$id","name":"${id.uppercase()}","createdAt":5,"lastUsedAt":$lastUsedAt$more}"""

    private fun profiles(vararg profiles: String) = """{"state":{"profiles":{${profiles.joinToString()}}},"version":0}"""

    private fun manifest(name: String) =
        """{"id":"$name","name":"$name","version":"1.0.0","types":["movie"],"resources":["stream"],"catalogs":[]}"""

    private fun addon(
        id: String,
        installedAt: Long,
        url: String = "https://$id.test/manifest.json",
        manifest: String = manifest(id),
    ) = """"$id":{"id":"$id","manifestUrl":"$url","manifest":$manifest,"installedAt":$installedAt}"""

    private fun addons(
        addons: List<String>,
        configs: String = "{}",
        orders: String = "{}",
    ) = """{"state":{"addons":{${addons.joinToString()}},"configsByProfile":$configs,"addonOrderByProfile":$orders},"version":3}"""

    private fun active(vararg ids: String) = ids.joinToString(",", "{", "}") { """"$it":{"isActive":true,"useCatalogsOnHome":false}""" }

    @Test
    fun `a new device goes straight to the setup and writes nothing`() {
        session {
            assertEquals(Takeover.Over, takeover.state.value)
            store.read { assertEquals(null, settingQueriesQueries.deviceSetting("legacy_takeover").executeAsOneOrNull()) }
        }
        content = LegacyContent.Found(profiles(), addons(emptyList()))
        session { assertEquals(Takeover.Over, takeover.state.value) }
        content = LegacyContent.Found(null, null)
        session { assertEquals(Takeover.Over, takeover.state.value) }
    }

    @Test
    fun `profiles keep name, order, avatar and PIN`() {
        content =
            LegacyContent.Found(
                profiles(
                    profile("old", 10, ""","avatarIcon":"rocket","avatarColor":"#2563eb","pin":"1234""""),
                    profile("new", 30, ""","avatarIcon":"trophy","avatarColor":"#F472B6","pin":"98765432""""),
                    profile("mid", 20, ""","avatarIcon":"unknown""""),
                ),
                null,
            )
        session {
            assertEquals(
                listOf(TakenProfile("NEW", "crown:pink", true), TakenProfile("OLD", "rocket:blue"))
                    .let { listOf(it[0], TakenProfile("MID", "cat:green"), it[1]) },
                report.profiles,
            )
            takeover.confirm()
            profiles.load()
            val all = checkNotNull(profiles.profiles.value).all
            assertEquals(listOf("NEW", "MID", "OLD"), all.map { it.name })
            assertEquals(listOf(true, false, true), all.map { it.locked })
            assertEquals(listOf(30L, 20L, 10L), all.map { it.lastUsedAt })
            assertEquals(Avatar.stored("rocket:blue"), all[2].avatar)
            assertEquals(PinCheck.Right, profiles.checkPin(all[0].id, "9876"))
            assertEquals(PinCheck.Right, profiles.checkPin(all[2].id, "1234"))
            assertIs<PinCheck.Wrong>(profiles.checkPin(all[2].id, "4321"))
        }
    }

    @Test
    fun `every avatar of the old app has a counterpart`() {
        // Only the first icon and the greens may become what an unknown one becomes.
        assertEquals(listOf("person"), OLD_ICONS.filter { legacyAvatar(it, null).key == "cat:green" })
        assertEquals(3, OLD_COLORS.count { legacyAvatar(null, it).key == "cat:green" })
    }

    @Test
    fun `add-ons follow whoever watched last and stay with those who used them`() {
        content =
            LegacyContent.Found(
                profiles(profile("a", 10), profile("b", 20)),
                addons(
                    listOf(addon("one", 1), addon("two", 2), addon("three", 3), addon("four", 4)),
                    configs = """{"a":${active(
                        "one",
                        "two",
                    )},"b":{"three":{"isActive":true},"one":{"isActive":false}},"gone":${active("four")}}""",
                    orders = """{"a":["two","one"],"b":["three","one"]}""",
                ),
            )
        session {
            assertEquals(listOf("three", "one", "two", "four"), report.addons)
            assertEquals(
                listOf("three" to listOf("B"), "one" to listOf("A"), "two" to listOf("A"), "four" to emptyList()),
                addons().map { (url, users) -> url.substringAfter("//").substringBefore(".test") to users },
            )
            // So the next step of the start asks for the present manifests.
            assertEquals(3, store.read { addonQueriesQueries.oldManifests(NOW_MILLIS - 1).executeAsList() }.size)
        }
    }

    @Test
    fun `without a choice for each profile everybody uses all add-ons`() {
        content =
            LegacyContent.Found(
                profiles(profile("a", 10), profile("b", 20)),
                """{"state":{"addons":{"one":{"id":"one","manifestUrl":"https://one.test/manifest.json",
                    "manifest":${manifest("one")},"installedAt":1,"useCatalogsOnHome":true}}},"version":0}""",
            )
        session { assertEquals(listOf("https://one.test/manifest.json" to listOf("B", "A")), addons()) }
    }

    @Test
    fun `addresses are brought into one form and one address comes once`() {
        content =
            LegacyContent.Found(
                profiles(profile("a", 10), profile("b", 5)),
                addons(
                    listOf(addon("one", 1, "stremio://one.test/manifest.json"), addon("same", 2, "https://one.test/manifest.json")),
                    configs = """{"a":${active("one")},"b":${active("same")}}""",
                ),
            )
        session {
            assertEquals(listOf("https://one.test/manifest.json" to listOf("A", "B")), addons())
            assertEquals(listOf("one"), report.addons)
        }
    }

    @Test
    fun `damaged entries are named and do not hold up the others`() {
        content =
            LegacyContent.Found(
                profiles(profile("a", 10), """"broken":7""", """"bare":{"name":"  ","createdAt":"x","lastUsedAt":null}"""),
                addons(
                    listOf(
                        addon("good", 1),
                        addon("address", 2, url = "nowhere at all"),
                        addon("empty", 3, manifest = "null"),
                        addon("list", 4, manifest = """{"name":"List","types":{"a":1}}"""),
                        """"number":5""",
                    ),
                ),
            )
        session {
            assertEquals(listOf("A", "Profile 2"), report.profiles.map { it.name })
            assertEquals(listOf("good"), report.addons)
            assertEquals(setOf("address", "empty", "List", "number"), report.lostAddons.toSet())
        }
    }

    @Test
    fun `profiles come along when the add-ons are damaged`() {
        content = LegacyContent.Found(profiles(profile("a", 10)), """{"state":{"addons":{"one"""")
        session {
            assertEquals(1, report.profiles.size)
            assertTrue(report.addonsUnreadable)
            assertEquals(emptyList(), addons())
        }
    }

    @Test
    fun `damaged profiles are said and tried again until there is a new one`() {
        for (damaged in listOf(
            LegacyContent.Unreadable,
            LegacyContent.Found("""{"state":{"prof""", null),
            LegacyContent.Found("[]", null),
        )) {
            content = damaged
            session {
                assertEquals(Takeover.Failed, takeover.state.value)
                takeover.confirm()
                assertEquals(Takeover.Over, takeover.state.value)
            }
        }
        session {
            takeover.confirm()
            profiles.load()
            val _ = profiles.create("Mia", Avatar.stored("cat:green"))
        }
        session { assertEquals(Takeover.Over, takeover.state.value) }
    }

    @Test
    fun `the page stays until somebody has seen it, and everything is taken once`() {
        content = LegacyContent.Found(profiles(profile("a", 10)), addons(listOf(addon("one", 1))))
        session { assertEquals(listOf("A"), report.profiles.map { it.name }) }
        // The app was closed before the user pressed Continue.
        session {
            assertEquals(listOf("A") to listOf("one"), report.profiles.map { it.name } to report.addons)
            assertEquals(1, store.read { profilesQueries.profiles().executeAsList() }.size)
            takeover.confirm()
        }
        session {
            assertEquals(Takeover.Over, takeover.state.value)
            profiles.load()
            // Whoever deletes the last profile starts anew and does not get the old ones again.
            profiles.delete(checkNotNull(profiles.profiles.value).all.single().id)
        }
        session { assertEquals(Takeover.Over, takeover.state.value) }
        assertEquals(1, reads)
    }
}

/** Every avatar icon a profile of the old app can have. */
private val OLD_ICONS =
    listOf(
        "person",
        "person-circle",
        "happy",
        "heart",
        "star",
        "sparkles",
        "balloon",
        "gift",
        "ribbon",
        "diamond",
        "trophy",
        "game-controller",
        "rocket",
        "pizza",
        "flame",
        "flower",
        "ice-cream",
        "musical-notes",
        "paw",
        "leaf",
        "camera",
        "bicycle",
        "planet",
        "moon",
        "sunny",
        "snow",
        "umbrella",
        "cafe",
        "fish",
        "bug",
        "rose",
        "brush",
        "color-palette",
        "chatbubble-ellipses",
        "bonfire",
    )

/** Every avatar color a profile of the old app can have. */
private val OLD_COLORS =
    listOf(
        "#FF4D6D",
        "#FF6B6B",
        "#E11D48",
        "#FF7A59",
        "#FFA94D",
        "#F97316",
        "#FFD166",
        "#F7DC6F",
        "#FBBF24",
        "#34D399",
        "#4ADE80",
        "#22C55E",
        "#2DD4BF",
        "#14B8A6",
        "#22D3EE",
        "#38BDF8",
        "#0EA5E9",
        "#60A5FA",
        "#3B82F6",
        "#2563EB",
        "#6366F1",
        "#4F46E5",
        "#A78BFA",
        "#7C3AED",
        "#C084FC",
        "#F472B6",
        "#FB7185",
        "#EC4899",
        "#94A3B8",
        "#AAB7B8",
    )
