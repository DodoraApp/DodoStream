package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import app.dodora.dodostream.core.designsystem.theme.DodoDimens

/** The place of a [DodoGridCard] that is on its way, with exactly its size. */
@Composable
fun DodoGridCardSkeleton(
    artwork: DpSize,
    modifier: Modifier = Modifier,
) {
    DodoSkeleton(
        modifier = modifier.padding(bottom = DodoDimens.spacing.s + DodoDimens.cardSizes.captionHeight).size(artwork),
        shape = CardShape,
    )
}
