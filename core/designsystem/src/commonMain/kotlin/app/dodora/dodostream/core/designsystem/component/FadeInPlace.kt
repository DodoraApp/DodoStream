package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.ui.Modifier
import app.dodora.dodostream.core.designsystem.theme.DodoMotion

/** What arrives in a list or leaves it fades where it is, so that a placeholder melts into what it stood for. Nothing slides. */
fun Modifier.fadesInPlace(scope: LazyItemScope): Modifier =
    with(scope) { animateItem(fadeInSpec = DodoMotion.medium(), placementSpec = null, fadeOutSpec = DodoMotion.medium()) }

internal fun Modifier.fadesInPlace(scope: LazyGridItemScope): Modifier =
    with(scope) { animateItem(fadeInSpec = DodoMotion.medium(), placementSpec = null, fadeOutSpec = DodoMotion.medium()) }
