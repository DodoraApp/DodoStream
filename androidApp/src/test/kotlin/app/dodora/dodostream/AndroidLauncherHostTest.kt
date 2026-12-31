package app.dodora.dodostream

import android.app.Application
import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.media.tv.TvContract
import android.media.tv.TvContract.Channels
import android.media.tv.TvContract.PreviewPrograms
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.shared.launcher.LauncherCard
import app.dodora.dodostream.shared.launcher.LauncherRow
import app.dodora.dodostream.shared.launcher.LauncherRowId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AndroidLauncherHostTest {
    private val app = RuntimeEnvironment.getApplication()
    private val tv = FakeTvProvider.install(app)
    private val shownFirst = mutableListOf<Long>()
    private val host by lazy { AndroidLauncherHost(app, AndroidPlatformUi(), shownFirst::add) }
    private val continues = LauncherRowId(ProfileId(1), "continue")
    private val movies = LauncherRowId(ProfileId(1), "addon/movie/top")

    @Before
    fun prepare() {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
    }

    private fun card(
        key: String,
        name: String = key,
        episode: Int? = null,
    ) = LauncherCard(
        key = key,
        kind = if (episode == null) TitleKind.Movie else TitleKind.Series,
        name = name,
        description = "d".repeat(500),
        pictureUrl = "https://pictures.test/$key.png",
        shape = LauncherCard.Shape.Wide,
        link = "{\"key\":\"$key\"; #1}",
        season = episode?.let { 2 },
        episode = episode,
        episodeName = episode?.let { "Pilot" },
        positionMs = episode?.let { 1_000L },
        durationMs = episode?.let { 9_000L },
    )

    private fun row(
        id: LauncherRowId,
        vararg cards: LauncherCard,
    ) = LauncherRow(id, "Row ${id.key}", cards.toList())

    /** The programs of the channel of [id] as the home screen would order them. */
    private fun programs(id: LauncherRowId): List<ContentValues> {
        val channel = tv.channel(id).getAsLong(Channels._ID)
        return tv.programs.values
            .filter { it.getAsLong(PreviewPrograms.COLUMN_CHANNEL_ID) == channel }
            .sortedByDescending { it.getAsInteger(PreviewPrograms.COLUMN_WEIGHT) }
    }

    private fun keys(id: LauncherRowId) = programs(id).map { it.getAsString(PreviewPrograms.COLUMN_INTERNAL_PROVIDER_ID) }

    @Test
    fun `the rows become preview channels in order, with programs and a logo`() =
        runTest {
            host.show(listOf(row(continues, card("b", episode = 3), card("a")), row(movies, card("c"))))

            val channels = tv.channels.values.toList()
            assertEquals(
                listOf("1/continue", "1/addon/movie/top"),
                channels.map { it.getAsString(Channels.COLUMN_INTERNAL_PROVIDER_ID) },
            )
            assertEquals(listOf("Row continue", "Row addon/movie/top"), channels.map { it.getAsString(Channels.COLUMN_DISPLAY_NAME) })
            assertEquals(Channels.TYPE_PREVIEW, channels[0].getAsString(Channels.COLUMN_TYPE))
            assertEquals(listOf("b", "a"), keys(continues))
            val episode = programs(continues)[0]
            assertEquals(PreviewPrograms.TYPE_TV_EPISODE, episode.getAsInteger(PreviewPrograms.COLUMN_TYPE).toInt())
            assertEquals("2", episode.getAsString(PreviewPrograms.COLUMN_SEASON_DISPLAY_NUMBER))
            assertEquals("3", episode.getAsString(PreviewPrograms.COLUMN_EPISODE_DISPLAY_NUMBER))
            assertEquals("Pilot", episode.getAsString(PreviewPrograms.COLUMN_EPISODE_TITLE))
            assertEquals(1_000L, episode.getAsLong(PreviewPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS))
            assertEquals(9_000L, episode.getAsLong(PreviewPrograms.COLUMN_DURATION_MILLIS))
            assertEquals(
                PreviewPrograms.ASPECT_RATIO_16_9,
                episode.getAsInteger(PreviewPrograms.COLUMN_POSTER_ART_ASPECT_RATIO).toInt(),
            )
            assertEquals(300, episode.getAsString(PreviewPrograms.COLUMN_SHORT_DESCRIPTION).length)
            assertEquals(2, tv.logos.size)
            assertTrue(tv.logos.values.all { it.length() > 0 })
        }

    @Test
    fun `the next rows change what is there and remove what is gone`() =
        runTest {
            host.show(listOf(row(continues, card("a", episode = 3), card("b")), row(movies, card("c"))))
            val channel = tv.channel(continues).getAsLong(Channels._ID)
            val program = programs(continues)[0].getAsLong(PreviewPrograms._ID)

            host.show(listOf(row(continues, card("d"), card("a", name = "New name"))))

            assertEquals(listOf(channel), tv.channels.keys.toList())
            assertEquals(listOf("d", "a"), keys(continues))
            val kept = programs(continues)[1]
            assertEquals(program, kept.getAsLong(PreviewPrograms._ID))
            assertEquals("New name", kept.getAsString(PreviewPrograms.COLUMN_TITLE))
            assertNull(kept.getAsString(PreviewPrograms.COLUMN_EPISODE_TITLE))
            assertNull(kept.getAsLong(PreviewPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS))
        }

    @Test
    fun `only the first row is to appear without a question`() =
        runTest {
            host.show(emptyList())
            assertEquals(emptyList<Long>(), shownFirst)
            host.show(listOf(row(continues), row(movies)))
            host.show(listOf(row(continues), row(movies)))
            assertEquals(listOf(tv.channel(continues).getAsLong(Channels._ID)), shownFirst)
        }

    @Test
    fun `a row without cards keeps its programs`() =
        runTest {
            host.show(listOf(row(movies, card("a"), card("b"))))
            host.show(listOf(LauncherRow(movies, "Renamed", cards = null)))

            assertEquals("Renamed", tv.channel(movies).getAsString(Channels.COLUMN_DISPLAY_NAME))
            assertEquals(listOf("a", "b"), keys(movies))
        }

    @Test
    fun `a program somebody removed stays removed while its card is in the row`() =
        runTest {
            host.show(listOf(row(continues, card("a"), card("b"))))
            val removed = programs(continues)[0].apply { put(PreviewPrograms.COLUMN_BROWSABLE, 0) }.getAsLong(PreviewPrograms._ID)

            host.show(listOf(row(continues, card("a"), card("b"))))

            val kept = programs(continues)[0]
            assertEquals(removed, kept.getAsLong(PreviewPrograms._ID))
            assertEquals(0, kept.getAsInteger(PreviewPrograms.COLUMN_BROWSABLE).toInt())
            assertEquals(2, tv.programs.size)
        }

    @Test
    fun `only the channels people see are visible`() =
        runTest {
            host.show(listOf(row(continues), row(movies)))
            tv.channel(movies).put(Channels.COLUMN_BROWSABLE, 1)

            assertEquals(setOf(movies), host.visible())
            assertTrue(host.ask(movies))
            assertFalse(host.ask(continues)) // Nobody can be asked without an activity.
            assertFalse(host.ask(LauncherRowId(ProfileId(2), "continue")))
        }

    @Test
    fun `a phone has no rows`() =
        runTest {
            shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, false)

            assertFalse(host.isSupported)
            host.show(listOf(row(continues, card("a"))))
            assertTrue(tv.channels.isEmpty())
            assertEquals(emptySet<LauncherRowId>(), host.visible())
            assertFalse(host.ask(continues))
        }

    @Test
    fun `a provider that refuses or answers nothing does not crash the app`() =
        runTest {
            assertTrue(host.isSupported)
            for (refusal in listOf(SecurityException("no"), IllegalArgumentException("no"))) {
                tv.refusal = refusal
                host.show(listOf(row(continues, card("a"))))
                assertEquals(emptySet<LauncherRowId>(), host.visible())
                assertFalse(host.ask(continues))
            }
            tv.refusal = null
            tv.answersNothing = true
            host.show(listOf(row(continues, card("a"))))
            assertEquals(emptySet<LauncherRowId>(), host.visible())
            assertTrue(tv.channels.isEmpty())
        }

    @Test
    fun `a card opens the app with its link`() =
        runTest {
            host.show(listOf(row(continues, card("a"))))
            val stored = programs(continues)[0].getAsString(PreviewPrograms.COLUMN_INTENT_URI)

            val intent = Intent.parseUri(stored, Intent.URI_INTENT_SCHEME)

            assertEquals(MainActivity::class.java.name, intent.component?.className)
            assertEquals(card("a").link, cardLink(intent))
            assertNull(cardLink(Intent(Intent.ACTION_MAIN)))
            val channel = Intent.parseUri(tv.channel(continues).getAsString(Channels.COLUMN_APP_LINK_INTENT_URI), Intent.URI_INTENT_SCHEME)
            assertEquals(MainActivity::class.java.name, channel.component?.className)
            assertNull(cardLink(channel))
        }

    @Test
    fun `the rows are renewed daily only while there are catalogs`() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        val daily = {
            WorkManager
                .getInstance(app)
                .getWorkInfosForUniqueWork(LauncherWorker.DAILY)
                .get()
                .filter { it.state != WorkInfo.State.CANCELLED }
        }

        LauncherWorker.keepDaily(app, hasCatalogs = true)
        val first = daily().single()
        LauncherWorker.keepDaily(app, hasCatalogs = true)

        assertEquals(first.id, daily().single().id)
        assertEquals(NetworkType.CONNECTED, first.constraints.requiredNetworkType)
        assertEquals(24 * 60 * 60 * 1000L, assertNotNull(first.periodicityInfo).let { first.periodicityInfo?.repeatIntervalMillis })
        LauncherWorker.keepDaily(app, hasCatalogs = false)
        assertArrayEquals(emptyArray<Any>(), daily().toTypedArray())
    }
}

/** The TV provider of Android in memory, as far as an app sees it: its own rows, and no selections. */
class FakeTvProvider : ContentProvider() {
    val channels = linkedMapOf<Long, ContentValues>()
    val programs = linkedMapOf<Long, ContentValues>()
    val logos = linkedMapOf<Long, File>()
    var refusal: RuntimeException? = null
    var answersNothing = false
    private var lastId = 0L

    fun channel(id: LauncherRowId) =
        channels.values.single { it.getAsString(Channels.COLUMN_INTERNAL_PROVIDER_ID) == "${id.profile.value}/${id.key}" }

    override fun onCreate() = true

    private fun table(uri: Uri): LinkedHashMap<Long, ContentValues> {
        refusal?.let { throw it }
        return when (uri.pathSegments.first()) {
            "channel" -> channels
            "preview_program" -> programs
            else -> throw IllegalArgumentException("Unknown table")
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val table = table(uri)
        // The real provider refuses them from an app like this.
        if (selection != null) throw SecurityException("Selection not allowed")
        if (answersNothing) return null
        val columns = checkNotNull(projection)
        val rows = if (uri.pathSegments.size > 1) listOfNotNull(table[ContentUris.parseId(uri)]) else table.values
        return MatrixCursor(columns).apply { rows.forEach { row -> addRow(columns.map(row::get)) } }
    }

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? {
        val table = table(uri)
        if (answersNothing) return null
        val id = ++lastId
        val row = ContentValues(values)
        row.put("_id", id)
        row.put(Channels.COLUMN_BROWSABLE, if (table === channels) 0 else 1)
        table[id] = row
        return ContentUris.withAppendedId(uri, id)
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int {
        val row = table(uri)[ContentUris.parseId(uri)] ?: return 0
        row.putAll(checkNotNull(values))
        return 1
    }

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = if (table(uri).remove(ContentUris.parseId(uri)) == null) 0 else 1

    override fun openFile(
        uri: Uri,
        mode: String,
    ): ParcelFileDescriptor {
        refusal?.let { throw it }
        val file = logos.getOrPut(uri.pathSegments[1].toLong()) { File.createTempFile("logo", ".png") }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_WRITE_ONLY)
    }

    override fun getType(uri: Uri): String? = null

    companion object {
        fun install(app: Application): FakeTvProvider {
            val info =
                ProviderInfo().apply {
                    authority = TvContract.AUTHORITY
                    name = FakeTvProvider::class.java.name
                    packageName = "com.android.providers.tv"
                    applicationInfo = app.applicationInfo
                }
            shadowOf(app.packageManager).addOrUpdateProvider(info)
            return Robolectric.buildContentProvider(FakeTvProvider::class.java).create(info).get()
        }
    }
}
