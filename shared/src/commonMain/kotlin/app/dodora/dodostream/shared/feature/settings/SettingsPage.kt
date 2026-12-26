package app.dodora.dodostream.shared.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.dodora.dodostream.core.designsystem.component.DodoTopBar
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/** The frame of one page of the settings. [content] scrolls itself. */
@Composable
internal fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ProvideFocusScrollMargin {
        Column(
            modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = DodoTheme.windowSizeClass.pageGutter)
                .padding(top = DodoDimens.spacing.s),
        ) {
            DodoTopBar(title = title, onBack = onBack)
            content()
        }
    }
}
