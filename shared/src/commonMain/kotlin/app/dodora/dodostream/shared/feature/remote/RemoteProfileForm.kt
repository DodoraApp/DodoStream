package app.dodora.dodostream.shared.feature.remote

import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.avatar_color
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.profile.AvatarColor
import app.dodora.dodostream.core.model.profile.AvatarSymbol
import app.dodora.dodostream.shared.feature.profiles.icon
import app.dodora.dodostream.shared.feature.profiles.label
import app.dodora.dodostream.shared.feature.profiles.tone
import org.jetbrains.compose.resources.getString

internal const val REMOTE_PROFILE_COLOR = "color"
internal const val REMOTE_PROFILE_SYMBOL = "symbol"

internal suspend fun avatarGroups(avatar: Avatar): List<RemoteGroup> =
    listOf(
        RemoteGroup(
            title = getString(Res.string.avatar_color),
            options =
                AvatarColor.entries.map { color ->
                    RemoteOption(
                        key = color.key,
                        label = getString(color.label),
                        face = RemoteFace("", color.tone.container.css(), color.tone.content.css()),
                        isSelected = color == avatar.color,
                        action = "$REMOTE_PROFILE_COLOR/${color.key}",
                    )
                },
        ),
        RemoteGroup(
            title = getString(Res.string.avatar_symbol),
            options =
                AvatarSymbol.entries.map { symbol ->
                    RemoteOption(
                        key = symbol.key,
                        label = getString(symbol.label),
                        face =
                            RemoteFace(
                                symbol.icon.svgPath(),
                                avatar.color.tone.container.css(),
                                avatar.color.tone.content.css(),
                            ),
                        isSelected = symbol == avatar.symbol,
                        action = "$REMOTE_PROFILE_SYMBOL/${symbol.key}",
                    )
                },
        ),
    )

internal fun Avatar.withColor(key: String?): Avatar? = AvatarColor.entries.firstOrNull { it.key == key }?.let { copy(color = it) }

internal fun Avatar.withSymbol(key: String?): Avatar? = AvatarSymbol.entries.firstOrNull { it.key == key }?.let { copy(symbol = it) }
