package app.dodora.dodostream.shared.feature.about

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.dodora.dodostream.core.data.update.SeenNews
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoReadingList
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.news_title
import app.dodora.dodostream.core.designsystem.resources.update_version
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.feature.settings.SettingsPage
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** What the last versions brought, back to 1.0. Opening it takes the mark away. */
@Composable
internal fun NewsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val seenNews = koinInject<SeenNews>()
    LaunchedEffect(seenNews) { seenNews.markSeen() }
    val news = rememberNews()
    SettingsPage(stringResource(Res.string.news_title), onBack, modifier.testTag("news-page")) {
        DodoReadingList(
            Modifier.fillMaxSize().testTag("news-list"),
            contentPadding = PaddingValues(vertical = DodoDimens.spacing.m),
        ) {
            items(news, key = { it.name }) { VersionCard(it) }
        }
    }
}

@Composable
private fun VersionCard(news: VersionNews) {
    val spacing = DodoDimens.spacing
    Column(
        Modifier
            .fillMaxWidth()
            .background(DodoTheme.colors.surfaceContainer, RoundedCornerShape(DodoDimens.borderRadii.l))
            .padding(spacing.l)
            .testTag("news-${news.name}"),
        verticalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        DodoText(
            stringResource(Res.string.update_version, news.name),
            style = DodoTheme.typography.title,
            modifier = Modifier.semantics { heading() },
        )
        news.novelties.forEach { NoveltyRow(it) }
    }
}

@Composable
private fun NoveltyRow(novelty: Novelty) {
    val colors = DodoTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
        DodoIcon(novelty.icon, contentDescription = null, tint = colors.primary)
        Column(Modifier.weight(1f)) {
            DodoText(stringResource(novelty.title), style = DodoTheme.typography.subtitle)
            DodoText(stringResource(novelty.text), style = DodoTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}
