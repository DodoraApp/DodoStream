package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.data.db.user.History
import app.dodora.dodostream.core.data.db.user.ListedEpisodes
import app.dodora.dodostream.core.data.db.user.MyList
import app.dodora.dodostream.core.data.db.user.Season
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.EpisodeState
import app.dodora.dodostream.core.model.library.HistoryEntry
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.JournalTitle
import app.dodora.dodostream.core.model.library.ListEntry
import app.dodora.dodostream.core.model.library.SavedPosition
import app.dodora.dodostream.core.model.library.TimeKind
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.rules.ContinueFacts
import app.dodora.dodostream.core.data.db.user.ContinueFacts as ContinueRow

// Database rows as the types of the app.

internal fun ContinueRow.toFacts() =
    ContinueFacts(
        title =
            JournalTitle(
                id = TitleId(id),
                kind = TitleKind.stored(kind),
                type = type,
                contentId = content_id,
                defaultVideoId = default_video_id,
                name = name,
                year = year?.toInt(),
                poster = poster,
                posterShape = poster_shape,
                background = background,
                logo = logo,
            ),
        lastPlay = last_at?.let { ContinueFacts.LastPlay(it, hasExactTime = last_time_kind == TimeKind.Exact.key) },
        stopped =
            position(position_ms, duration_ms, updated_at)?.let { position ->
                val episode =
                    episode(pos_key, pos_season, pos_number, pos_video_id, pos_name, pos_image, pos_released_at, pos_runtime_ms)
                ContinueFacts.Stopped(episode, position)
            },
        next =
            episode(
                next_key,
                next_season,
                next_number,
                next_video_id,
                next_name,
                next_image,
                next_released_at,
                next_runtime_ms,
            ),
        nextPosition = position(next_position_ms, next_duration_ms, next_updated_at),
        hidden = hidden_at?.let { ContinueFacts.Hidden(it, has_new_episode) },
        show = show,
    )

internal fun Season.toState(watchedElsewhere: Set<String>) =
    EpisodeState(
        episode =
            JournalEpisode(
                key = EpisodeKey.stored(episode_key),
                season = season?.toInt(),
                number = number?.toInt(),
                videoId = video_id,
                name = name,
                image = image,
                releasedAt = released_at,
                runtimeMs = runtime_ms,
            ),
        timesWatched = times_watched.toInt(),
        isWatchedElsewhere = episode_key in watchedElsewhere,
        position = position(position_ms, duration_ms, updated_at),
    )

internal fun History.toEntry() =
    HistoryEntry(
        id = PlayId(play_id),
        playedAt = played_at,
        title =
            JournalTitle(
                id = TitleId(id),
                kind = TitleKind.stored(kind),
                type = type,
                contentId = content_id,
                defaultVideoId = default_video_id,
                name = name,
                year = year?.toInt(),
                poster = poster,
                posterShape = poster_shape,
                background = background,
                logo = logo,
            ),
        episode = episode(episode_key, season, number, video_id, episode_name, image, released_at, runtime_ms),
    )

internal fun MyList.toEntry() =
    ListEntry(
        title =
            JournalTitle(
                id = TitleId(id),
                kind = TitleKind.stored(kind),
                type = type,
                contentId = content_id,
                defaultVideoId = default_video_id,
                name = name,
                year = year?.toInt(),
                poster = poster,
                posterShape = poster_shape,
                background = background,
                logo = logo,
            ),
        addedAt = added_at,
        isStarted = started,
    )

internal fun ListedEpisodes.toEpisode() =
    JournalEpisode(
        key = EpisodeKey.stored(episode_key),
        season = season?.toInt(),
        number = number?.toInt(),
        videoId = video_id,
        name = name,
        image = image,
        releasedAt = released_at,
        runtimeMs = runtime_ms,
    )

/** Null for the title itself. Numbers come from the key when the episode list has not arrived yet. */
internal fun episode(
    key: String?,
    season: Long?,
    number: Long?,
    videoId: String?,
    name: String?,
    image: String?,
    releasedAt: Long?,
    runtimeMs: Long?,
): JournalEpisode? {
    if (key == null || key == EpisodeKey.Title.value) return null
    val known = JournalEpisode.of(EpisodeKey.stored(key))
    return known.copy(
        season = season?.toInt() ?: known.season,
        number = number?.toInt() ?: known.number,
        videoId = videoId,
        name = name,
        image = image,
        releasedAt = releasedAt,
        runtimeMs = runtimeMs,
    )
}

private fun position(
    positionMs: Long?,
    durationMs: Long?,
    updatedAt: Long?,
): SavedPosition? =
    if (positionMs == null || durationMs == null || updatedAt == null) null else SavedPosition(positionMs, durationMs, updatedAt)
