package app.dodora.dodostream.shared.feature.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.data.update.SeenNews
import app.dodora.dodostream.core.designsystem.component.DodoNewsHero
import app.dodora.dodostream.core.designsystem.component.DodoNewsTile
import app.dodora.dodostream.core.designsystem.component.DodoReadingList
import app.dodora.dodostream.core.designsystem.component.DodoSectionHeader
import app.dodora.dodostream.core.designsystem.component.rememberDodoArrival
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
    val places = news.flatMap { it.novelties }
    val arrival = rememberDodoArrival()
    val isWide = DodoTheme.windowSizeClass.usesNavRail
    val spacing = DodoDimens.spacing
    SettingsPage(stringResource(Res.string.news_title), onBack, modifier.testTag("news-page")) {
        DodoReadingList(
            Modifier.fillMaxSize().testTag("news-list"),
            contentPadding = PaddingValues(top = spacing.s, bottom = spacing.l),
        ) {
            news.forEachIndexed { place, version ->
                item(key = version.name) {
                    val name = stringResource(Res.string.update_version, version.name)
                    val tag = Modifier.testTag("news-${version.name}")
                    if (place == 0) {
                        DodoNewsHero(name, arrival, tag)
                    } else {
                        DodoSectionHeader(name, tag.padding(top = spacing.m))
                    }
                }
                val tilesInRow =
                    when {
                        !isWide -> 1

                        // Two rows of two instead of one tile alone.
                        version.novelties.size == TILES_IN_ROW + 1 -> 2

                        else -> TILES_IN_ROW
                    }
                // A row that is not full shares its width, so there are no holes.
                items(version.novelties.chunked(tilesInRow), key = { it.first() }) { row ->
                    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                        row.forEach { novelty ->
                            DodoNewsTile(
                                icon = novelty.icon,
                                title = stringResource(novelty.title),
                                text = stringResource(novelty.text),
                                index = places.indexOf(novelty),
                                upright = tilesInRow == TILES_IN_ROW && version.novelties.size >= TILES_IN_ROW,
                                arrival = arrival,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val TILES_IN_ROW = 3
