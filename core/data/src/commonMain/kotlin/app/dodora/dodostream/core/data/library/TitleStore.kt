package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.Title
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ExternalId
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.LibraryTitle
import app.dodora.dodostream.core.model.library.TitleAnswer
import app.dodora.dodostream.core.model.library.TitleFields
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import app.dodora.dodostream.core.model.library.canBeOneTitle
import app.dodora.dodostream.core.model.library.externalIdOf
import app.dodora.dodostream.core.model.library.hasScopes
import app.dodora.dodostream.core.model.library.ownIds
import app.dodora.dodostream.core.model.library.scope
import app.dodora.dodostream.core.model.library.searchName
import app.dodora.dodostream.core.model.rules.filledWith
import app.dodora.dodostream.core.model.rules.updatedWith
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

interface TitleRepository {
    /** The title now and after every change. Null once it is gone, also because it became part of another title. */
    fun title(id: TitleId): Flow<LibraryTitle?>

    /**
     * Finds the title [source] speaks of, or adds it, and stores what is new. If the source shows that two titles are one,
     * they are merged, so numbers known before may no longer exist.
     */
    suspend fun ensure(
        profile: ProfileId,
        source: TitleSource,
    ): TitleId

    /**
     * Stores what [source] says about a title the library has. Loaded without any answer it only notes the failed try.
     * Returns the title that holds the data now, or null if the title was deleted meanwhile.
     */
    suspend fun refresh(
        title: TitleId,
        source: TitleSource,
    ): TitleId?
}

/** The titles the library knows, one set per profile. [now] is the clock in epoch milliseconds. */
class TitleStore(
    private val store: UserStore,
    private val now: () -> Long,
) : TitleRepository {
    override fun title(id: TitleId): Flow<LibraryTitle?> =
        store
            .observe { titleQueriesQueries.title(id.value) }
            .map { rows -> rows.firstOrNull()?.toLibraryTitle() }
            .distinctUntilChanged()

    override suspend fun ensure(
        profile: ProfileId,
        source: TitleSource,
    ): TitleId = store.write { saveTitle(profile, source, now()) }

    override suspend fun refresh(
        title: TitleId,
        source: TitleSource,
    ): TitleId? = store.write { findTitle(title)?.let { applySource(title, source, now()) } }

    /** The titles to load next, the most visible first. */
    suspend fun due(
        profile: ProfileId,
        limit: Int,
    ): List<TitleId> = store.read { titleQueriesQueries.dueTitles(profile.value, now(), limit.toLong()).executeAsList().map(::TitleId) }

    /** Runs once at start: removes what nobody needs any more. */
    suspend fun cleanUp() =
        store.write {
            val now = now()
            with(titleQueriesQueries) {
                // First the plays, because they hold their titles.
                deleteForgottenPlays(now - KEEP_REMOVED_PLAYS)
                deleteUnusedTitles(now - KEEP_UNUSED_TITLES)
                clearExpiredStreams(now)
                deleteUnusedAddons()
            }
        }

    private companion object {
        val KEEP_REMOVED_PLAYS = 90.days.inWholeMilliseconds
        val KEEP_UNUSED_TITLES = 1.days.inWholeMilliseconds
    }
}

/** [TitleRepository.ensure] inside a transaction, for a writer that adds a title together with its first use. */
internal fun UserDatabase.saveTitle(
    profile: ProfileId,
    source: TitleSource,
    now: Long,
): TitleId {
    val answer = requireNotNull(source.answers.firstOrNull()) { "a new title needs at least one answer" }
    val title =
        findTitle(profile, answer)
            ?: TitleId(titleQueriesQueries.insertTitle(profile.value, answer.kind.key, answer.type, answer.contentId, now).executeAsOne())
    return applySource(title, source, now)
}

internal fun UserDatabase.findTitle(id: TitleId): Title? = titleQueriesQueries.title(id.value).executeAsOneOrNull()

internal fun UserDatabase.aliases(title: TitleId): List<ExternalId> =
    titleQueriesQueries.aliasesOfTitle(title.value) { source, value -> ExternalId(IdSource.of(source), value) }.executeAsList()

private fun UserDatabase.titleOf(
    profile: Long,
    kind: String,
    id: ExternalId,
): TitleId? = titleQueriesQueries.titleOfAlias(profile, kind, id.source.key, id.value).executeAsOneOrNull()?.let(::TitleId)

internal fun UserDatabase.findTitle(
    profile: ProfileId,
    answer: TitleAnswer,
): TitleId? {
    val ids = answer.ownIds()

    fun owner(id: ExternalId) = titleOf(profile.value, answer.kind.key, id)
    // The ID of the answer itself is certain. The others count only if they fit to what is known about their title.
    return owner(ids.first())
        ?: externalIdOf(answer.contentId)?.let(::owner)
        ?: ids.firstNotNullOfOrNull { id -> owner(id)?.takeIf { canBeOneTitle(answer.kind, ids, aliases(it)) } }
}

private fun UserDatabase.applySource(
    title: TitleId,
    source: TitleSource,
    now: Long,
): TitleId {
    val kind = checkNotNull(findTitle(title)).kind
    var current = title
    val answers =
        source.answers.filter { answer ->
            val fits = answer.kind.key == kind && meansTheSame(current, answer)
            if (fits) current = link(current, answer)
            fits
        }

    val row = checkNotNull(findTitle(current))
    val stored = row.toFields()
    val fields =
        when (source) {
            is TitleSource.Hint -> answers.fold(stored) { known, answer -> known.filledWith(answer.fields) }
            is TitleSource.Loaded -> stored.updatedWith(answers.map { it.fields }, source.everyAddonAnswered)
        }
    if (fields != stored) writeFields(current, fields)
    newEpisodeList(row, source, answers)?.let { replaceEpisodes(current, it.episodes, it.addon) }
    if (source is TitleSource.Loaded) planRefresh(row, fields, source, now)
    return current
}

/** An add-on asked for a broadcast block may answer with the whole show. That answer is about another title. */
private fun UserDatabase.meansTheSame(
    title: TitleId,
    answer: TitleAnswer,
): Boolean {
    if (!answer.kind.hasScopes) return true
    val answered = externalIdOf(answer.contentId)?.source?.scope ?: return true
    val known = aliases(title).scope ?: return true
    return answered == known
}

/** Stores the IDs [answer] names and merges the titles they belong to. Returns the title that holds everything then. */
private fun UserDatabase.link(
    title: TitleId,
    answer: TitleAnswer,
): TitleId {
    val row = checkNotNull(findTitle(title))
    var current = title
    var known = aliases(title)
    val named = answer.ownIds().filter { canBeOneTitle(answer.kind, known, listOf(it)) }
    for (id in named) {
        if (!canBeOneTitle(answer.kind, known, listOf(id))) continue
        val owner = titleOf(row.profile_id, row.kind, id)
        if (owner == null) {
            titleQueriesQueries.insertAlias(row.profile_id, row.kind, id.source.key, id.value, current.value)
        } else if (owner != current && canBeOneTitle(answer.kind, known + named, aliases(owner))) {
            current = mergeTitles(current, owner) ?: continue
        }
        known = aliases(current)
    }
    return current
}

/** Episodes come from one add-on as a whole. While one failed, a stored list is replaced only by its own add-on. */
private fun UserDatabase.newEpisodeList(
    title: Title,
    source: TitleSource,
    answers: List<TitleAnswer>,
): TitleAnswer? {
    val lists = answers.filter { it.episodes.isNotEmpty() }
    val everyoneAnswered = source is TitleSource.Loaded && source.everyAddonAnswered
    return when {
        everyoneAnswered || !hasEpisodeList(TitleId(title.id)) -> lists.firstOrNull()
        source is TitleSource.Loaded -> lists.find { it.addon != null && it.addon?.value == title.episode_addon_id }
        else -> null
    }
}

private fun UserDatabase.planRefresh(
    title: Title,
    fields: TitleFields,
    source: TitleSource.Loaded,
    now: Long,
) {
    val failures = if (source.everyAddonAnswered) 0 else title.failures + 1
    val mayGrow = title.kind == TitleKind.Series.key && fields.ended != true
    val wait =
        when {
            failures == 1L -> 1.hours
            failures > 1L || mayGrow -> 1.days
            else -> 7.days
        }
    titleQueriesQueries.updateRefresh(
        now + wait.inWholeMilliseconds,
        triedAt = if (source.asked) now else title.tried_at,
        failures = failures,
        title = title.id,
    )
}

internal fun UserDatabase.writeFields(
    title: TitleId,
    fields: TitleFields,
) = titleQueriesQueries.updateFields(
    name = fields.name.orEmpty(),
    searchName = searchName(fields.name.orEmpty()),
    year = fields.year?.toLong(),
    releasedAt = fields.releasedAt,
    runtimeMs = fields.runtimeMs,
    ended = fields.ended?.let { if (it) 1L else 0L },
    poster = fields.poster,
    posterShape = fields.posterShape,
    background = fields.background,
    logo = fields.logo,
    defaultVideoId = fields.defaultVideoId,
    title = title.value,
)

internal fun Title.toFields() =
    TitleFields(
        name = name.ifEmpty { null },
        year = year?.toInt(),
        releasedAt = released_at,
        runtimeMs = runtime_ms,
        ended = ended?.let { it == 1L },
        poster = poster,
        posterShape = poster_shape,
        background = background,
        logo = logo,
        defaultVideoId = default_video_id,
    )

private fun Title.toLibraryTitle() =
    LibraryTitle(
        id = TitleId(id),
        profile = ProfileId(profile_id),
        kind = TitleKind.stored(kind),
        type = type,
        contentId = content_id,
        fields = toFields(),
    )
