package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import app.dodora.dodostream.core.designsystem.focus.dodoFocusRing
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * An episode, a trailer or another video of a title: a 16:9 picture with name, facts and a short [description] below.
 * [descriptionLines] keep their room without a description too, so all cards of a rail are equally high.
 */
@Composable
fun DodoVideoCard(
    imageUrl: String?,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    meta: String? = null,
    description: String? = null,
    descriptionLines: Int = 0,
    badge: String? = null,
    progress: Float? = null,
    watched: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val colors = DodoTheme.colors
    val style = DodoTheme.typography.bodySmall
    val art = MediaCardSize.Landscape.dpSize()
    Column(
        modifier = modifier.width(art.width).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        MediaArtSurface(
            size = art,
            imageUrl = imageUrl,
            title = title,
            accessibleName = null,
            onClick = onClick,
            onLongClick = onLongClick,
            overlay = { ArtworkMarks(badge = badge, progress = progress, watched = watched) },
        )
        Column(Modifier.padding(horizontal = DodoDimens.spacing.xs)) {
            DodoText(text = title, style = DodoTheme.typography.label, color = colors.onSurface, maxLines = 1)
            if (meta != null) DodoText(text = meta, style = style, color = colors.onSurfaceVariant, maxLines = 1)
            if (descriptionLines > 0) {
                DodoText(
                    text = description.orEmpty(),
                    style = style,
                    color = colors.onSurfaceVariant,
                    maxLines = descriptionLines,
                    minLines = descriptionLines,
                )
            }
        }
    }
}

/**
 * The seasons of a series as chips above their episodes, with [menu] for the chosen one at the end. The chips scroll,
 * the menu stays.
 */
@Composable
fun DodoSeasonHeader(
    seasons: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    menu: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gutter = titlePageGutter()
    Row(modifier.padding(end = gutter), verticalAlignment = Alignment.CenterVertically) {
        DodoChipRow(
            options = seasons,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = onSelectedIndexChange,
            modifier = Modifier.weight(1f, fill = false),
            contentPadding = PaddingValues(start = gutter, end = DodoDimens.components.controlGap),
        )
        menu()
    }
}

/** Somebody who made a title. */
@Immutable
data class DodoPerson(
    val name: String,
    val role: String? = null,
    val photoUrl: String? = null,
)

/** The people of a title. All are as high as one with a name of two lines, so the page keeps still while they scroll by. */
@Composable
fun DodoPeopleRail(
    title: String,
    people: List<DodoPerson>,
    onClick: (DodoPerson) -> Unit,
    modifier: Modifier = Modifier,
    focusId: String? = null,
) {
    val portrait = DodoDimens.title.portrait
    val nameStyle = DodoTheme.typography.label.copy(textAlign = TextAlign.Center)
    val roleStyle = DodoTheme.typography.bodySmall.copy(textAlign = TextAlign.Center)
    val hasRoles = remember(people) { people.any { it.role != null } }
    DodoMediaRail(
        title = title,
        items = people,
        key = { "${it.name}/${it.role}" },
        modifier = modifier,
        cardWidth = DodoDimens.title.personWidth,
        contentPadding = PaddingValues(horizontal = titlePageGutter()),
        focusId = focusId,
    ) { person ->
        val interactionSource = remember { MutableInteractionSource() }
        Column(
            modifier =
                Modifier
                    .width(DodoDimens.title.personWidth)
                    // The ring is on the portrait alone.
                    .clickable(interactionSource, indication = null, role = Role.Button) { onClick(person) }
                    .testTag("person-${person.name}"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CardArt(
                imageUrl = person.photoUrl,
                title = person.name,
                shape = CircleShape,
                modifier = Modifier.dodoFocusRing(interactionSource, CircleShape).size(portrait),
            )
            Box(Modifier.padding(top = DodoDimens.spacing.s), contentAlignment = Alignment.TopCenter) {
                // The room of the longest text, measured as text so that it is exact.
                Column(Modifier.clearAndSetSemantics {}) {
                    DodoText(text = "", style = nameStyle, minLines = PERSON_NAME_LINES)
                    if (hasRoles) DodoText(text = "", style = roleStyle)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DodoText(text = person.name, style = nameStyle, maxLines = PERSON_NAME_LINES)
                    person.role?.let {
                        DodoText(text = it, style = roleStyle, color = DodoTheme.colors.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
        }
    }
}

private const val PERSON_NAME_LINES = 2
