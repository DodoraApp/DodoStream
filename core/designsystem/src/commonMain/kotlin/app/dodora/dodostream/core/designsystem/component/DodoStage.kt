package app.dodora.dodostream.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoRatingTone
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * What the hero and the pinned stage can say about a title. Everything but [name] may be missing: without a background
 * there is a colour field with the poster, without a logo the name in our own type, and missing facts leave no gap.
 *
 * @param facts year, length, genres, in this order and ready to read.
 * @param pictureFocus where the subject is on the background, from 0 (left) to 1, for windows that show only a part.
 */
@Immutable
data class DodoStageTitle(
    val id: String,
    val name: String,
    val backdropUrl: String? = null,
    val posterUrl: String? = null,
    val logoUrl: String? = null,
    val rating: String? = null,
    val facts: List<String> = emptyList(),
    /** A line of its own below the facts, which keeps its room while it is empty. Null for no such line. */
    val ratings: List<DodoRating>? = null,
    val description: String? = null,
    val pictureFocus: Float = 0.5f,
    /** False while more about the title is on its way. A missing logo or picture may still come then. */
    val isComplete: Boolean = true,
) {
    internal val hasFacts: Boolean get() = rating != null || facts.isNotEmpty()
}

/** What [source] thinks of a title, ready to read, such as "94%". The page shows [label], a screen reader says [source]. */
@Immutable
data class DodoRating(
    val source: String,
    val label: String,
    val value: String,
    val tone: DodoRatingTone,
)

/**
 * One title of the hero.
 *
 * @param actionLabel the main action, for example "Resume S2 E4".
 * @param details opens the page of the title. With a remote it is the second button.
 * @param actions further actions such as My List and Details. With a remote they are the menu behind holding OK, on
 * touch they are round buttons, so each needs an icon.
 * @param source where the title comes from, for example the name of its row.
 * @param note a short remark beside the main action, for example the time left.
 */
@Immutable
data class DodoHeroItem(
    val title: DodoStageTitle,
    val actionLabel: String,
    val onAction: () -> Unit,
    val details: DodoMenuItem? = null,
    val actions: List<DodoMenuItem> = emptyList(),
    val source: String? = null,
    val badge: String? = null,
    val note: String? = null,
)

/** The rows of a [DodoStagePage]. */
interface DodoStageRowScope {
    /** One row, usually a [DodoMediaRail]. [key] is stable and unique on the page. */
    fun row(
        key: String,
        content: @Composable () -> Unit,
    )
}

/** Where a [DodoStagePage] is: the title of the hero, whether focus is in the rows, and the card focus rests on. */
@Stable
class DodoStageState internal constructor(
    heroIndex: Int = 0,
    inRows: Boolean = false,
) {
    internal var heroIndex by mutableIntStateOf(heroIndex)

    /** Counts keys and touches, so the hero does not turn under somebody's hands. */
    internal var uses by mutableIntStateOf(0)

    /** Focus went down into the rows, so the hero has become the pinned stage. */
    internal var inRows by mutableStateOf(inRows)

    /** The title focus stayed on long enough. */
    internal var dwelled by mutableStateOf<DodoStageTitle?>(null)
        private set

    /** The [DodoStageTitle.id] of the card focus stays on, after a moment. */
    val restingOn: String? get() = dwelled?.id
    private var focusedCard by mutableStateOf<DodoStageTitle?>(null)
    private var focusedCount = 0

    /**
     * Cards report their focus here. The order of the two calls does not matter when focus moves from one card to the
     * next, even if both show the same title.
     */
    fun onCardFocusChange(
        title: DodoStageTitle,
        focused: Boolean,
    ) {
        focusedCount = (focusedCount + if (focused) 1 else -1).coerceAtLeast(0)
        if (focused) {
            focusedCard = title
        } else if (focusedCount == 0) {
            focusedCard = null
        }
    }

    /** The row that was moved and has to stay in sight once it has its new place. */
    private var moved: String? = null

    /** Call it before the row [key] gets another place on the page. */
    fun followRow(key: String) {
        moved = key
    }

    internal fun takeMoved(): String? = moved.also { moved = null }

    internal fun enterRows() {
        // The hero's title stays on the stage until focus rests on a card.
        dwelled = null
        inRows = true
    }

    internal suspend fun followDwell() {
        snapshotFlow { focusedCard }.collectLatest { card ->
            if (card == null) return@collectLatest
            delay(DodoMotion.DWELL_MILLIS)
            dwelled = card
        }
    }

    internal companion object {
        val Saver =
            listSaver<DodoStageState, Any>(
                save = { listOf(it.heroIndex, it.inRows) },
                restore = { DodoStageState(it[0] as Int, it[1] as Boolean) },
            )
    }
}

@Composable
fun rememberDodoStageState(): DodoStageState {
    val state = rememberSaveable(saver = DodoStageState.Saver) { DodoStageState() }
    LaunchedEffect(state) { state.followDwell() }
    return state
}
