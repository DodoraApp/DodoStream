package app.dodora.dodostream.shared.feature.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * A page that asks for one thing, centered in the window: [picture], the question and the controls in [content], which
 * share one width. [beside] is another way to the same end, in the other half of a wide window. The on-screen keyboard makes the page smaller; it then scrolls to the field.
 */
@Composable
internal fun FormPage(
    title: String,
    picture: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    step: String? = null,
    beside: (@Composable (Modifier) -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = DodoDimens.spacing
    val colors = DodoTheme.colors
    val typography = DodoTheme.typography
    ProvideFocusScrollMargin {
        Row(modifier.fillMaxSize().safeDrawingPadding()) {
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(spacing.l),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                picture()
                Spacer(Modifier.height(spacing.l))
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    if (step != null) DodoText(text = step, style = typography.bodySmall, color = colors.onSurfaceVariant)
                    DodoText(text = title, style = typography.headline.copy(textAlign = TextAlign.Center))
                }
                Spacer(Modifier.height(spacing.l))
                Column(
                    modifier = Modifier.widthIn(max = DodoDimens.profiles.formWidth).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.m),
                    content = content,
                )
            }
            beside?.invoke(Modifier.weight(1f).fillMaxHeight().padding(spacing.l))
        }
    }
}
