package app.dodora.dodostream.shared.feature.home

import androidx.compose.runtime.Immutable
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ContinueItem
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.rules.HomeRowId
import app.dodora.dodostream.core.model.rules.HomeRowKeys
import app.dodora.dodostream.shared.artwork.libraryArtwork
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.isLandscapeRow
import app.dodora.dodostream.shared.title.minutesLeft
import app.dodora.dodostream.shared.title.progress
import app.dodora.dodostream.shared.title.toShownTitle

/** What the page has to show. Stored content is [Ready] at once, also while it is renewed. */
@Immutable
internal sealed interface HomeState {
    data object Loading : HomeState

    /** No add-on in use offers anything to browse, and nothing was watched yet. */
    data object NothingToShow : HomeState

    data object Failed : HomeState

    /** There would be something, but this profile hides all of it. */
    data object AllHidden : HomeState

    data class Ready(
        val content: HomeContent,
    ) : HomeState
}

/** What Home shows, free of any wording: the screen turns numbers into text in the user's language. */
@Immutable
internal data class HomeContent(
    val heroes: List<HomeHero>,
    /** In the order of the page. */
    val sections: List<HomeSection> = emptyList(),
    /** Add-ons with a row that could not be loaded, by name. */
    val silentAddons: List<String> = emptyList(),
) {
    val continueWatching: List<HomeResumeCard> get() = sections.firstNotNullOfOrNull { it as? HomeSection.Continue }?.cards.orEmpty()
}

/** One row of the page. [givenName] is what somebody called it instead of its own name. */
@Immutable
internal sealed interface HomeSection {
    val id: HomeRowId
    val givenName: String?

    /** False while they load. */
    val hasTitles: Boolean

    data class Continue(
        val cards: List<HomeResumeCard>,
        override val givenName: String? = null,
        /** Titles somebody took out of the row can be brought back. */
        val hasRemoved: Boolean = false,
    ) : HomeSection {
        override val id = HomeRowId(HomeRowKeys.CONTINUE)
        override val hasTitles = cards.isNotEmpty()
    }

    data class MyList(
        val cards: List<HomeListCard>,
        override val givenName: String? = null,
    ) : HomeSection {
        override val id = HomeRowId(HomeRowKeys.MY_LIST)
        override val hasTitles = cards.isNotEmpty()
    }

    data class Titles(
        val row: HomeRow,
        override val id: HomeRowId,
        override val givenName: String? = null,
    ) : HomeSection {
        override val hasTitles = !row.titles.isNullOrEmpty()
    }
}

internal data class HomeEpisode(
    val season: Int,
    val number: Int,
    val name: String? = null,
)

/** [resume] is the episode the main action continues with; without one it plays from the start. */
@Immutable
internal data class HomeHero(
    val title: ShownTitle,
    /** The name of its row. */
    val source: HomeRowName,
    val resume: HomeEpisode? = null,
    /** Playback stopped halfway. */
    val isStarted: Boolean = false,
    val minutesLeft: Int? = null,
    val hasNewEpisode: Boolean = false,
)

@Immutable
internal data class HomeResumeCard(
    val item: ContinueItem,
    val title: ShownTitle,
    val imageUrl: String?,
    val progress: Float? = null,
    val episode: HomeEpisode? = null,
    val minutesLeft: Int? = null,
    val isNew: Boolean = false,
)

/** A title of My List with its [id] in the library. */
@Immutable
internal data class HomeListCard(
    val id: TitleId,
    val title: ShownTitle,
)

/** The add-on's name of a row, and what tells it apart from another row of the same name. */
internal data class HomeRowName(
    val name: String,
    val kind: TitleKind? = null,
    val addon: String? = null,
)

/** [titles] is null while they load. */
@Immutable
internal data class HomeRow(
    val key: String,
    val name: HomeRowName,
    val titles: List<ShownTitle>?,
    /** The catalog has a page of its own with more titles or genres. */
    val hasMore: Boolean = false,
) {
    /**
     * The row is landscape when most of its pictures are wide, and then every card is. A row of posters shows a square
     * title as a square.
     */
    val isLandscape: Boolean = titles.orEmpty().isLandscapeRow()
}

internal fun ContinueItem.toCard(): HomeResumeCard {
    val journal = title
    return HomeResumeCard(
        item = this,
        title = journal.toShownTitle(),
        imageUrl = (journal.background ?: episode?.image ?: journal.poster)?.let(::libraryArtwork),
        progress = position?.progress,
        episode = homeEpisode(),
        minutesLeft = position?.minutesLeft,
        isNew = isNewEpisode,
    )
}

private fun ContinueItem.homeEpisode(): HomeEpisode? {
    val episode = episode ?: return null
    return HomeEpisode(episode.season ?: return null, episode.number ?: return null, episode.name)
}
