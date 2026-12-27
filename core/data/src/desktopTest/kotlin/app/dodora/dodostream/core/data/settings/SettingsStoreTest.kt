package app.dodora.dodostream.core.data.settings

import app.dodora.dodostream.core.data.db.DatabaseTest
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.WatchedDrivers
import app.dodora.dodostream.core.data.platform.AppChannel
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.start.StartSettingsRepository
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.download.AfterWatching
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.profile.AvatarColor
import app.dodora.dodostream.core.model.profile.AvatarSymbol
import app.dodora.dodostream.core.model.settings.PlaybackSettings
import app.dodora.dodostream.core.model.settings.SubtitleBackgroundColor
import app.dodora.dodostream.core.model.settings.SubtitleFont
import app.dodora.dodostream.core.model.settings.SubtitlePosition
import app.dodora.dodostream.core.model.settings.SubtitlePreset
import app.dodora.dodostream.core.model.settings.SubtitleSize
import app.dodora.dodostream.core.model.settings.SubtitleStyle
import app.dodora.dodostream.core.model.settings.SubtitleTextColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsStoreTest : DatabaseTest() {
    private val watched = WatchedDrivers(drivers)
    private val mia = ProfileId(1)
    private val jonas = ProfileId(2)
    private var environment = PlatformEnvironment("1.0.0", "0dd0c0de", AppChannel.Release)

    /** One run of the app with Mia and Jonas; Mia is watching. */
    private fun session(block: suspend CoroutineScope.(SettingsStore, ProfileStore) -> Unit) =
        runBlocking {
            val job = SupervisorJob()
            val store = UserStore(watched)
            val profiles =
                ProfileStore(store, StartSettingsRepository(directory / "start.json", CoroutineScope(job + Dispatchers.IO))) { 1 }
            try {
                profiles.load()
                if (profiles.profiles.value?.all.orEmpty().isEmpty()) {
                    listOf("Mia", "Jonas").forEach { profiles.create(it, Avatar(AvatarSymbol.Cat, AvatarColor.Green)) }
                }
                profiles.choose(mia)
                withTimeout(10_000) { block(SettingsStore(store, profiles, environment), profiles) }
            } finally {
                store.close()
                job.cancelAndJoin()
            }
        }

    private fun storeRaw(vararg settings: Pair<String, String>) =
        settings.forEach { (name, value) ->
            watched.user.run("INSERT OR REPLACE INTO profile_setting VALUES(1,'$name','$value')")
        }

    @Test
    fun `without a choice everything has its default and nothing is stored`() =
        session { settings, _ ->
            assertEquals(PlaybackSettings(), settings.playback.first())
            assertEquals(SubtitleStyle(), settings.subtitleStyle.first())
            assertFalse(settings.matchesFrameRate.first())
            settings.changePlayback { it }
            settings.changeSubtitleStyle { it }
            settings.setMatchesFrameRate(false)
            assertFalse(settings.tunnelsVideo.first())
            settings.setTunnelsVideo(false)
            assertFalse(settings.asksIntroDb.first())
            settings.setAsksIntroDb(false)
            assertNull(settings.asksAniSkip.first())
            assertNull(settings.asksTrakt.first())
            assertEquals(AfterWatching.Ask, settings.afterWatching.first())
            settings.setAfterWatching(AfterWatching.Ask)
            assertEquals(0, watched.user.count("profile_setting") + watched.user.count("device_setting"))
        }

    @Test
    fun `a no to AniSkip is kept, so that nobody is asked twice`() {
        session { settings, _ -> settings.setAsksAniSkip(false) }
        session { settings, _ -> assertEquals(false, settings.asksAniSkip.first()) }
    }

    @Test
    fun `the answer about Trakt is kept, also a no`() {
        session { settings, _ -> settings.setAsksTrakt(false) }
        session { settings, _ ->
            assertEquals(false, settings.asksTrakt.first())
            settings.setAsksTrakt(true)
        }
        session { settings, _ -> assertEquals(true, settings.asksTrakt.first()) }
    }

    @Test
    fun `a TV matches the frame rate until somebody switches it off`() {
        environment = environment.copy(isTelevision = true)
        session { settings, _ ->
            assertTrue(settings.matchesFrameRate.first())
            settings.setMatchesFrameRate(false)
        }
        session { settings, _ ->
            assertFalse(settings.matchesFrameRate.first())
            settings.setMatchesFrameRate(true)
            assertEquals(0, watched.user.count("device_setting"))
        }
    }

    @Test
    fun `every choice is there after a restart`() {
        val playback = PlaybackSettings(false, listOf("ja", "de"), listOf("en"))
        val style =
            SubtitleStyle(
                SubtitlePreset.Cinema,
                SubtitleSize.Huge,
                SubtitlePosition.High,
                SubtitleFont.Typewriter,
                SubtitleTextColor.Cyan,
                textOpacity = 60,
                SubtitleBackgroundColor.Blue,
                backgroundOpacity = 25,
            )
        session { settings, _ ->
            settings.changePlayback { playback }
            settings.changeSubtitleStyle { style }
            settings.setMatchesFrameRate(true)
            settings.setTunnelsVideo(true)
        }
        session { settings, _ ->
            assertEquals(playback, settings.playback.first())
            assertEquals(style, settings.subtitleStyle.first())
            assertTrue(settings.matchesFrameRate.first())
            assertTrue(settings.tunnelsVideo.first())
            settings.changePlayback { PlaybackSettings() }
            settings.changeSubtitleStyle { SubtitleStyle() }
            assertEquals(0, watched.user.count("profile_setting"))
        }
    }

    @Test
    fun `no subtitles is something else than the languages of the device`() =
        session { settings, _ ->
            settings.changePlayback { it.copy(subtitleLanguages = null) }
            assertEquals(null, settings.playback.first().subtitleLanguages)
            settings.changePlayback { it.copy(subtitleLanguages = emptyList()) }
            assertEquals(emptyList(), settings.playback.first().subtitleLanguages)
        }

    @Test
    fun `each profile has its own settings, the device has one`() =
        session { settings, profiles ->
            settings.changePlayback { it.copy(startsFirstStream = false) }
            settings.setMatchesFrameRate(true)
            settings.setAsksIntroDb(true)
            settings.setAfterWatching(AfterWatching.Delete)
            profiles.choose(jonas)
            assertEquals(PlaybackSettings(), settings.playback.first())
            assertTrue(settings.matchesFrameRate.first())
            assertTrue(settings.asksIntroDb.first())
            assertEquals(AfterWatching.Delete, settings.afterWatching.first())
            settings.changePlayback { it.copy(audioLanguages = listOf("fr")) }
            profiles.choose(mia)
            assertEquals(PlaybackSettings(startsFirstStream = false), settings.playback.first())
        }

    @Test
    fun `someone who collects sees changes and the next profile`() =
        session { settings, profiles ->
            val change = async(Dispatchers.Default) { settings.playback.first { !it.startsFirstStream } }
            settings.changePlayback { it.copy(startsFirstStream = false) }
            change.await()
            val next = async(Dispatchers.Default) { settings.playback.first { it.startsFirstStream } }
            profiles.choose(jonas)
            assertEquals(PlaybackSettings(), next.await())
        }

    @Test
    fun `of many quick changes none is lost`() =
        session { settings, _ ->
            listOf("de", "en", "fr", "es", "it")
                .map { code ->
                    async(Dispatchers.Default) { settings.changePlayback { it.copy(audioLanguages = it.audioLanguages + code) } }
                }.awaitAll()
            assertEquals(setOf("de", "en", "fr", "es", "it"), settings.playback.first().audioLanguages.toSet())
        }

    @Test
    fun `a damaged value is the default and leaves the others alone`() =
        session { settings, _ ->
            settings.playback.first()
            storeRaw(
                "starts_first_stream" to "maybe",
                "audio_languages" to "DE,,xx,klingon,de, iw",
                "subtitle_languages" to ";;",
                "subtitle_preset" to "yellow",
                "subtitle_size" to "gigantic",
                "subtitle_position" to "",
                "subtitle_font" to "serif",
                "subtitle_text_color" to "#FF0000",
                "subtitle_text_opacity" to "0",
                "subtitle_background_color" to "2",
                "subtitle_background_opacity" to "900",
                "from_the_future" to "1",
            )
            assertEquals(PlaybackSettings(audioLanguages = listOf("de", "he")), settings.playback.first())
            assertEquals(SubtitleStyle(SubtitlePreset.Yellow, font = SubtitleFont.Serif), settings.subtitleStyle.first())
            storeRaw("subtitle_preset" to "unknown", "subtitle_background_opacity" to "50")
            assertEquals(SubtitleStyle(font = SubtitleFont.Serif, backgroundOpacity = 50), settings.subtitleStyle.first())
        }

    @Test
    fun `another preset takes back adjustments, but keeps size and position`() {
        val adjusted =
            SubtitleStyle(SubtitlePreset.Box, SubtitleSize.Large, SubtitlePosition.High).copy(textColor = SubtitleTextColor.Cyan)
        assertTrue(adjusted.isAdjusted)
        val cinema = adjusted.with(SubtitlePreset.Cinema)
        assertEquals(SubtitleStyle(SubtitlePreset.Cinema, SubtitleSize.Large, SubtitlePosition.High), cinema)
        assertFalse(cinema.isAdjusted)
    }
}
