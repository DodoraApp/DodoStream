package app.dodora.dodostream.shared.feature.remote

import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.shared.feature.profiles.icon
import app.dodora.dodostream.shared.feature.profiles.tone

internal fun Avatar.face() = RemoteFace(symbol.icon.svgPath(), color.tone.container.css(), color.tone.content.css())
