package app.dodora.dodostream.shared.feature.devgallery

import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.gallery_name_alpha
import app.dodora.dodostream.core.designsystem.resources.gallery_name_bravo
import app.dodora.dodostream.core.designsystem.resources.gallery_name_charlie
import app.dodora.dodostream.core.designsystem.resources.gallery_name_delta
import app.dodora.dodostream.core.designsystem.resources.gallery_name_echo
import app.dodora.dodostream.core.designsystem.resources.gallery_name_foxtrot
import org.jetbrains.compose.resources.StringResource

/**
 * Neutral card labels for the gallery (A, B, C, ...): they only give the cards a name, an initial and a tint for the
 * missing-art tile. They are not product content.
 */
internal val GalleryNames: List<StringResource> =
    listOf(
        Res.string.gallery_name_alpha,
        Res.string.gallery_name_bravo,
        Res.string.gallery_name_charlie,
        Res.string.gallery_name_delta,
        Res.string.gallery_name_echo,
        Res.string.gallery_name_foxtrot,
    )
