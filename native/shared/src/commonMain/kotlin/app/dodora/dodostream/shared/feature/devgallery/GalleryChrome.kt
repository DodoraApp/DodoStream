package app.dodora.dodostream.shared.feature.devgallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoAvatar
import app.dodora.dodostream.core.designsystem.component.DodoNavItem
import app.dodora.dodostream.core.designsystem.component.DodoNavRail
import app.dodora.dodostream.core.designsystem.component.DodoTabBar
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.gallery_chrome_rail_caption
import app.dodora.dodostream.core.designsystem.resources.gallery_chrome_tab_caption
import app.dodora.dodostream.core.designsystem.resources.navigation_home
import app.dodora.dodostream.core.designsystem.resources.navigation_library
import app.dodora.dodostream.core.designsystem.resources.navigation_profile
import app.dodora.dodostream.core.designsystem.resources.navigation_search
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass
import com.composables.icons.lucide.House
import com.composables.icons.lucide.Library
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.User
import org.jetbrains.compose.resources.stringResource

/**
 * Both chrome variants side by side (stacked on compact windows): the rail on the canvas it always sits on, the tab bar
 * over flat stand-in artwork because it floats over content. Both show whichever one
 * the window picks for the real shell, each with its own selection so the sliding pill and the focus ring can be
 * compared with the live chrome.
 */
@Composable
internal fun ChromePreviews() {
    val items =
        listOf(
            DodoNavItem("home", stringResource(Res.string.navigation_home), Lucide.House),
            DodoNavItem("search", stringResource(Res.string.navigation_search), Lucide.Search),
            DodoNavItem("library", stringResource(Res.string.navigation_library), Lucide.Library),
        )
    val profile = stringResource(Res.string.navigation_profile)
    var railSelected by rememberSaveable { mutableStateOf("home") }
    var tabSelected by rememberSaveable { mutableStateOf("home") }
    val wide = DodoTheme.windowSizeClass.width != DodoWidthSizeClass.Compact

    val rail: @Composable (Modifier) -> Unit = { frameModifier ->
        Frame(caption = stringResource(Res.string.gallery_chrome_rail_caption), modifier = frameModifier, artwork = false) {
            Box(Modifier.fillMaxWidth().padding(DodoDimens.spacing.m)) {
                DodoNavRail(
                    items = items,
                    selectedKey = railSelected,
                    onSelect = { railSelected = it },
                    modifier = Modifier.testTag("gallery-rail-preview"),
                    avatar = { DodoAvatar(icon = Lucide.User, contentDescription = profile) },
                )
            }
        }
    }
    val tabs: @Composable (Modifier) -> Unit = { frameModifier ->
        Frame(caption = stringResource(Res.string.gallery_chrome_tab_caption), modifier = frameModifier, ratio = SQUARE) {
            Box(Modifier.fillMaxSize().padding(DodoDimens.spacing.m), contentAlignment = Alignment.BottomCenter) {
                DodoTabBar(
                    items = items,
                    selectedKey = tabSelected,
                    onSelect = { tabSelected = it },
                    modifier = Modifier.testTag("gallery-tab-preview"),
                )
            }
        }
    }
    if (wide) {
        Row(horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.l), verticalAlignment = Alignment.Top) {
            rail(Modifier.weight(1f))
            tabs(Modifier.weight(1f))
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.l)) {
            rail(Modifier.fillMaxWidth())
            tabs(Modifier.fillMaxWidth())
        }
    }
}

/** A captioned preview frame: the stand-in artwork with [content] on top, clipped to a rounded shape. */
@Composable
private fun Frame(
    caption: String,
    modifier: Modifier = Modifier,
    ratio: Float? = null,
    artwork: Boolean = true,
    content: @Composable () -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
        DodoText(text = caption, style = DodoTheme.typography.label, color = DodoTheme.colors.onSurfaceVariant, maxLines = 1)
        val frame = Modifier.fillMaxWidth().clip(RoundedCornerShape(DodoDimens.borderRadii.l))
        Box(if (ratio != null) frame.aspectRatio(ratio) else frame) {
            if (artwork) GalleryArtwork(Modifier.matchParentSize())
            content()
        }
    }
}

private const val SQUARE = 1f
