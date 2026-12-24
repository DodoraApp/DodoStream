package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Lucide

/** Starts a download or opens what can be done with it. The [progress] of a running one is the edge of the button. */
@Composable
fun DodoDownloadButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    isDone: Boolean = false,
) {
    Box(modifier) {
        DodoIconButton(
            icon = if (isDone) Lucide.Check else Lucide.Download,
            contentDescription = contentDescription,
            onClick = onClick,
            variant = DodoIconButtonVariant.Tonal,
        )
        if (progress != null) {
            CircularProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.matchParentSize(),
                color = DodoTheme.colors.primary,
                trackColor = Color.Transparent,
            )
        }
    }
}
