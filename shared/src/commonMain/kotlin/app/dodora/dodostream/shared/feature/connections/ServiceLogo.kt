package app.dodora.dodostream.shared.feature.connections

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.simkl_logo
import app.dodora.dodostream.core.designsystem.resources.trakt_logo
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.model.sync.TrackingService
import org.jetbrains.compose.resources.painterResource

/** The rounding Simkl names for its square mark. Trakt's own corners are rounder. */
private const val SIMKL_CORNER_PERCENT = 16

/**
 * The mark of a service as it gives it out. Both forbid any change, also of the color, and want room around it:
 * https://app.trakt.tv/branding, https://simkl.com/about/branding/
 */
@Composable
internal fun ServiceLogo(
    service: TrackingService,
    modifier: Modifier = Modifier,
) {
    Image(
        painterResource(if (service == TrackingService.Trakt) Res.drawable.trakt_logo else Res.drawable.simkl_logo),
        contentDescription = null,
        modifier = modifier.size(DodoDimens.iconSizes.large).clip(RoundedCornerShape(SIMKL_CORNER_PERCENT)),
    )
}
