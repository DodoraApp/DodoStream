package app.dodora.dodostream.shared.title

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import app.dodora.dodostream.core.designsystem.component.DodoGridCard
import app.dodora.dodostream.core.designsystem.component.DodoMenuAnchor
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.component.MediaCardSize
import app.dodora.dodostream.core.designsystem.component.dpSize
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.title_details
import app.dodora.dodostream.core.designsystem.resources.title_my_list_add
import app.dodora.dodostream.core.designsystem.resources.title_my_list_remove
import app.dodora.dodostream.shared.artwork.animatedArtwork
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import org.jetbrains.compose.resources.stringResource

private const val SHAPE_SAMPLE = 20

/**
 * The card of this title in a row of [rowSize] cards. A row has one card height: a square title is a square between
 * posters, which are as tall, and takes the shape of any other row.
 */
internal fun ShownTitle.cardSize(rowSize: MediaCardSize = MediaCardSize.Poster): MediaCardSize =
    if (rowSize == MediaCardSize.Poster && posterShape.equals("square", ignoreCase = true)) MediaCardSize.Square else rowSize

/** The picture of a card. A wide one has its own, if the add-on sends it. */
internal fun ShownTitle.picture(size: MediaCardSize): String? = landscapeUrl.takeIf { size == MediaCardSize.Landscape } ?: posterUrl

/** The moving version of the poster, kept apart from the still pictures. */
internal val ShownTitle.animatedPicture: String? get() = animatedPosterUrl?.let(::animatedArtwork)

/**
 * The one shape of a grid with these titles: landscape or square if most of the first ones are, otherwise poster. Only the
 * first [SHAPE_SAMPLE] count, so a later page never changes the shape.
 */
internal fun List<ShownTitle>.gridShape(): MediaCardSize {
    val sample = take(SHAPE_SAMPLE)

    fun isMost(shape: String) = sample.count { it.posterShape.equals(shape, ignoreCase = true) } * 2 > sample.size
    return when {
        isMost("landscape") -> MediaCardSize.Landscape
        isMost("square") -> MediaCardSize.Square
        else -> MediaCardSize.Poster
    }
}

/** A row is landscape when most of its pictures are wide, and then every card is. */
internal fun List<ShownTitle>.isLandscapeRow(): Boolean = count { it.posterShape.equals("landscape", ignoreCase = true) } * 2 > size

/**
 * The artwork of this title in a grid whose cards have [artwork]. In a grid of posters a square title keeps its whole
 * picture at the width of the column, because a crop would cut a logo. Everything else fills the shape of the grid.
 */
internal fun ShownTitle.gridArtwork(artwork: DpSize): DpSize =
    if (cardSize() == MediaCardSize.Square && artwork.height > artwork.width) DpSize(artwork.width, artwork.width) else artwork

/** A found title: a press opens its page, holding it offers My List. */
@Composable
internal fun TitleCard(
    title: ShownTitle,
    inMyList: Boolean,
    onOpen: (ShownTitle) -> Unit,
    onToggleMyList: (ShownTitle) -> Unit,
    modifier: Modifier = Modifier,
    artwork: DpSize = title.cardSize().dpSize(),
) {
    val actions =
        buildList {
            if (!title.isCollection) {
                add(
                    DodoMenuItem(
                        label = stringResource(if (inMyList) Res.string.title_my_list_remove else Res.string.title_my_list_add),
                        onClick = { onToggleMyList(title) },
                        icon = if (inMyList) Lucide.Check else Lucide.Plus,
                    ),
                )
            }
            add(DodoMenuItem(label = stringResource(Res.string.title_details), onClick = { onOpen(title) }, icon = Lucide.Info))
        }
    DodoMenuAnchor(items = actions) { openMenu ->
        DodoGridCard(
            imageUrl = title.picture(if (artwork.width > artwork.height) MediaCardSize.Landscape else MediaCardSize.Poster),
            title = title.name,
            subtitle = title.year,
            animatedUrl = title.animatedPicture,
            artwork = artwork,
            onClick = { onOpen(title) },
            onLongClick = openMenu,
            modifier = modifier,
        )
    }
}
