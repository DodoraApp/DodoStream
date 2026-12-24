package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/** A Lucide icon at a token size; [contentDescription] is null when the icon is decorative. */
@Composable
fun DodoIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = DodoTheme.colors.onSurface,
    size: Dp = DodoDimens.iconSizes.medium,
) {
    Icon(imageVector = imageVector, contentDescription = contentDescription, modifier = modifier.size(size), tint = tint)
}
