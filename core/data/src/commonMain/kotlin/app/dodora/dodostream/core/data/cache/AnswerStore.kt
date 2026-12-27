package app.dodora.dodostream.core.data.cache

import app.dodora.dodostream.core.data.db.DatabaseDrivers
import app.dodora.dodostream.core.data.db.cache.CacheDatabase
import app.dodora.dodostream.core.data.request.AddonRequest
import app.dodora.dodostream.core.data.request.RequestKind
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.ByteString.Companion.encodeUtf8
import okio.GzipSink
import okio.GzipSource
import okio.buffer
import okio.use

private val log = Logger.withTag("AnswerStore")

/** An answer with its times. [body] is null for "nothing found". */
internal class StoredAnswer(
    val body: String?,
    val receivedAt: Long,
    val freshUntil: Long,
    val usableUntil: Long,
)

/**
 * The answers in `cache.db`. When it gets larger than [limitBytes], the longest unused go first. It is only a cache: an
 * error of the database is logged and counts as "not stored".
 */
internal class AnswerStore(
    drivers: DatabaseDrivers,
    private val limitBytes: Long,
    private val nowMillis: () -> Long,
    private val io: CoroutineDispatcher,
) {
    private val lazyDriver = lazy { drivers.openCache() }
    private val queries by lazy { CacheDatabase(lazyDriver.value).responseQueries }
    private val writer = io.limitedParallelism(1)

    suspend fun read(request: AddonRequest): StoredAnswer? {
        val now = nowMillis()
        val row =
            withContext(io) {
                attempt {
                    queries.read(source(request), request.kind.key, request.path).executeAsOneOrNull()?.let { row ->
                        val body = row.body?.let(::unzip)
                        row.used_at to StoredAnswer(body, row.received_at, row.fresh_until, row.usable_until)
                    }
                }
            } ?: return null
        val (usedAt, answer) = row
        // Written rarely: reading must not turn into writing.
        if (now - usedAt >= TOUCH_MILLIS) {
            withContext(writer) { attempt { queries.touch(now, source(request), request.kind.key, request.path) } }
        }
        return answer
    }

    suspend fun save(
        request: AddonRequest,
        answer: StoredAnswer,
    ) {
        withContext(writer) {
            attempt {
                val body = answer.body?.let(::zip)
                // Android reads a row through a window of about 2 MB.
                if (body == null || body.size <= LARGEST_BODY) {
                    queries.transaction {
                        queries.save(
                            source = source(request),
                            kind = request.kind.key,
                            request = request.path,
                            received_at = answer.receivedAt,
                            fresh_until = answer.freshUntil,
                            usable_until = answer.usableUntil,
                            used_at = nowMillis(),
                            size = (body?.size ?: 0) + ROW_BYTES,
                            body = body,
                        )
                        makeRoom()
                    }
                }
            }
        }
    }

    /** What the add-on said still counts, but no longer as fresh. */
    suspend fun expire(manifestUrl: String) {
        withContext(writer) { attempt { queries.expire(source(manifestUrl)) } }
    }

    suspend fun forget(request: AddonRequest) {
        withContext(writer) { attempt { queries.forget(source(request), request.kind.key, request.path) } }
    }

    suspend fun close() {
        withContext(writer) { if (lazyDriver.isInitialized()) lazyDriver.value.close() }
    }

    private fun makeRoom() {
        var total = queries.totalSize().executeAsOne()
        if (total <= limitBytes) return
        // A little more than needed, so that not every following answer has to make room again.
        val target = limitBytes - limitBytes / 10
        while (total > target) {
            val oldest = queries.longestUnused(BATCH).executeAsList().ifEmpty { return }
            for (row in oldest) {
                if (total <= target) return
                queries.delete(row.id)
                total -= row.size
            }
        }
    }

    private fun <T> attempt(block: () -> T): T? =
        try {
            block()
        } catch (error: Exception) {
            log.w { "The cache is not usable: ${error::class.simpleName}" }
            null
        }

    /** The address of an add-on may hold a personal key and is therefore not stored. */
    private fun source(request: AddonRequest) =
        when (request.kind) {
            RequestKind.Intro -> INTRO_DB

            RequestKind.AnimeIds -> ARM

            RequestKind.SkipTimes -> ANI_SKIP

            RequestKind.TitleFacts,
            RequestKind.TitleRatings,
            RequestKind.SimilarTitles,
            RequestKind.TitleLists,
            RequestKind.FilmSeries,
            -> TRAKT

            else -> source(request.manifestUrl)
        }

    private fun source(manifestUrl: String) = manifestUrl.encodeUtf8().sha256().hex()

    private fun zip(body: String): ByteArray {
        val zipped = Buffer()
        GzipSink(zipped).buffer().use { it.writeUtf8(body) }
        return zipped.readByteArray()
    }

    private fun unzip(body: ByteArray): String = GzipSource(Buffer().write(body)).buffer().use { it.readUtf8() }

    internal companion object {
        const val INTRO_DB = "introdb"
        const val ARM = "arm"
        const val ANI_SKIP = "aniskip"
        const val TRAKT = "trakt"
        const val LARGEST_BODY = 1_500_000

        /** What a row takes besides its body, roughly. Without it, "nothing found" would cost nothing. */
        const val ROW_BYTES = 200L
        const val TOUCH_MILLIS = 60 * 60_000L
        const val BATCH = 50L
    }
}
