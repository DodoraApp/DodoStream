package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_back
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import coil3.compose.AsyncImage
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import org.jetbrains.compose.resources.stringResource

/**
 * The page of the search tab: the field stays on top and has the first focus, [content] scrolls below it and gets the
 * padding that is left. On tab bar windows the field leaves room for the avatar beside it. Down ends at the last thing in
 * [content] instead of jumping to the navigation. With [onBack] it is a page of its own that
 * already shows results: the way back is before the field and has the first focus, so no keyboard covers them.
 */
@Composable
fun DodoSearchPage(
    state: TextFieldState,
    placeholder: String,
    onSearch: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    content: @Composable (contentPadding: PaddingValues) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val start = contentPadding.calculateStartPadding(layoutDirection)
    val end = contentPadding.calculateEndPadding(layoutDirection)
    Column(
        modifier
            .fillMaxSize()
            .focusProperties { onExit = { if (requestedFocusDirection == FocusDirection.Down) cancelFocusChange() } }
            .focusGroup(),
    ) {
        Row(
            Modifier.padding(
                start = start,
                end = end,
                top = contentPadding.calculateTopPadding() + DodoDimens.spacing.s,
                bottom = DodoDimens.spacing.s,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
        ) {
            if (onBack != null) {
                DodoIconButton(
                    icon = Lucide.ArrowLeft,
                    contentDescription = stringResource(Res.string.common_back),
                    onClick = onBack,
                    variant = DodoIconButtonVariant.Tonal,
                    modifier = Modifier.testTag("search-back").screenFocus("search-back", initial = true),
                )
            }
            DodoSearchField(
                state = state,
                placeholder = placeholder,
                onSearch = onSearch,
                modifier =
                    Modifier
                        .widthIn(max = DodoDimens.components.searchFieldMaxWidth)
                        .fillMaxWidth()
                        .testTag("search-field")
                        .screenFocus("search-field", initial = onBack == null),
            )
        }
        Box(Modifier.weight(1f)) {
            ProvideFocusScrollMargin {
                content(
                    PaddingValues(start = start, end = end, top = DodoDimens.spacing.s, bottom = contentPadding.calculateBottomPadding()),
                )
            }
        }
    }
}

/** The poster of a title in a list row. Without a picture it shows the first letter. */
@Composable
fun DodoPosterThumbnail(
    imageUrl: String?,
    title: String,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    Box(
        modifier
            .size(DodoDimens.cardSizes.posterThumbnail)
            .clip(RoundedCornerShape(DodoDimens.borderRadii.s))
            .background(colors.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        DodoText(text = title.trim().take(1).uppercase(), style = DodoTheme.typography.subtitle, color = colors.onSurfaceVariant)
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(model = imageUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}
