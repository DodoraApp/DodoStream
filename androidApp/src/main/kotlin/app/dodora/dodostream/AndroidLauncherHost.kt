package app.dodora.dodostream

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.tv.TvContract
import android.media.tv.TvContract.Channels
import android.media.tv.TvContract.PreviewPrograms
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.graphics.drawable.toBitmap
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.shared.launcher.LauncherCard
import app.dodora.dodostream.shared.launcher.LauncherHost
import app.dodora.dodostream.shared.launcher.LauncherRow
import app.dodora.dodostream.shared.launcher.LauncherRowId
import co.touchlab.kermit.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.math.roundToInt

private val log = Logger.withTag("Launcher")

/**
 * The rows as preview channels of the home screen of Android TV. The TV provider shows an app only its own rows and refuses
 * its selections, so they are picked out here.
 */
class AndroidLauncherHost(
    private val context: Context,
    private val platformUi: AndroidPlatformUi,
    private val showFirst: (channel: Long) -> Unit = { TvContract.requestChannelBrowsable(context, it) },
) : LauncherHost {
    private val resolver get() = context.contentResolver

    override val isSupported by lazy {
        val packages = context.packageManager
        packages.hasSystemFeature(PackageManager.FEATURE_LEANBACK) &&
            packages.resolveContentProvider(TvContract.AUTHORITY, 0) != null
    }

    override suspend fun visible(): Set<LauncherRowId> =
        onProvider(emptySet()) {
            channels()
                .orEmpty()
                .filter { it.isBrowsable }
                .mapNotNullTo(mutableSetOf()) { it.row }
        }

    override suspend fun show(rows: List<LauncherRow>) =
        onProvider(Unit) {
            val channels = channels() ?: return@onProvider
            val programs = programs() ?: return@onProvider
            val wanted = rows.associateBy { it.id }
            val kept = mutableMapOf<LauncherRowId, Long>()
            for (channel in channels) {
                val row = channel.row
                if (row in wanted && row != null && row !in kept) {
                    kept[row] = channel.id
                } else {
                    val _ = resolver.delete(TvContract.buildChannelUri(channel.id), null, null)
                }
            }
            var hasRow = kept.isNotEmpty()
            // In the order of the rows: Android lets the first channel of an app appear without a question, once asked for it.
            for (row in rows) {
                val existing = kept[row.id]
                val channel = existing ?: insert(row) ?: continue
                if (existing != null) {
                    val _ = resolver.update(TvContract.buildChannelUri(channel), row.values(), null, null)
                }
                row.cards?.let { write(channel, it, programs[channel].orEmpty()) }
                if (!hasRow) showFirst(channel)
                hasRow = true
            }
        }

    override suspend fun ask(row: LauncherRowId): Boolean {
        val channel = onProvider(null) { channels()?.find { it.row == row } } ?: return false
        if (channel.isBrowsable) return true
        return withContext(Dispatchers.Main.immediate) {
            val activity = platformUi.activity ?: return@withContext false
            try {
                activity.askToShow(channel.id).resultCode == Activity.RESULT_OK
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
    }

    private suspend fun ComponentActivity.askToShow(channel: Long): ActivityResult =
        suspendCancellableCoroutine { answer ->
            var launcher: ActivityResultLauncher<Intent>? = null
            launcher =
                activityResultRegistry.register("launcher-channel", ActivityResultContracts.StartActivityForResult()) { result ->
                    launcher?.unregister()
                    if (answer.isActive) answer.resume(result)
                }
            answer.invokeOnCancellation { launcher.unregister() }
            val question = Intent(TvContract.ACTION_REQUEST_CHANNEL_BROWSABLE).putExtra(TvContract.EXTRA_CHANNEL_ID, channel)
            try {
                launcher.launch(question)
            } catch (error: ActivityNotFoundException) {
                launcher.unregister()
                throw error
            }
        }

    /** The provider can be missing or refuse. The rows are not worth a crash, and their names do not belong in the log. */
    private suspend fun <T> onProvider(
        otherwise: T,
        action: () -> T,
    ): T =
        withContext(Dispatchers.IO) {
            if (!isSupported) return@withContext otherwise
            try {
                action()
            } catch (error: Exception) {
                log.w { "The home screen failed: ${error::class.simpleName}" }
                otherwise
            }
        }

    private class Channel(
        val id: Long,
        val row: LauncherRowId?,
        val isBrowsable: Boolean,
    )

    private class Program(
        val id: Long,
        val key: String?,
    )

    private fun channels(): List<Channel>? =
        resolver
            .query(
                Channels.CONTENT_URI,
                arrayOf(Channels._ID, Channels.COLUMN_INTERNAL_PROVIDER_ID, Channels.COLUMN_BROWSABLE),
                null,
                null,
                null,
            )?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) add(Channel(cursor.getLong(0), rowId(cursor.getString(1)), cursor.getInt(2) == 1))
                }
            }

    /** The programs of each channel. */
    private fun programs(): Map<Long, List<Program>>? =
        resolver
            .query(
                PreviewPrograms.CONTENT_URI,
                arrayOf(PreviewPrograms._ID, PreviewPrograms.COLUMN_CHANNEL_ID, PreviewPrograms.COLUMN_INTERNAL_PROVIDER_ID),
                null,
                null,
                null,
            )?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) add(cursor.getLong(1) to Program(cursor.getLong(0), cursor.getString(2)))
                }.groupBy({ it.first }, { it.second })
            }

    private fun rowId(stored: String?): LauncherRowId? {
        // The key of a row may contain the separator, the number of a profile cannot.
        val profile = stored?.substringBefore('/')?.toLongOrNull() ?: return null
        if ('/' !in stored) return null
        return LauncherRowId(ProfileId(profile), stored.substringAfter('/'))
    }

    private fun LauncherRow.values() =
        ContentValues().apply {
            put(Channels.COLUMN_INTERNAL_PROVIDER_ID, "${id.profile.value}/${id.key}")
            put(Channels.COLUMN_TYPE, Channels.TYPE_PREVIEW)
            put(Channels.COLUMN_DISPLAY_NAME, name)
            put(Channels.COLUMN_APP_LINK_INTENT_URI, Intent(context, MainActivity::class.java).toUri(Intent.URI_INTENT_SCHEME))
        }

    private fun insert(row: LauncherRow): Long? {
        val uri = resolver.insert(Channels.CONTENT_URI, row.values()) ?: return null
        val channel = ContentUris.parseId(uri)
        writeLogo(TvContract.buildChannelLogoUri(channel))
        return channel
    }

    private fun writeLogo(uri: Uri) {
        val size = (LOGO_SIZE_DP * context.resources.displayMetrics.density).roundToInt()
        val icon = context.applicationInfo.loadIcon(context.packageManager).toBitmap(size, size)
        try {
            resolver.openOutputStream(uri)?.use { val _ = icon.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
        } catch (error: IOException) {
            // The row is worth more than its picture.
            log.w { "The logo of a row failed: ${error::class.simpleName}" }
        }
    }

    /** One batch for each channel, so that no call to the provider gets too large. */
    private fun write(
        channel: Long,
        cards: List<LauncherCard>,
        existing: List<Program>,
    ) {
        val kept = mutableMapOf<String, Long>()
        val wanted = cards.mapTo(mutableSetOf()) { it.key }
        val changes = ArrayList<ContentProviderOperation>()
        for (program in existing) {
            if (program.key != null && program.key in wanted && program.key !in kept) {
                kept[program.key] = program.id
            } else {
                changes += ContentProviderOperation.newDelete(TvContract.buildPreviewProgramUri(program.id)).build()
            }
        }
        cards.forEachIndexed { index, card ->
            // A program somebody removed stays as it is in that respect: whether people see it is not written.
            val program = kept[card.key]
            val change =
                if (program == null) {
                    ContentProviderOperation.newInsert(PreviewPrograms.CONTENT_URI)
                } else {
                    ContentProviderOperation.newUpdate(TvContract.buildPreviewProgramUri(program))
                }
            changes += change.withValues(card.values(channel, weight = cards.size - index)).build()
        }
        if (changes.isNotEmpty()) {
            val _ = resolver.applyBatch(TvContract.AUTHORITY, changes)
        }
    }

    /** Every column, so that one that no longer applies is cleared. */
    private fun LauncherCard.values(
        channel: Long,
        weight: Int,
    ) = ContentValues().apply {
        put(PreviewPrograms.COLUMN_CHANNEL_ID, channel)
        put(PreviewPrograms.COLUMN_INTERNAL_PROVIDER_ID, key)
        put(PreviewPrograms.COLUMN_TYPE, programType())
        put(PreviewPrograms.COLUMN_TITLE, name)
        put(PreviewPrograms.COLUMN_SHORT_DESCRIPTION, description?.take(LONGEST_DESCRIPTION))
        put(PreviewPrograms.COLUMN_POSTER_ART_URI, pictureUrl)
        put(PreviewPrograms.COLUMN_POSTER_ART_ASPECT_RATIO, aspectRatio())
        put(PreviewPrograms.COLUMN_SEASON_DISPLAY_NUMBER, season?.toString())
        put(PreviewPrograms.COLUMN_EPISODE_DISPLAY_NUMBER, episode?.toString())
        put(PreviewPrograms.COLUMN_EPISODE_TITLE, episodeName)
        put(PreviewPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS, positionMs)
        put(PreviewPrograms.COLUMN_DURATION_MILLIS, durationMs)
        put(PreviewPrograms.COLUMN_WEIGHT, weight)
        put(PreviewPrograms.COLUMN_INTENT_URI, cardIntent(context, link).toUri(Intent.URI_INTENT_SCHEME))
    }

    private fun LauncherCard.programType() =
        when (kind) {
            TitleKind.Movie -> PreviewPrograms.TYPE_MOVIE
            TitleKind.Series -> if (episode == null) PreviewPrograms.TYPE_TV_SERIES else PreviewPrograms.TYPE_TV_EPISODE
            TitleKind.Channel -> PreviewPrograms.TYPE_CHANNEL
        }

    private fun LauncherCard.aspectRatio() =
        when (shape) {
            LauncherCard.Shape.Wide -> PreviewPrograms.ASPECT_RATIO_16_9
            LauncherCard.Shape.Poster -> PreviewPrograms.ASPECT_RATIO_2_3
            LauncherCard.Shape.Square -> PreviewPrograms.ASPECT_RATIO_1_1
        }

    private companion object {
        /** The size Android asks of the logo of a channel. */
        const val LOGO_SIZE_DP = 80
        const val PNG_QUALITY = 100
        const val LONGEST_DESCRIPTION = 300
    }
}

private const val ACTION_OPEN_CARD = "app.dodora.dodostream.OPEN_CARD"
private const val EXTRA_LINK = "link"

/** What a card on the home screen starts. */
internal fun cardIntent(
    context: Context,
    link: String,
): Intent = Intent(context, MainActivity::class.java).setAction(ACTION_OPEN_CARD).putExtra(EXTRA_LINK, link)

/** The link of the card that sent [intent], if one did. */
internal fun cardLink(intent: Intent): String? = if (intent.action == ACTION_OPEN_CARD) intent.getStringExtra(EXTRA_LINK) else null
