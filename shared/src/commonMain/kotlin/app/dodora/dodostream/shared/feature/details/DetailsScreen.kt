package app.dodora.dodostream.shared.feature.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.platform.PlatformUi
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoLoadingFade
import app.dodora.dodostream.core.designsystem.component.DodoMediaRail
import app.dodora.dodostream.core.designsystem.component.DodoMediaRailSkeleton
import app.dodora.dodostream.core.designsystem.component.DodoMenuAnchor
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoOverflowMenu
import app.dodora.dodostream.core.designsystem.component.DodoPeopleRail
import app.dodora.dodostream.core.designsystem.component.DodoPerson
import app.dodora.dodostream.core.designsystem.component.DodoSeasonArt
import app.dodora.dodostream.core.designsystem.component.DodoSeasonHeader
import app.dodora.dodostream.core.designsystem.component.DodoSeasonOverview
import app.dodora.dodostream.core.designsystem.component.DodoSectionHeader
import app.dodora.dodostream.core.designsystem.component.DodoStageRowScope
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.DodoTitlePage
import app.dodora.dodostream.core.designsystem.component.DodoVideoCard
import app.dodora.dodostream.core.designsystem.component.MediaCardSize
import app.dodora.dodostream.core.designsystem.component.titlePageGutter
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_no_browser
import app.dodora.dodostream.core.designsystem.resources.common_more_options
import app.dodora.dodostream.core.designsystem.resources.details_composer
import app.dodora.dodostream.core.designsystem.resources.details_creator
import app.dodora.dodostream.core.designsystem.resources.details_director
import app.dodora.dodostream.core.designsystem.resources.details_episodes
import app.dodora.dodostream.core.designsystem.resources.details_failed
import app.dodora.dodostream.core.designsystem.resources.details_filler
import app.dodora.dodostream.core.designsystem.resources.details_guest_star
import app.dodora.dodostream.core.designsystem.resources.details_mark_season_unwatched
import app.dodora.dodostream.core.designsystem.resources.details_mark_season_watched
import app.dodora.dodostream.core.designsystem.resources.details_mark_unwatched
import app.dodora.dodostream.core.designsystem.resources.details_mark_watched
import app.dodora.dodostream.core.designsystem.resources.details_marked_unwatched
import app.dodora.dodostream.core.designsystem.resources.details_marked_watched
import app.dodora.dodostream.core.designsystem.resources.details_people
import app.dodora.dodostream.core.designsystem.resources.details_producer
import app.dodora.dodostream.core.designsystem.resources.details_recap
import app.dodora.dodostream.core.designsystem.resources.details_trailer
import app.dodora.dodostream.core.designsystem.resources.details_trailers
import app.dodora.dodostream.core.designsystem.resources.details_writer
import app.dodora.dodostream.core.designsystem.resources.home_my_list
import app.dodora.dodostream.core.designsystem.resources.home_new_episode
import app.dodora.dodostream.core.designsystem.resources.streams_choose
import app.dodora.dodostream.core.designsystem.resources.title_episode_out_on
import app.dodora.dodostream.core.designsystem.resources.title_not_released
import app.dodora.dodostream.core.designsystem.resources.title_out_on
import app.dodora.dodostream.core.designsystem.resources.title_play
import app.dodora.dodostream.core.designsystem.resources.title_play_episode
import app.dodora.dodostream.core.designsystem.resources.title_resume
import app.dodora.dodostream.core.designsystem.resources.title_resume_episode
import app.dodora.dodostream.core.designsystem.resources.title_watch_live
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PersonRole
import app.dodora.dodostream.core.model.library.MarkScope
import app.dodora.dodostream.core.model.rules.MainAction
import app.dodora.dodostream.shared.feature.downloads.offersDownloads
import app.dodora.dodostream.shared.feature.downloads.rememberDownloadActions
import app.dodora.dodostream.shared.feature.downloads.statusText
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.dayText
import app.dodora.dodostream.shared.title.label
import app.dodora.dodostream.shared.title.meta
import app.dodora.dodostream.shared.title.minutesLeft
import app.dodora.dodostream.shared.title.progress
import app.dodora.dodostream.shared.title.seasonName
import app.dodora.dodostream.shared.title.timeLeft
import app.dodora.dodostream.shared.title.toStageTitle
import com.composables.icons.lucide.CalendarClock
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.ListVideo
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Plus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Everything about one title: what to do with it first, then its episodes, people and trailers. */
@Composable
internal fun DetailsScreen(
    viewModel: DetailsViewModel,
    onPlay: (PlayTarget) -> Unit,
    onChooseStream: (PlayTarget) -> Unit,
    /** With the episodes that follow the choice for the first one. */
    onDownload: (PlayTarget, others: List<EpisodeKey>) -> Unit,
    onSearch: (String) -> Unit,
    onOpen: (ShownTitle) -> Unit,
    onCollection: (ShownTitle) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val now = remember(viewModel) { viewModel.now }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val openCollection by rememberUpdatedState(onCollection)
    LaunchedEffect(state.title.key, state.title.isCollection) {
        if (state.title.isCollection) openCollection(state.title)
    }
    // Details can be the first place that reveals the block. Never show film actions while changing to the collection page.
    if (state.title.isCollection) return
    val messages = koinInject<AppMessages>()
    val actions =
        remember(viewModel, messages, onPlay, onChooseStream, onSearch) {
            fun withTarget(
                key: EpisodeKey,
                then: (PlayTarget) -> Unit,
            ) {
                viewModel.viewModelScope.launch { viewModel.target(key)?.let(then) }
            }
            DetailsActions(
                play = { withTarget(it, onPlay) },
                chooseStream = { withTarget(it, onChooseStream) },
                toggleMyList = { viewModel.toggleMyList() },
                chooseSeason = viewModel::chooseSeason,
                mark = { name, scope, watched ->
                    viewModel.viewModelScope.launch {
                        val undo = viewModel.mark(scope, watched) ?: return@launch
                        val text = if (watched) Res.string.details_marked_watched else Res.string.details_marked_unwatched
                        messages.show(AppMessage(text, name, undo = undo::undo))
                    }
                },
                searchPerson = onSearch,
                retry = viewModel::retry,
            )
        }
    val known by viewModel.downloaded.collectAsStateWithLifecycle()
    val downloadActions = rememberDownloadActions(onChooseStream = { onDownload(it, emptyList()) })
    val downloads =
        if (offersDownloads() && state.title.isDownloadable) {
            DetailsDownloads(
                known = known,
                actions = downloadActions,
                start = { first, others ->
                    viewModel.viewModelScope.launch { viewModel.target(first)?.let { onDownload(it, others) } }
                },
            )
        } else {
            null
        }
    // As values: the page builds its rows anew only when what they are made of is another one.
    val extras = viewModel.extras.collectAsStateWithLifecycle().value
    val myList = viewModel.myList.collectAsStateWithLifecycle().value
    val similar = viewModel.similar.collectAsStateWithLifecycle().value
    val films = (extras as? DetailsExtras.On)?.series
    // A film of the series above does not stand here again.
    val related =
        remember(similar, films) {
            similar.titles?.filterNot { title -> films?.titles.orEmpty().any { it.id == title.id } }
        }
    // Only YouTube may have an app of its own where there is no browser.
    val platform = koinInject<PlatformUi>()
    val hasBrowser = remember(platform) { platform.hasBrowser() }
    val page = if (hasBrowser) state else state.copy(trailers = state.trailers.filter { it.youTubeId != null })
    DetailsPage(page, extras, actions, downloads, onBack, now, modifier) {
        val on = extras as? DetailsExtras.On
        when (on?.answered ?: extras) {
            DetailsExtras.Undecided -> {
                row(OFFER_ROW) { ExtrasOffer(isLoading = on != null, similar.fromAddons, viewModel::answerExtras) }
            }

            DetailsExtras.Declined -> {
                row(OFF_ROW) { ExtrasOff(isLoading = on != null, similar.fromAddons) { viewModel.answerExtras(true) } }
            }

            else -> {}
        }
        on?.series?.let {
            row("collection") { ExtraTitles(it.name, "collection", it.titles, myList, onOpen, viewModel::toggleMyList) }
        }
        if (related == null || related.isNotEmpty()) {
            row("related") {
                LaunchedEffect(viewModel) { viewModel.askSimilar() }
                SimilarTitles(related, myList, onOpen, viewModel::toggleMyList)
            }
        }
    }
}

private class DetailsActions(
    val play: (EpisodeKey) -> Unit,
    val chooseStream: (EpisodeKey) -> Unit,
    val toggleMyList: () -> Unit,
    val chooseSeason: (Int?) -> Unit,
    /** The name is for the message. */
    val mark: (name: String, scope: MarkScope, watched: Boolean) -> Unit,
    /** By name, because no add-on has an ID for people. */
    val searchPerson: (String) -> Unit,
    val retry: () -> Unit,
)

@Composable
private fun DetailsPage(
    state: DetailsState,
    extras: DetailsExtras,
    actions: DetailsActions,
    downloads: DetailsDownloads?,
    onBack: () -> Unit,
    now: Long,
    modifier: Modifier = Modifier,
    moreRows: DodoStageRowScope.() -> Unit,
) {
    val hasNothingToPlay = state.action is MainAction.Wait || (state.action == null && state.isIncomplete)
    DodoTitlePage(
        title = state.title.toStageTitle().copy(isComplete = !state.isLoading).with(state.title, state.facts, extras),
        badge = if (state.hasNewEpisode) stringResource(Res.string.home_new_episode) else null,
        onBack = onBack,
        mainAction = { width ->
            val action = state.action
            // One place for every state of the button, so that focus stays on it while it learns what it does.
            if (action is MainAction.Wait) {
                WaitText(action, now)
            } else if (!hasNothingToPlay) {
                MainButton(action, actions, width)
            }
        },
        moreActions = {
            DodoButton(
                text = stringResource(Res.string.home_my_list),
                onClick = actions.toggleMyList,
                variant = DodoButtonVariant.Secondary,
                icon = if (state.isInMyList) Lucide.Check else Lucide.Plus,
                modifier = Modifier.testTag("details-my-list").screenFocus("my-list", initial = hasNothingToPlay),
            )
            if (state.action == null && state.isLoading) {
                // The room of the buttons that follow, so the ones beside them stay where they are.
                repeat(if (downloads != null) 2 else 1) { Spacer(Modifier.size(DodoDimens.components.buttonHeight)) }
                return@DodoTitlePage
            }
            if (downloads != null) DownloadButton(state, downloads)
            val playKey =
                when (val action = state.action) {
                    is MainAction.Play -> action.episode?.key ?: EpisodeKey.Title
                    MainAction.WatchLive -> EpisodeKey.Title
                    is MainAction.Wait, null -> null
                }
            val more =
                listOfNotNull(playKey?.let { chooseStreamItem(it, actions) }) +
                    markActions(state.title.name, MarkScope.WholeTitle, state.marks, actions)
            if (more.isNotEmpty()) {
                DodoOverflowMenu(
                    items = more,
                    contentDescription = stringResource(Res.string.common_more_options),
                    modifier = Modifier.testTag("details-more").screenFocus("more"),
                )
            }
        },
        modifier = modifier.testTag("details"),
    ) {
        if (state.isIncomplete) {
            row("incomplete") {
                DodoNotice(
                    text = stringResource(Res.string.details_failed),
                    onRetry = actions.retry,
                    modifier = Modifier.padding(horizontal = titlePageGutter()).testTag("details-failed"),
                )
            }
        }
        if (state.seasons != null || (state.action == null && state.isLoading)) {
            row("episodes") {
                DodoLoadingFade(
                    isLoading = state.seasons == null,
                    placeholder = {
                        DodoMediaRailSkeleton(
                            cardSize = MediaCardSize.Landscape,
                            contentPadding = PaddingValues(horizontal = titlePageGutter()),
                            modifier = Modifier.testTag("details-loading"),
                        )
                    },
                    waits = false,
                ) { state.seasons?.let { Episodes(it, state.title.backdropUrl, actions, downloads, now) } }
            }
        }
        if (state.people.isNotEmpty()) row("people") { People(state.people, actions.searchPerson) }
        if (state.trailers.isNotEmpty()) row("trailers") { Trailers(state.trailers) }
        moreRows()
    }
}

/** There from the start, so that focus has its place. What it does comes a moment later; until then OK does nothing. */
@Composable
private fun MainButton(
    action: MainAction?,
    actions: DetailsActions,
    modifier: Modifier = Modifier,
) {
    val isLate by produceState(false, action == null) {
        value = false
        if (action != null) return@produceState
        delay(LATE_MILLIS)
        value = true
    }
    val play = action as? MainAction.Play
    DodoButton(
        text = action?.text() ?: stringResource(Res.string.title_play),
        onClick = { if (action != null) actions.play(play?.episode?.key ?: EpisodeKey.Title) },
        icon = Lucide.Play,
        loading = isLate,
        modifier = modifier.testTag("details-action").screenFocus("action", initial = true),
    )
}

@Composable
private fun MainAction.text(): String =
    when (this) {
        is MainAction.Play -> {
            val season = episode?.season
            val number = episode?.number
            val isNumbered = season != null && number != null
            val left = position?.minutesLeft
            val text =
                when {
                    isNumbered && position != null -> stringResource(Res.string.title_resume_episode, season, number)
                    isNumbered -> stringResource(Res.string.title_play_episode, season, number)
                    position != null -> stringResource(Res.string.title_resume)
                    else -> stringResource(Res.string.title_play)
                }
            if (left == null) text else "$text · ${timeLeft(left)}"
        }

        MainAction.WatchLive -> {
            stringResource(Res.string.title_watch_live)
        }

        is MainAction.Wait -> {
            ""
        }
    }

@Composable
private fun WaitText(
    wait: MainAction.Wait,
    now: Long,
) {
    val day = wait.at?.let { dayText(it, now) }
    val season = wait.episode?.season
    val number = wait.episode?.number
    Row(
        modifier = Modifier.heightIn(min = DodoDimens.components.buttonHeight).padding(end = DodoDimens.spacing.s).testTag("details-wait"),
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DodoIcon(Lucide.CalendarClock, contentDescription = null, size = DodoDimens.iconSizes.small)
        DodoText(
            text =
                when {
                    day == null -> stringResource(Res.string.title_not_released)
                    season != null && number != null -> stringResource(Res.string.title_episode_out_on, season, number, day)
                    else -> stringResource(Res.string.title_out_on, day)
                },
            style = DodoTheme.typography.button,
        )
    }
}

@Composable
private fun chooseStreamItem(
    key: EpisodeKey,
    actions: DetailsActions,
) = DodoMenuItem(stringResource(Res.string.streams_choose), { actions.chooseStream(key) }, icon = Lucide.ListVideo)

/** At most the two entries that change something. */
@Composable
private fun markActions(
    name: String,
    scope: MarkScope,
    marks: Marks,
    actions: DetailsActions,
): List<DodoMenuItem> {
    val isSeason = scope is MarkScope.Season
    return buildList {
        if (marks.watched) {
            val label = if (isSeason) Res.string.details_mark_season_watched else Res.string.details_mark_watched
            add(DodoMenuItem(stringResource(label), { actions.mark(name, scope, true) }, icon = Lucide.Eye))
        }
        if (marks.unwatched) {
            val label = if (isSeason) Res.string.details_mark_season_unwatched else Res.string.details_mark_unwatched
            add(DodoMenuItem(stringResource(label), { actions.mark(name, scope, false) }, icon = Lucide.EyeOff))
        }
    }
}

@Composable
private fun Episodes(
    seasons: DetailsSeasons,
    backdropUrl: String?,
    actions: DetailsActions,
    downloads: DetailsDownloads?,
    now: Long,
) {
    val names = seasons.numbers.map { seasonName(it, seasons.names[it]) }
    val name = seasonName(seasons.selected, seasons.names[seasons.selected])
    val marks = markActions(name, MarkScope.Season(seasons.selected), seasons.marks, actions)
    val more = marks + downloads?.let { seasonItems(seasons, it) }.orEmpty()
    val hasOverviews = seasons.episodes.any { it.overview != null }
    // A mark or rating beside the time takes more than one line in many languages.
    val metaLines = if (seasons.episodes.any { it.isFiller || it.isRecap || it.rating != null }) 2 else 1
    val title = stringResource(Res.string.details_episodes)
    Box(Modifier.testTag("details-episodes")) {
        // Behind the rail and as high as it, so that it takes no room.
        DodoSeasonArt(seasons.posterUrl, Modifier.matchParentSize())
        DodoMediaRail(
            title = title,
            items = seasons.episodes,
            key = { it.key.value },
            cardSize = MediaCardSize.Landscape,
            contentPadding = PaddingValues(horizontal = titlePageGutter()),
            startKey = seasons.next?.value,
            // The number, because a name may arrive later.
            focusId = "episodes-${seasons.selected}",
            header =
                if (names.size < 2 && seasons.overview == null) {
                    null
                } else {
                    {
                        Column {
                            if (names.size < 2) {
                                DodoSectionHeader(title, Modifier.padding(horizontal = titlePageGutter()))
                            } else {
                                DodoSeasonHeader(
                                    seasons = names,
                                    selectedIndex = seasons.numbers.indexOf(seasons.selected),
                                    onSelectedIndexChange = { actions.chooseSeason(seasons.numbers[it]) },
                                    menu = {
                                        DodoOverflowMenu(
                                            items = more,
                                            contentDescription = stringResource(Res.string.common_more_options),
                                            modifier = Modifier.testTag("details-season-more"),
                                        )
                                    },
                                    modifier = Modifier.testTag("details-seasons"),
                                )
                            }
                            seasons.overview?.let { DodoSeasonOverview(name, it) }
                        }
                    }
                },
        ) { episode ->
            EpisodeCard(episode, backdropUrl, metaLines, if (hasOverviews) OVERVIEW_LINES else 0, actions, downloads, now)
        }
    }
}

@Composable
private fun EpisodeCard(
    episode: DetailsEpisode,
    backdropUrl: String?,
    metaLines: Int,
    overviewLines: Int,
    actions: DetailsActions,
    downloads: DetailsDownloads?,
    now: Long,
) {
    val facts = episode.state.episode
    val name = facts.label()
    val isWatched = episode.state.isWatched
    val marks = Marks(watched = !isWatched && episode.isReleased, unwatched = isWatched)
    val play = DodoMenuItem(stringResource(Res.string.title_play), { actions.play(episode.key) }, icon = Lucide.Play)
    val chooseStream = chooseStreamItem(episode.key, actions)
    val download = downloads?.known?.get(episode.key)
    val filler = stringResource(Res.string.details_filler)
    val recap = stringResource(Res.string.details_recap)
    val items =
        listOf(play, chooseStream) + downloads?.let { episodeItems(name, episode, it) }.orEmpty() +
            markActions(name, MarkScope.Episode(episode.key), marks, actions)
    DodoMenuAnchor(items = items) { openMenu ->
        DodoVideoCard(
            imageUrl = facts.image ?: backdropUrl,
            title = name,
            // An empty line keeps the cards equally high.
            meta =
                listOfNotNull(
                    filler.takeIf { episode.isFiller },
                    recap.takeIf { episode.isRecap },
                    download?.statusText(),
                    episode.state.meta(now),
                    episode.rating?.let { "${it.oneDecimal()}/10" },
                ).joinToString(" · "),
            metaLines = metaLines,
            description = episode.overview,
            descriptionLines = overviewLines,
            progress = episode.state.position?.progress,
            watched = isWatched,
            onClick = { actions.play(episode.key) },
            onLongClick = openMenu,
            modifier = Modifier.testTag("details-episode-${episode.key.value}"),
        )
    }
}

@Composable
private fun People(
    people: List<DetailsPerson>,
    onSearch: (String) -> Unit,
) {
    val roles = PersonRole.entries.associateWith { stringResource(it.label) }
    DodoPeopleRail(
        title = stringResource(Res.string.details_people),
        people =
            remember(people, roles) {
                people.map { DodoPerson(it.name, if (it.role == PersonRole.Actor) it.character else roles[it.role], it.photoUrl) }
            },
        onClick = { onSearch(it.name) },
        focusId = "people",
        modifier = Modifier.testTag("details-people"),
    )
}

/** Below the name of everybody but actors, who have their character there. */
private val PersonRole.label: StringResource
    get() =
        when (this) {
            PersonRole.Actor, PersonRole.GuestStar -> Res.string.details_guest_star
            PersonRole.Director -> Res.string.details_director
            PersonRole.Writer -> Res.string.details_writer
            PersonRole.Producer -> Res.string.details_producer
            PersonRole.Composer -> Res.string.details_composer
            PersonRole.Creator -> Res.string.details_creator
        }

@Composable
private fun Trailers(trailers: List<DetailsTrailer>) {
    val browser = LocalUriHandler.current
    val messages = koinInject<AppMessages>()
    val fallback = stringResource(Res.string.details_trailer)
    DodoMediaRail(
        title = stringResource(Res.string.details_trailers),
        items = trailers,
        key = { it.url },
        cardSize = MediaCardSize.Landscape,
        contentPadding = PaddingValues(horizontal = titlePageGutter()),
        focusId = "trailers",
        modifier = Modifier.testTag("details-trailers"),
    ) { trailer ->
        DodoVideoCard(
            imageUrl = trailer.imageUrl,
            title = trailer.name ?: fallback,
            onClick = {
                try {
                    browser.openUri(trailer.url)
                } catch (_: IllegalArgumentException) {
                    // Many TVs have neither YouTube nor a browser.
                    messages.show(AppMessage(Res.string.addons_no_browser, isError = true))
                }
            },
            modifier = Modifier.testTag("details-trailer-${trailer.youTubeId ?: "web"}"),
        )
    }
}

private const val LATE_MILLIS = 300L
private const val OVERVIEW_LINES = 2
