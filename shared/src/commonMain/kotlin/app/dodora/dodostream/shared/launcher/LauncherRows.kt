package app.dodora.dodostream.shared.launcher

import app.dodora.dodostream.core.data.catalog.Catalog
import app.dodora.dodostream.core.data.catalog.CatalogStore
import app.dodora.dodostream.core.data.home.HomeLayoutStore
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.library.ListRepository
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.home_continue_watching
import app.dodora.dodostream.core.designsystem.resources.home_my_list
import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ContinueItem
import app.dodora.dodostream.core.model.library.JournalTitle
import app.dodora.dodostream.core.model.profile.Profile
import app.dodora.dodostream.core.model.profile.Profiles
import app.dodora.dodostream.core.model.rules.HomeRowId
import app.dodora.dodostream.core.model.rules.HomeRowKeys
import app.dodora.dodostream.shared.feature.home.HomeRowName
import app.dodora.dodostream.shared.feature.home.automaticRows
import app.dodora.dodostream.shared.feature.home.rowNames
import app.dodora.dodostream.shared.feature.home.toCard
import app.dodora.dodostream.shared.language.setLocale
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.playTarget
import app.dodora.dodostream.shared.title.pluralName
import app.dodora.dodostream.shared.title.toShownTitle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getString
import kotlin.time.Duration.Companion.seconds

/**
 * The rows of all profiles on the home screen of the TV. Without a choice that is Continue Watching of the first profile
 * without a PIN. Nobody sees them while the app is open, so they are written when it closes.
 */
class LauncherRows(
    private val host: LauncherHost,
    private val profiles: ProfileStore,
    private val layouts: HomeLayoutStore,
    private val catalogs: CatalogStore,
    private val journal: JournalRepository,
    private val lists: ListRepository,
) {
    private val order = Mutex()
    val isSupported: Boolean get() = host.isSupported

    /** The keys of the rows of [profile] that people see on the home screen. */
    internal suspend fun visible(profile: ProfileId): Set<String> =
        host.visible().filter { it.profile == profile }.mapTo(mutableSetOf()) { it.key }

    /** Puts [row] on the home screen, unless somebody says no to the question of the system. */
    internal suspend fun add(
        profile: ProfileId,
        row: HomeRowId,
    ) {
        val undo = layouts.showOnLauncher(profile, row, isShown = true)
        val _ = write(renew = false)
        if (!host.ask(LauncherRowId(profile, row.key))) undo.undo()
        val _ = write(renew = true)
    }

    internal suspend fun remove(
        profile: ProfileId,
        row: HomeRowId,
    ) {
        val _ = layouts.showOnLauncher(profile, row, isShown = false)
        val _ = write(renew = false)
    }

    /**
     * Brings the home screen up to date from what is on the device. With [renew] the chosen catalogs are asked for first, if
     * they are out of date. True if there are catalogs, which then need this again some time.
     */
    suspend fun write(renew: Boolean): Boolean =
        order.withLock {
            if (!host.isSupported) return@withLock false
            val all = profiles.stored()
            // The app is closed, and nobody has set its language.
            if (profiles.profiles.value == null) setLocale(Profiles(all).face?.language?.code)
            val automatic = all.firstOrNull { !it.locked }
            var hasCatalogs = false
            val rows =
                all.flatMap { profile ->
                    val offered = catalogs.catalogs(profile.id).first()
                    val layout = layouts.layout(profile.id).first()
                    val names = rowNames(offered)
                    val byKey = offered.associateBy { it.key }
                    layout
                        .sorted(automaticRows(offered).map { it.key })
                        .filter { key ->
                            layout.changes[key]?.isOnLauncher ?: (key == HomeRowKeys.CONTINUE && profile == automatic)
                        }.map { key ->
                            val catalog = byKey[key]
                            if (catalog != null) hasCatalogs = true
                            val name = layout.name(key) ?: originalName(key, names[key])
                            LauncherRow(
                                id = LauncherRowId(profile.id, key),
                                name = if (all.size > 1) "${profile.name} · $name" else name,
                                cards = cards(profile, key, catalog, renew),
                            )
                        }
                }
            host.show(rows)
            hasCatalogs
        }

    private suspend fun originalName(
        key: String,
        catalog: HomeRowName?,
    ): String =
        when {
            key == HomeRowKeys.CONTINUE -> getString(Res.string.home_continue_watching)
            key == HomeRowKeys.MY_LIST -> getString(Res.string.home_my_list)
            else -> listOfNotNull(catalog?.name, catalog?.kind?.let { getString(it.pluralName) }, catalog?.addon).joinToString(" · ")
        }

    private suspend fun cards(
        profile: Profile,
        key: String,
        catalog: Catalog?,
        renew: Boolean,
    ): List<LauncherCard>? {
        val cards =
            when {
                key == HomeRowKeys.CONTINUE -> {
                    journal
                        .continueRow(profile.id)
                        .first()
                        .shown
                        .map { it.toLauncherCard(profile.id) }
                }

                catalog == null -> {
                    lists.myList(profile.id).first().map { it.title.toLauncherCard(profile.id) }
                }

                else -> {
                    if (renew) {
                        withTimeoutOrNull(LONGEST_ANSWER) { catalogs.titles(catalog, Importance.Background).first { it.settled } }
                    }
                    catalogs.storedTitles(catalog)?.map { it.toLauncherCard(profile.id, catalog.looksLikeCollection) }
                }
            }
        return cards?.distinctBy { it.key }?.take(CARDS)
    }

    /** What [link] plays now. Null opens the page of its title. */
    internal suspend fun target(link: LauncherLink): PlayTarget? {
        val title = link.resumes?.let(::TitleId) ?: return null
        val item =
            journal
                .continueRow(ProfileId(link.profile))
                .first()
                .shown
                .find { it.title.id == title } ?: return null
        return playTarget(item.toCard().title, title, item.title.defaultVideoId, item.episode)
    }

    private companion object {
        const val CARDS = 20

        /** An add-on that does not answer must not hold up the other rows. */
        val LONGEST_ANSWER = 30.seconds
    }
}

private fun ContinueItem.toLauncherCard(profile: ProfileId): LauncherCard {
    val wide = title.background ?: episode?.image
    return title.toLauncherCard(profile, resumes = title.id).copy(
        pictureUrl = wide ?: title.poster,
        shape = if (wide != null) LauncherCard.Shape.Wide else shapeOf(title.posterShape),
        season = episode?.season,
        episode = episode?.number,
        episodeName = episode?.name,
        positionMs = position?.positionMs,
        durationMs = position?.durationMs?.takeIf { it > 0 },
    )
}

private fun JournalTitle.toLauncherCard(
    profile: ProfileId,
    resumes: TitleId? = null,
) = toShownTitle().toLauncherCard(profile, poster, resumes)

private fun MetaPreview.toLauncherCard(
    profile: ProfileId,
    isFromCollections: Boolean,
) = toShownTitle(isFromCollections).let { it.toLauncherCard(profile, it.posterUrl) }

/** [picture] is the address itself: the home screen knows nothing of the pictures the app keeps. */
private fun ShownTitle.toLauncherCard(
    profile: ProfileId,
    picture: String?,
    resumes: TitleId? = null,
) = LauncherCard(
    key = key,
    kind = kind,
    name = name,
    description = description,
    pictureUrl = picture,
    shape = shapeOf(posterShape),
    // The page loads its description itself, and a row of links has to stay small.
    link = LauncherLink(profile.value, copy(description = null), resumes?.value).stored(),
)

private fun shapeOf(poster: String?) =
    when (poster) {
        "landscape" -> LauncherCard.Shape.Wide
        "square" -> LauncherCard.Shape.Square
        else -> LauncherCard.Shape.Poster
    }
