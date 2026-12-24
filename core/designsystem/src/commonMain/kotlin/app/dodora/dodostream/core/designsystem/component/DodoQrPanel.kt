package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import kotlinx.coroutines.launch

/**
 * [content] as a code for the camera of a phone: dark on white in every theme, or many cameras cannot read it. It
 * shrinks when there is less room.
 */
@Composable
fun DodoQrCode(
    content: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    Image(
        painter = rememberQrCodePainter(content),
        contentDescription = contentDescription,
        modifier =
            modifier
                .background(Color.White, RoundedCornerShape(DodoDimens.borderRadii.l))
                .padding(DodoDimens.components.qrQuietZone)
                .sizeIn(maxWidth = DodoDimens.components.qrCode, maxHeight = DodoDimens.components.qrCode)
                .aspectRatio(1f, matchHeightConstraintsFirst = true),
    )
}

/** A page that a phone opens better than a TV: the code for its [url] and the address to type. */
@Composable
fun DodoQrPanel(
    title: String,
    url: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val panel = remember { DodoPanelState() }
    val scope = rememberCoroutineScope()
    DodoPanel(
        onDismissRequest = {
            scope.launch {
                panel.hide()
                onClose()
            }
        },
        state = panel,
        modifier = modifier.testTag("qr-panel"),
    ) {
        DodoScreenFocus {
            Column(
                // There is nothing to press, but the focus must be inside for Back to work.
                Modifier
                    .screenFocus("code", initial = true)
                    .focusable()
                    .fillMaxWidth()
                    .padding(start = DodoDimens.spacing.l, end = DodoDimens.spacing.l, bottom = DodoDimens.spacing.l),
                verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.l),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DodoText(title, style = DodoTheme.typography.title, modifier = Modifier.fillMaxWidth())
                DodoQrCode(url)
                DodoText(
                    // Nobody types the part that says how the page is asked for.
                    text = url.substringAfter("://").substringBefore('?'),
                    style = DodoTheme.typography.bodySmall.copy(textAlign = TextAlign.Center),
                    color = DodoTheme.colors.onSurfaceVariant,
                )
            }
        }
    }
}
