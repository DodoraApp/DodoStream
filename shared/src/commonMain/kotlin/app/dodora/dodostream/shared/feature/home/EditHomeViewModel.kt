package app.dodora.dodostream.shared.feature.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.catalog.Catalog
import app.dodora.dodostream.core.data.catalog.CatalogStore
import app.dodora.dodostream.core.data.home.HomeLayoutStore
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.library.ListRepository
import app.dodora.dodostream.core.data.library.Undo
import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.rules.HomeLayout
import app.dodora.dodostream.core.model.rules.HomeRowId
import app.dodora.dodostream.core.model.rules.HomeRowKeys
import app.dodora.dodostream.shared.launcher.LauncherRows
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
internal data class EditHomeState(
    val hasHero: Boolean,
    val rows: List<EditedRow>,
    /** Something is not automatic, also of an add-on that is not there at the moment. */
    val isAdjusted: Boolean,
)

/** A row that Home has or could have. [catalog] is null for the rows of the library. */
@Immutable
internal data class EditedRow(
    val id: HomeRowId,
    val catalog: Catalog?,
    val givenName: String?,
    val presence: Presence,
    /** Titles somebody took out of Continue Watching. */
    val removedTitles: Int = 0,
    /** Whether it is also on the home screen of the TV. Null where there is none that takes rows. */
    val isOnLauncher: Boolean? = null,
) {
    enum class Presence {
        Shown,
        Hidden,

        /** Left out, because an earlier row has the same titles. */
        Repeated,

        /** It would be shown, but has no titles. */
        Empty,
    }

    /** What a press can do about it. */
    val isOn: Boolean get() = presence == Presence.Shown || presence == Presence.Empty
}

/** All rows of the Home of [profile], from the device alone: opening the page asks no add-on. */
internal class EditHomeViewModel(
    private val profile: ProfileId,
    catalogStore: CatalogStore,
    journal: JournalRepository,
    lists: ListRepository,
    private val layouts: HomeLayoutStore,
    private val launcher: LauncherRows,
) : ViewModel() {
    /** What is known of a catalog; without an entry nothing is stored. */
    private class Known(
        val catalogs: List<Catalog>,
        private val titles: Map<String, List<MetaPreview>>,
    ) {
        fun repeated(layout: HomeLayout) = repeatedCatalogs(catalogs, layout) { titles[it.key] }

        fun isEmpty(catalog: Catalog) = titles[catalog.key]?.isEmpty() == true
    }

    private val known: StateFlow<Known?> =
        catalogStore
            .catalogs(profile)
            .map { catalogs ->
                Known(catalogs, catalogs.mapNotNull { row -> catalogStore.storedTitles(row)?.let { row.key to it } }.toMap())
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), null)

    private val onLauncher = MutableStateFlow<Set<String>?>(null)

    init {
        viewModelScope.launch { readLauncher() }
    }

    private suspend fun readLauncher() {
        if (launcher.isSupported) onLauncher.value = launcher.visible(profile)
    }

    /** Null until the database has answered. */
    val state: StateFlow<EditHomeState?> =
        combine(
            known,
            layouts.layout(profile),
            journal.continueRow(profile).map { it.shown.isEmpty() to it.hidden.size }.distinctUntilChanged(),
            lists.myList(profile).map { it.isEmpty() }.distinctUntilChanged(),
            onLauncher,
        ) { known, layout, (isNothingToContinue, removed), isListEmpty, onLauncher ->
            if (known == null) return@combine null
            val catalogs = known.catalogs.associateBy { it.key }
            val rows = automaticRows(known.catalogs).associateBy { it.key }
            val repeated = known.repeated(layout)
            EditHomeState(
                hasHero = !layout.isHidden(HomeRowKeys.HERO),
                rows =
                    layout.sorted(rows.keys.toList()).map { key ->
                        val catalog = catalogs[key]
                        val isEmpty =
                            when (key) {
                                HomeRowKeys.CONTINUE -> isNothingToContinue
                                HomeRowKeys.MY_LIST -> isListEmpty
                                else -> catalog != null && known.isEmpty(catalog)
                            }
                        val presence =
                            when {
                                layout.isHidden(key) -> EditedRow.Presence.Hidden
                                key in repeated -> EditedRow.Presence.Repeated
                                isEmpty -> EditedRow.Presence.Empty
                                else -> EditedRow.Presence.Shown
                            }
                        EditedRow(
                            id = rows.getValue(key),
                            catalog = catalog,
                            givenName = layout.name(key),
                            presence = presence,
                            removedTitles = if (key == HomeRowKeys.CONTINUE) removed else 0,
                            isOnLauncher = onLauncher?.contains(key),
                        )
                    },
                isAdjusted = layout.isArranged,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), null)

    /** [moved] was taken out of its place, which led to [order]. */
    fun move(
        order: List<String>,
        moved: String,
    ) {
        val catalogs = known.value?.catalogs ?: return
        viewModelScope.launch { layouts.move(profile, automaticRows(catalogs), order, moved) }
    }

    fun showHero(isShown: Boolean) {
        viewModelScope.launch {
            val _ = layouts.show(profile, listOf(HomeRowId(HomeRowKeys.HERO)), isShown = false.takeIf { !isShown })
        }
    }

    fun show(row: EditedRow) {
        val known = known.value ?: return
        viewModelScope.launch {
            // Automatic is enough, unless that would leave it out.
            val isLeftOut = row.id.key in known.repeated(layouts.layout(profile).first().showing(row.id.key, null))
            val _ = layouts.show(profile, listOf(row.id), isShown = true.takeIf { isLeftOut })
        }
    }

    fun hide(row: EditedRow) {
        val known = known.value ?: return
        viewModelScope.launch {
            val rows = rowsToHide(row.id, known.catalogs, layouts.layout(profile).first(), known::repeated)
            val _ = layouts.show(profile, rows, isShown = false)
        }
    }

    fun showOnLauncher(
        row: EditedRow,
        isShown: Boolean,
    ) {
        viewModelScope.launch {
            if (isShown) launcher.add(profile, row.id) else launcher.remove(profile, row.id)
            readLauncher()
        }
    }

    suspend fun reset(): Undo = layouts.reset(profile)

    private companion object {
        /** A panel over the page or a turn of the device asks nothing again. */
        const val KEEP_MILLIS = 5_000L
    }
}
