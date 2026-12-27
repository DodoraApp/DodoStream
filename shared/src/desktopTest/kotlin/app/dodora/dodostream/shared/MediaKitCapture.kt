package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasRequestFocusAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.home.HomeLayoutStore
import app.dodora.dodostream.core.data.library.ListStore
import app.dodora.dodostream.core.data.library.TitleRepository
import app.dodora.dodostream.core.data.platform.AppChannel
import app.dodora.dodostream.core.data.playback.PlaybackEvent
import app.dodora.dodostream.core.data.playback.PlaybackRecorder
import app.dodora.dodostream.core.data.playback.PlaybackReporter
import app.dodora.dodostream.core.data.playback.PlayedItem
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.stremio.StremioQueries
import app.dodora.dodostream.core.data.testing.AddonCall
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.FakeSimkl
import app.dodora.dodostream.core.data.testing.FakeTrakt
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.chapters.ChapterMark
import app.dodora.dodostream.core.model.library.PlaybackKind
import app.dodora.dodostream.core.model.library.TitleSource
import app.dodora.dodostream.core.model.library.titleKindOf
import app.dodora.dodostream.core.model.library.toTitleAnswer
import app.dodora.dodostream.core.model.rules.HomeRowId
import app.dodora.dodostream.core.model.rules.HomeRowKeys
import app.dodora.dodostream.shared.feature.player.SimulatedStream
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okio.FileSystem
import org.junit.Assume.assumeTrue
import org.koin.core.context.GlobalContext
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.net.URI
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * Pictures of the real app for README and announcements, with the titles of `packages/test-addons` in print size. It is no
 * check and runs only when `DODO_MEDIA_KIT` names the folder with `artwork/` (from `scripts/media-kit-artwork.ts`) and the
 * test add-ons `main` and `live` are running.
 * One class for each device, so that they run side by side.
 */
@OptIn(ExperimentalTestApi::class)
abstract class MediaKitCapture : AppTest() {
    private val folder = System.getenv("DODO_MEDIA_KIT")?.let(::File)

    override val addons by lazy {
        ScriptedAddons(
            if (folder ==
                null
            ) {
                emptyList()
            } else {
                listOf(running("lantern", MAIN), running("onair", LIVE), harbour(), extras())
            },
            // Both answer for the same host: the account on the page of the connections, the titles everywhere else.
            if (withAccounts) listOf(trakt, simkl) else emptyList(),
        )
    }

    // Stand-ins for the services: nothing is sent to the real ones.
    private val trakt = FakeTrakt(nowMillis = { NOW_MILLIS + elapsed() }, elapsedMillis = { elapsed() }).apply { userName = "mia" }
    private val simkl = FakeSimkl(nowMillis = { NOW_MILLIS + elapsed() }, elapsedMillis = { elapsed() }).apply { userName = "mia" }
    override val traktClientId = "kit"
    override val simklClientId = "kit"

    protected var withAccounts = false

    /** The app starts for the first time. */
    protected var isNew = false
    protected var withList = false
    protected var withHistory = false
    protected var withDownloads = false

    /** One of the downloaded films has been started. */
    protected var withStartedDownload = false
    protected var withChannels = false

    /** An anime has been started, and the question about AniSkip is answered. */
    protected var withAnime = false

    /** Home is not as it came: rows moved, renamed and hidden. */
    protected var withOwnHome = false

    /** The profile of Mia asks for a PIN. */
    protected var withPin = false

    /** A running add-on, except that its pictures come from the folder in full size and its streams are short and tidy. */
    private fun running(
        name: String,
        server: String,
    ) = ScriptedAddon(name, DodoJson.parseToJsonElement(ask(server, "/manifest.json")).jsonObject) { call ->
        when (call.resource) {
            "stream" -> AddonReply.Json(streams(call, "Lantern Row", listOf("4K HDR" to "2160p · 5.1", "1080p" to "1080p · Stereo")))
            "subtitles" -> AddonReply.Json("""{"subtitles":[]}""")
            "meta" -> AddonReply.Json(withImdbId(ask(server, call.path)))
            else -> AddonReply.Json(ask(server, call.path))
        }
    }

    /** The add-on names its titles in a way of its own, but Trakt goes by the IMDb ID. */
    private fun withImdbId(answer: String): String {
        val json = DodoJson.parseToJsonElement(answer).jsonObject
        val meta = json["meta"]?.jsonObject ?: return answer
        val id = meta["id"]?.jsonPrimitive?.content?.let(::imdbOf) ?: return answer
        return buildJsonObject {
            put(
                "meta",
                buildJsonObject {
                    meta.forEach { (name, value) -> put(name, value) }
                    put("imdb_id", id)
                    putJsonObject("app_extras") { put("certification", "12") }
                },
            )
        }.toString()
    }

    /** What Trakt says without an account. The titles are those of the add-ons, the numbers are invented like them. */
    private fun extras() =
        ScriptedAddon("trakt", buildJsonObject { put("id", "trakt") }, host = "api.trakt.tv") { call ->
            val isMovie = call.path.startsWith("/movies/")
            AddonReply.Json(
                when {
                    call.path.endsWith("/ratings") -> if (isMovie) FILM_RATINGS else SERIES_RATINGS
                    call.path.endsWith("/related") -> (if (isMovie) SimilarFilms else SimilarSeries).map(::known).toString()
                    call.path.endsWith("/popular") -> FILM_SERIES
                    call.path.startsWith("/lists/") -> FilmSeries.map { buildJsonObject { put("movie", known(it)) } }.toString()
                    else -> """{"network":"Skerry One","status":"returning series"}"""
                },
            )
        }

    private fun known(slug: String) =
        buildJsonObject {
            val meta = DodoJson.parseToJsonElement(ask(MAIN, "/meta/movie/dodo:$slug.json")).jsonObject.getValue("meta").jsonObject
            val year = meta.getValue("releaseInfo").jsonPrimitive.content.take(4)
            put("title", meta.getValue("name"))
            put("year", year.toInt())
            put("released", "$year-01-01")
            putJsonObject("ids") { put("imdb", imdbOf("dodo:$slug")) }
            putJsonObject("images") {
                putJsonArray("poster") { add(File(folder, "artwork/poster/$slug.jpg").canonicalFile.toURI().toString()) }
            }
        }

    /** Of no real title, always the same one for a name, and one the manifest of the add-on answers for. */
    private fun imdbOf(id: String) = if (id.startsWith("dodo:")) "tt99999${id.hashCode().mod(100_000).toString().padStart(5, '0')}" else id

    /** A second add-on, which has nothing but streams. */
    private fun harbour() =
        ScriptedAddon(
            "harbour",
            buildJsonObject {
                put("id", "kit.harbour")
                put("name", "Harbour Archive")
                put("version", "1.0.0")
                putJsonArray("types") { listOf("movie", "series").forEach { add(it) } }
                putJsonArray("resources") { add("stream") }
                putJsonArray("catalogs") {}
            },
        ) { call ->
            AddonReply.Json(streams(call, "Harbour Archive", listOf("1080p" to "1080p · 5.1", "720p" to "720p · Stereo")))
        }

    private fun streams(
        call: AddonCall,
        addon: String,
        sizes: List<Pair<String, String>>,
    ) = buildJsonObject {
        putJsonArray("streams") {
            sizes.forEach { (size, facts) ->
                add(
                    buildJsonObject {
                        put("name", "$addon\n$size")
                        put("description", "$facts\nEnglish, German, Spanish")
                        put("url", if (call.type in listOf("movie", "series")) FILM else CHANNEL)
                    },
                )
            }
        }
    }.toString()

    private fun ask(
        server: String,
        path: String,
    ): String =
        Picture.replace(URI("$server$path").toURL().readText()) { match ->
            val file =
                listOf(File(folder, "artwork"), File("../packages/test-addons/assets"))
                    .map { File(it, match.groupValues[1]) }
                    .find { it.exists() }
            file?.canonicalFile?.toURI()?.toString() ?: match.value
        }

    override suspend fun prepare() {
        if (isNew) return
        val profile = ProfileId(1)
        install(profile, "lantern", "harbour")
        if (withChannels) install(profile, "onair")
        GlobalContext.get().get<SettingsStore>().setAsksTrakt(true)
        Watched.forEachIndexed { index, item -> play(item, NOW_MILLIS - (Watched.size - index) * 60_000L) }
        val koin = GlobalContext.get()
        if (withHistory) Seen.forEach { (hours, item) -> play(item, NOW_MILLIS - hours.hours.inWholeMilliseconds) }
        if (withList) {
            Listed.forEachIndexed { index, (type, slug) ->
                ListStore(koin.get()) { NOW_MILLIS - index * 60_000L }.add(know(type, "dodo:$slug"))
            }
        }
        if (withAnime) {
            play(Anime, NOW_MILLIS)
            koin.get<SettingsStore>().setAsksAniSkip(false)
        }
        if (withOwnHome) arrangeHome(profile, koin.get())
        if (withPin) koin.get<ProfileStore>().setPin(profile, "5528")
        if (withStartedDownload) play(Item("movie", "a-quiet-orbit", 109, 0.45), NOW_MILLIS)
        if (withDownloads) {
            // The app would start on the ones that wait.
            unmetered.value = false
            fillDownloads(koin.get())
        }
    }

    private suspend fun arrangeHome(
        profile: ProfileId,
        layouts: HomeLayoutStore,
    ) {
        val rows =
            listOf(HomeRowKeys.CONTINUE, HomeRowKeys.MY_LIST).map { HomeRowId(it) } +
                Catalogs.map { HomeRowId("1-$it", AddonId(1)) }
        val evening = rows.first { it.key == EVENING }
        layouts.move(profile, rows, listOf(rows.first().key, evening.key) + (rows - rows.first() - evening).map { it.key }, evening.key)
        layouts.rename(profile, evening, "Our evening shows")
        layouts.rename(profile, rows.first { it.key == "1-movie-featured" }, "Friday film club")
        val _ = layouts.show(profile, rows.filter { it.key in listOf("1-movie-films", "1-movie-curious") }, isShown = false)
    }

    private suspend fun know(
        type: String,
        id: String,
    ): TitleId {
        val json = DodoJson.parseToJsonElement(ask(MAIN, "/meta/$type/$id.json")).jsonObject
        val answer = checkNotNull(StremioQueries.meta(addons.addons.first().manifestUrl, type, id).read(json))
        val source = TitleSource.Loaded(listOf(answer.toTitleAnswer(titleKindOf(type))), everyAddonAnswered = true)
        return GlobalContext.get().get<TitleRepository>().ensure(ProfileId(1), source)
    }

    private suspend fun play(
        item: Item,
        time: Long,
    ) {
        val recorder =
            PlaybackRecorder(
                GlobalContext.get().get<UserStore>(),
                PlaybackReporter.None,
                "kit-${item.id}-$time",
                { time },
                onSaveFailed = { error("not saved") },
            )
        val at = (item.minutes * item.share).minutes.inWholeMilliseconds
        val kind = PlaybackKind.OnDemand(item.minutes.minutes.inWholeMilliseconds)
        recorder.onEvent(PlaybackEvent.FirstPicture(PlayedItem(know(item.type, item.id), item.episode, stream = null), kind, at))
        recorder.onEvent(PlaybackEvent.Left(at))
    }

    private suspend fun fillDownloads(store: UserStore) {
        val bus = know("series", "dodo:night-bus-diner")
        val saved =
            listOf(
                Saved(know("movie", "dodo:the-last-cartographer"), 3_900_000_000),
                Saved(know("movie", "dodo:a-quiet-orbit"), 2_750_000_000),
                Saved(bus, 410_000_000, EpisodeKey.of(1, 3)),
                Saved(bus, 432_000_000, EpisodeKey.of(1, 4)),
                Saved(bus, 418_000_000, EpisodeKey.of(1, 5)),
                Saved(know("movie", "dodo:honey-for-the-dead"), 2_100_000_000),
                Saved(know("movie", "dodo:tram-9-to-midnight"), 1_980_000_000),
                Saved(know("movie", "dodo:kingfisher-protocol"), 3_200_000_000, share = 0.64),
            )
        FileSystem.SYSTEM.createDirectories(downloads.directory)
        saved.forEachIndexed { index, item ->
            FileSystem.SYSTEM.write(downloads.directory / "file-$index") { writeUtf8("video") }
            store.write<Unit> {
                downloadQueriesQueries.restoreDownload(
                    id = index + 1L,
                    title = item.title.value,
                    episode = item.episode.value,
                    addon = 0,
                    streamKey = null,
                    bingeGroup = null,
                    url = null,
                    headers = null,
                    fileName = "file-$index",
                    state = if (item.share < 1) "paused" else "done",
                    failure = null,
                    bytesDone = (item.bytes * item.share).toLong(),
                    bytesTotal = item.bytes,
                    createdAt = index.toLong(),
                    finishedAt = null,
                )
            }
        }
    }

    protected fun capture(
        size: Size,
        density: Float,
        people: List<String> = listOf("Mia"),
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) {
        assumeTrue(folder != null)
        // The player shows the time of day: an evening.
        shownAt = NOW_MILLIS + 11.hours.inWholeMilliseconds + 42.minutes.inWholeMilliseconds
        runApp(size, AppChannel.Release, density, people, block)
    }

    /** The film [slug] plays, which here is a still picture of it. */
    protected fun plays(
        slug: String,
        minutes: Int,
        isLive: Boolean = false,
        draw: Graphics2D.(BufferedImage) -> Unit = {},
    ) {
        val file = folder?.let { File(it, "artwork/backdrop/$slug.jpg") } ?: return
        val picture = ImageIO.read(file)
        picture.createGraphics().run {
            draw(picture)
            dispose()
        }
        val minute = 60_000L
        val length = minutes * minute
        videos[if (isLive) CHANNEL else FILM] =
            SimulatedStream.Plays(
                durationMs = length,
                isLive = isLive,
                chapters =
                    listOf("Intro" to 0.02, "Arrival" to 0.05, "The Signal" to 0.27, "Low Water" to 0.52, "The Longest Night" to 0.74)
                        .map { (title, share) -> ChapterMark((length * share).toLong(), title = title) } +
                        ChapterMark(length - 4 * minute, title = "Credits"),
                picture = picture.toComposeImageBitmap(),
            )
    }

    /**
     * The opening of an anime with the text of its song, as a file with styled subtitles has it. The player of the
     * tests shows no real video, so the text is part of the still.
     */
    protected fun playsAnOpening() =
        plays("captain-comet-ramen", 23) { still ->
            setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            val unit = still.width / 1920f
            val font = Font.createFont(Font.TRUETYPE_FONT, File(FONT)).deriveFont(92 * unit)

            fun line(
                text: String,
                y: Float,
                colors: (part: Int) -> Color,
            ) {
                var x = 110 * unit
                text.split("|").forEachIndexed { part, words ->
                    val glyphs = font.createGlyphVector(fontRenderContext, words)
                    val shape = glyphs.getOutline(x, y * unit)
                    stroke = BasicStroke(font.size2D / 6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
                    color = Color.BLACK
                    draw(shape)
                    color = colors(part)
                    fill(shape)
                    x += glyphs.logicalBounds.width.toFloat()
                }
            }
            // What has been sung is filled with colour.
            line("One more bowl,", 270f) { Color.YELLOW }
            line("my |captain,", 380f) { part -> if (part == 0) Color.YELLOW else Color.WHITE }
            line("the stars can wait!", 490f) { Color.WHITE }
        }

    /** Both steps of the first start. The pictures are [device]-setup-name, -setup-add-on and -first-home. */
    protected fun setup(
        size: Size,
        density: Float,
        device: String,
        chrome: String,
    ) {
        isNew = true
        capture(size, density, emptyList()) {
            waitForTag("profile-form")
            if (size == Tv) useRemote() else useTouch()
            field("profile-form-name").performTextInput("Mia")
            rest()
            save("$device-setup-name")
            press("profile-form-confirm")
            waitForTag("setup-addon")
            field("setup-addon-address").performTextInput(addons.addons.first().manifestUrl)
            if (size == Tv) onNode(hasTestTag("setup-addon-add") and hasRequestFocusAction()).requestFocus()
            rest()
            save("$device-setup-add-on")
            press("setup-addon-add")
            waitForTag("$chrome-home")
            if (size == Tv) waitUntilFocused("hero-action") else waitForTag("stage-touch-hero")
            rest()
            save("$device-first-home")
        }
    }

    /** From the start to the page of the connections, and both services connected. */
    protected fun SkikoComposeUiTest.connect(chrome: String) {
        press("$chrome-settings")
        waitForTag("settings-connections")
        press("settings-connections")
        for (service in listOf("trakt", "simkl")) {
            waitForTag("connection-$service")
            press("connection-$service")
            waitForTag("sign-in-code")
            trakt.code = FakeTrakt.CodeState.Accepted
            simkl.code = FakeSimkl.CodeState.Accepted
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("sign-in-panel")).fetchSemanticsNodes().isEmpty() }
        }
        waitUntil(timeoutMillis = PATIENCE_MILLIS) {
            onAllNodes(hasText("connected as mia", substring = true)).fetchSemanticsNodes().isEmpty()
        }
        rest()
    }

    protected fun SkikoComposeUiTest.rest() {
        waitForIdle()
        mainClock.advanceTimeBy(2_000)
        waitForIdle()
    }

    protected fun SkikoComposeUiTest.save(name: String) {
        val file = File(folder, "captures/$name.png")
        file.parentFile.mkdirs()
        ImageIO.write(paint().toAwtImage(), "png", file)
    }

    protected fun SkikoComposeUiTest.start(size: Size) {
        waitForTag("hero-action")
        if (size == Tv) useRemote() else useTouch()
        rest()
    }

    protected fun SkikoComposeUiTest.openStreams() {
        val card = "home-continue-dodo:night-bus-diner"
        if (onAllNodes(hasTestTag(card)).fetchSemanticsNodes().isEmpty()) {
            val rail =
                hasScrollToNodeAction() and !hasTestTag("stage-scroll") and hasAnyDescendant(hasTestTag("home-continue-dodo:neon-monsoon"))
            onNode(rail).performScrollToNode(hasTestTag(card))
        }
        openPage(card)
        waitForTag("details-action")
        press("details-action")
        waitForText("Lantern Row\n4K HDR")
        rest()
    }

    /** From the page of a title to the picture, paused at [share] of it. */
    protected fun SkikoComposeUiTest.watch(
        minutes: Int,
        share: Double,
    ) {
        press("details-action")
        waitForText("Lantern Row\n4K HDR")
        click("Lantern Row\n4K HDR")
        waitUntilPlaying()
        engines.last().seekTo((minutes * share * 60_000).toLong())
        engines.last().pause()
        waitForTag("player-picture")
    }

    protected fun SkikoComposeUiTest.showControls(size: Size) {
        if (size == Tv) {
            waitUntilFocused("player-picture")
            pressKey(Key.DirectionUp)
        } else {
            onNodeWithTag("player-picture").performTouchInput { click(center) }
        }
        waitForTag("player-bar")
        rest()
    }

    /** A film that is still open would write its position after the database is gone. */
    protected fun SkikoComposeUiTest.leavePlayer() {
        pressBack()
        rest()
        if (onAllNodes(hasTestTag("player-picture")).fetchSemanticsNodes().isEmpty()) return
        pressBack()
        rest()
    }

    protected fun SkikoComposeUiTest.search(
        chrome: String,
        text: String,
        first: String,
    ) {
        press("$chrome-search")
        waitForTag("search")
        field("search-field").performTextInput(text)
        waitForIdle()
        field("search-field").performImeAction()
        waitForTag("search-result-$first")
        rest()
    }

    protected fun SkikoComposeUiTest.pressInside(tag: String) =
        onNode(hasAnyAncestor(hasTestTag(tag)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)

    protected suspend fun theme(name: String) = GlobalContext.get().get<ProfileStore>().setTheme(ProfileId(1), name)

    private class Item(
        val type: String,
        slug: String,
        val minutes: Int,
        val share: Double,
        val episode: EpisodeKey = EpisodeKey.Title,
    ) {
        val id = if (slug.startsWith("tt")) slug else "dodo:$slug"
    }

    private class Saved(
        val title: TitleId,
        val bytes: Long,
        val episode: EpisodeKey = EpisodeKey.Title,
        val share: Double = 1.0,
    )

    private companion object {
        const val FILM_RATINGS =
            """{"imdb":{"rating":7.9},"rotten_tomatoes":{"rating":93},"metascore":{"rating":81},"letterboxd":{"rating":4.1},"trakt":{"rating":8.3}}"""
        const val SERIES_RATINGS =
            """{"imdb":{"rating":8.6},"rotten_tomatoes":{"rating":96},"metascore":{"rating":84},"trakt":{"rating":8.7}}"""
        const val FILM_SERIES =
            """[{"name":"Port Sarai Collection","item_count":4,"ids":{"trakt":1,"slug":"port-sarai-collection"}}]"""
        val FilmSeries = listOf("blue-hour-getaway", "low-tide-detectives", "eleven-kinds-of-rain", "neon-monsoon")
        val SimilarFilms =
            listOf(
                "the-lisbon-forgery",
                "kingfisher-protocol",
                "tram-9-to-midnight",
                "nine-bells-for-mara",
            )
        val SimilarSeries = listOf("moth-season", "fathom-nine", "understory", "the-varna-sleeper", "division-of-weather")

        const val MAIN = "http://localhost:8770"
        const val LIVE = "http://localhost:8780"
        const val FILM = "https://files.test/film"
        const val CHANNEL = "https://files.test/channel"
        val Picture = Regex("""http://localhost:\d+/assets/([\w/.-]+)""")

        const val FONT = "../core/designsystem/src/commonMain/composeResources/font/outfit_bold.ttf"
        const val EVENING = "1-series-running"
        val Catalogs =
            listOf("movie-featured", "movie-films", "series-series", "movie-new", "series-running", "movie-wide", "series-anime") +
                listOf("movie-curious", "channel-uploads", "tv-tv")

        /** The last one most recently. */
        val Watched =
            listOf(
                Item("movie", "the-glass-mountaineer", 121, 0.3),
                Item("series", "night-bus-diner", 30, 0.5, EpisodeKey.of(1, 2)),
                Item("movie", "neon-monsoon", 118, 0.62),
                Item("series", "salt-and-static", 52, 0.4, EpisodeKey.of(2, 3)),
            )

        /** Captain Comet Ramen! */
        val Anime = Item("series", "tt9999990004", 23, 0.4, EpisodeKey.of(1, 7))

        /** So many hours ago. */
        val Seen =
            listOf(
                9 to Item("movie", "zero-point-choir", 109, 0.95),
                11 to Item("series", "salt-and-static", 52, 0.95, EpisodeKey.of(2, 2)),
                12 to Item("series", "salt-and-static", 52, 0.95, EpisodeKey.of(2, 1)),
                34 to Item("movie", "a-quiet-orbit", 124, 0.95),
                36 to Item("series", "moth-season", 48, 0.95, EpisodeKey.of(1, 4)),
                60 to Item("movie", "the-lisbon-forgery", 112, 0.95),
                85 to Item("movie", "eleven-kinds-of-rain", 98, 0.95),
                130 to Item("movie", "rink-queens", 104, 0.95),
                300 to Item("movie", "honey-for-the-dead", 101, 0.95),
            )

        val Listed =
            listOf(
                "movie" to "the-last-cartographer",
                "series" to "moth-season",
                "movie" to "a-quiet-orbit",
                "movie" to "zero-point-choir",
                "series" to "the-thorn-regency",
                "movie" to "blue-hour-getaway",
                "movie" to "saint-of-the-shallows",
                "series" to "understory",
                "movie" to "terminal-garden",
                "movie" to "copper-moon-saloon",
                "movie" to "grandmother-thunder",
                "series" to "fathom-nine",
                "movie" to "tram-9-to-midnight",
                "movie" to "how-to-fold-an-ocean",
            )
    }
}

@OptIn(ExperimentalTestApi::class)
abstract class TvCapture : MediaKitCapture() {
    protected fun SkikoComposeUiTest.waitUntilFocusedHero() {
        useRemote()
        waitUntilFocused("hero-action")
        rest()
    }

    protected companion object {
        const val DENSITY = 4f
    }
}

@OptIn(ExperimentalTestApi::class)
class TvMediaKitCapture : TvCapture() {
    @Test
    fun home() =
        capture(Tv, DENSITY) {
            waitUntilFocusedHero()
            save("tv-home")
            pressKey(Key.DirectionDown)
            rest()
            save("tv-rows")
            pressKey(Key.DirectionDown)
            rest()
            pressKey(Key.DirectionRight)
            rest()
            save("tv-catalog")
        }

    @Test
    fun `a series and the player`() {
        plays("salt-and-static", 52)
        capture(Tv, DENSITY) {
            waitUntilFocusedHero()
            openPage("home-continue-dodo:salt-and-static")
            waitUntilFocused("details-action")
            rest()
            save("tv-details")
            watch(52, 0.4)
            showControls(Tv)
            save("tv-player")
            press("player-episodes")
            waitForTag("episodes-list")
            rest()
            save("tv-episodes")
            pressBack()
            waitForIdle()
            leavePlayer()
        }
    }

    @Test
    fun `an anime`() {
        withAnime = true
        playsAnOpening()
        capture(Tv, DENSITY) {
            waitUntilFocusedHero()
            openPage("home-continue-tt9999990004")
            waitUntilFocused("details-action")
            rest()
            save("tv-anime-details")
            watch(23, 0.03)
            waitUntilFocused("player-skip")
            rest()
            save("tv-anime")
            leavePlayer()
        }
    }

    @Test
    fun library() {
        withList = true
        capture(Tv, DENSITY) {
            waitUntilFocusedHero()
            press("nav-library")
            waitForTag("my-list")
            rest()
            save("tv-library")
        }
    }
}

@OptIn(ExperimentalTestApi::class)
class TvPagesMediaKitCapture : TvCapture() {
    @Test
    fun setup() = setup(Tv, DENSITY, "tv", "nav")

    @Test
    fun streams() =
        capture(Tv, DENSITY) {
            waitUntilFocusedHero()
            openStreams()
            save("tv-streams")
        }

    @Test
    fun search() =
        capture(Tv, DENSITY) {
            waitUntilFocusedHero()
            search("nav", "the", "dodo:the-last-cartographer")
            save("tv-search")
        }

    @Test
    fun profiles() =
        capture(Tv, DENSITY, listOf("Mia", "Jonas", "Lena")) {
            useRemote()
            waitUntilFocused("profile-3")
            pressKey(Key.DirectionLeft)
            rest()
            save("tv-profiles")
        }

    @Test
    fun `the PIN of a profile`() {
        withPin = true
        capture(Tv, DENSITY, listOf("Mia", "Jonas", "Lena")) {
            useRemote()
            waitUntilFocused("profile-3")
            repeat(2) { pressKey(Key.DirectionLeft) }
            waitUntilFocused("profile-1")
            pressKey(Key.Enter)
            waitUntilFocused("pin-5")
            // The panel is a window of its own.
            repeat(2) { onAllNodes(isFocused()).onLast().performKeyInput { pressKey(Key.Enter) } }
            rest()
            save("tv-pin")
        }
    }

    @Test
    fun `a Home of one's own`() {
        withOwnHome = true
        withList = true
        capture(Tv, DENSITY) {
            waitUntilFocusedHero()
            repeat(2) {
                pressKey(Key.DirectionDown)
                rest()
            }
            save("tv-own-home")
        }
    }

    @Test
    fun live() {
        withChannels = true
        capture(Tv, DENSITY) {
            waitUntilFocusedHero()
            repeat(30) {
                pressKey(Key.DirectionDown)
                waitForIdle()
            }
            // Below the channels are the cameras and the button to edit Home.
            repeat(2) {
                pressKey(Key.DirectionUp)
                rest()
            }
            pressKey(Key.DirectionRight)
            rest()
            save("tv-live")
        }
    }

    @Test
    fun themes() =
        listOf("emerald", "sapphire", "amethyst", "ember").forEach { name ->
            capture(Tv, DENSITY) {
                theme(name)
                waitUntilFocusedHero()
                openPage("home-continue-dodo:neon-monsoon")
                waitUntilFocused("details-action")
                rest()
                save("tv-theme-$name")
            }
            forgetEverything()
        }
}

@OptIn(ExperimentalTestApi::class)
class TabletMediaKitCapture : MediaKitCapture() {
    @Test
    fun downloads() {
        withList = true
        withDownloads = true
        capture(TabletLandscape, DENSITY) {
            start(TabletLandscape)
            press("nav-library")
            waitForTag("my-list")
            click("Downloads")
            waitForTag("downloads")
            rest()
            save("tablet-downloads")
        }
    }

    @Test
    fun home() =
        capture(TabletLandscape, DENSITY) {
            start(TabletLandscape)
            save("tablet-home")
            openPage("home-continue-dodo:salt-and-static")
            rest()
            save("tablet-details")
        }

    @Test
    fun `a downloaded film`() {
        withStartedDownload = true
        plays("a-quiet-orbit", 109)
        capture(TabletLandscape, DENSITY) {
            start(TabletLandscape)
            openPage("home-continue-dodo:a-quiet-orbit")
            waitForTag("details-action")
            watch(109, 0.45)
            showControls(TabletLandscape)
            save("tablet-player-orbit")
            leavePlayer()
        }
    }

    @Test
    fun player() {
        plays("neon-monsoon", 118)
        capture(TabletLandscape, DENSITY) {
            start(TabletLandscape)
            openPage("home-continue-dodo:neon-monsoon")
            waitForTag("details-action")
            watch(118, 0.62)
            showControls(TabletLandscape)
            save("tablet-player")
            leavePlayer()
        }
    }

    @Test
    fun library() {
        withHistory = true
        withList = true
        capture(TabletLandscape, DENSITY) {
            start(TabletLandscape)
            press("nav-library")
            waitForTag("my-list")
            rest()
            save("tablet-library")
            click("History")
            waitForText("Zero Point Choir")
            rest()
            save("tablet-history")
        }
    }

    private companion object {
        const val DENSITY = 2.5f
    }
}

@OptIn(ExperimentalTestApi::class)
class PhoneMediaKitCapture : MediaKitCapture() {
    @Test
    fun setup() = setup(Phone, DENSITY, "phone", "tab")

    @Test
    fun home() =
        capture(Phone, DENSITY) {
            start(Phone)
            save("phone-home")
            openPage("home-continue-dodo:neon-monsoon")
            waitForTag("details-action")
            rest()
            save("phone-details")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-related"))
            rest()
            save("phone-details-more")
        }

    @Test
    fun series() =
        capture(Phone, DENSITY) {
            start(Phone)
            openPage("home-continue-dodo:salt-and-static")
            waitForTag("details-action")
            rest()
            save("phone-series")
        }

    @Test
    fun `an anime`() {
        withAnime = true
        capture(Phone, DENSITY) {
            start(Phone)
            openPage("home-continue-tt9999990004")
            waitForTag("details-action")
            rest()
            save("phone-anime")
        }
    }

    @Test
    fun streams() =
        capture(Phone, DENSITY) {
            start(Phone)
            openStreams()
            save("phone-streams")
        }

    @Test
    fun player() {
        plays("the-glass-mountaineer", 121)
        capture(PhoneLandscape, DENSITY) {
            start(PhoneLandscape)
            openPage("home-continue-dodo:the-glass-mountaineer")
            waitForTag("details-action")
            watch(121, 0.3)
            showControls(PhoneLandscape)
            chooseMore("Fill screen")
            rest()
            save("phone-player")
            leavePlayer()
        }
    }

    @Test
    fun library() {
        withList = true
        withHistory = true
        withDownloads = true
        capture(Phone, DENSITY) {
            start(Phone)
            press("tab-library")
            waitForTag("my-list")
            rest()
            save("phone-library")
            click("History")
            waitForText("Zero Point Choir")
            rest()
            save("phone-history")
            click("Downloads")
            waitForTag("downloads")
            rest()
            save("phone-downloads")
        }
    }

    @Test
    fun search() =
        capture(Phone, DENSITY) {
            start(Phone)
            search("tab", "the", "dodo:the-last-cartographer")
            save("phone-search")
        }

    @Test
    fun profiles() =
        capture(Phone, DENSITY, listOf("Mia", "Jonas", "Lena")) {
            useTouch()
            waitForTag("profile-3")
            rest()
            save("phone-profiles")
        }

    @Test
    fun connections() {
        withAccounts = true
        withHistory = true
        capture(Phone, DENSITY) {
            start(Phone)
            connect("tab")
            save("phone-connections")
        }
    }

    @Test
    fun `editing Home`() {
        withOwnHome = true
        withList = true
        capture(Phone, DENSITY) {
            start(Phone)
            onNodeWithTag("stage-scroll").performScrollToNode(hasTestTag("home-edit"))
            onNodeWithTag("home-edit").performSemanticsAction(SemanticsActions.OnClick)
            waitForTag("edit-home")
            rest()
            save("phone-edit-home")
        }
    }

    private companion object {
        const val DENSITY = 4f
    }
}
