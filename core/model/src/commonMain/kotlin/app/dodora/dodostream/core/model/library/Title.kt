package app.dodora.dodostream.core.model.library

import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId

/** What is known about a title. Null means missing, never "the add-on says there is none". */
data class TitleFields(
    val name: String? = null,
    val year: Int? = null,
    val releasedAt: Long? = null,
    val runtimeMs: Long? = null,
    val ended: Boolean? = null,
    val poster: String? = null,
    val posterShape: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val defaultVideoId: String? = null,
)

/** A title as the library stores it. [type] and [contentId] are the add-on's own words, for requests. */
data class LibraryTitle(
    val id: TitleId,
    val profile: ProfileId,
    val kind: TitleKind,
    val type: String,
    val contentId: String,
    val fields: TitleFields,
)

/**
 * What one source says about a title: an add-on's metadata, a catalog card or an entry of an import.
 *
 * An import has no add-on ID and passes the ID it would ask an add-on for. For an anime that is the ID of the broadcast
 * block (`kitsu:…`, `mal:…`), because [contentId] decides whether the block or the whole show is meant.
 */
data class TitleAnswer(
    val kind: TitleKind,
    val type: String,
    val contentId: String,
    val ids: List<ExternalId> = emptyList(),
    val fields: TitleFields = TitleFields(),
    /** Made by [episodeList]. */
    val episodes: List<Episode> = emptyList(),
    val addon: AddonId? = null,
)

/** Where the knowledge about a title comes from. It decides what may be replaced and when to ask again. */
sealed interface TitleSource {
    val answers: List<TitleAnswer>

    /** A catalog card or an import: fills what is missing and leaves the title due for loading. */
    data class Hint(
        val answer: TitleAnswer,
    ) : TitleSource {
        override val answers get() = listOf(answer)
    }

    /**
     * The add-ons were asked. [answers] are in the user's order of add-ons. Without [everyAddonAnswered] nothing stored
     * is replaced, only gaps are filled. An add-on that knows nothing about the title has answered.
     * Without [asked] all answers were stored ones, and no add-on had to do anything.
     */
    data class Loaded(
        override val answers: List<TitleAnswer>,
        val everyAddonAnswered: Boolean,
        val asked: Boolean = true,
    ) : TitleSource
}
