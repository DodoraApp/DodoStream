package app.dodora.dodostream.core.data.legacy

import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.profile.AvatarColor
import app.dodora.dodostream.core.model.profile.AvatarSymbol

/** The avatar that comes closest to an icon and a color of the old app. */
internal fun legacyAvatar(
    icon: String?,
    color: String?,
): Avatar =
    Avatar(
        symbol = symbols.entries.firstOrNull { icon in it.value }?.key ?: AvatarSymbol.entries.first(),
        color = colors.entries.firstOrNull { color?.uppercase() in it.value }?.key ?: AvatarColor.entries.first(),
    )

private val symbols =
    mapOf(
        AvatarSymbol.Cat to setOf("person"),
        AvatarSymbol.Dog to setOf("person-circle", "paw"),
        AvatarSymbol.Rabbit to setOf("gift"),
        AvatarSymbol.Bird to setOf("balloon", "chatbubble-ellipses"),
        AvatarSymbol.Fish to setOf("fish"),
        AvatarSymbol.Turtle to setOf("bug", "umbrella"),
        AvatarSymbol.Squirrel to setOf("brush", "color-palette"),
        AvatarSymbol.Ghost to setOf("happy"),
        AvatarSymbol.Rocket to setOf("rocket", "planet"),
        AvatarSymbol.Star to setOf("star", "sparkles"),
        AvatarSymbol.Heart to setOf("heart"),
        AvatarSymbol.Crown to setOf("diamond", "ribbon", "trophy"),
        AvatarSymbol.Leaf to setOf("leaf"),
        AvatarSymbol.Flower to setOf("flower", "rose"),
        AvatarSymbol.Sun to setOf("sunny", "flame"),
        AvatarSymbol.Moon to setOf("moon"),
        AvatarSymbol.Mountain to setOf("snow", "bonfire"),
        AvatarSymbol.Music to setOf("musical-notes"),
        AvatarSymbol.Gamepad to setOf("game-controller"),
        AvatarSymbol.Pizza to setOf("pizza"),
        AvatarSymbol.Coffee to setOf("cafe"),
        AvatarSymbol.IceCream to setOf("ice-cream"),
        AvatarSymbol.Camera to setOf("camera"),
        AvatarSymbol.Bike to setOf("bicycle"),
    )

private val colors =
    mapOf(
        AvatarColor.Green to setOf("#34D399", "#4ADE80", "#22C55E"),
        AvatarColor.Teal to setOf("#2DD4BF", "#14B8A6", "#22D3EE"),
        AvatarColor.Blue to setOf("#38BDF8", "#0EA5E9", "#60A5FA", "#3B82F6", "#2563EB", "#94A3B8", "#AAB7B8"),
        AvatarColor.Indigo to setOf("#6366F1", "#4F46E5"),
        AvatarColor.Violet to setOf("#A78BFA", "#7C3AED", "#C084FC"),
        AvatarColor.Pink to setOf("#F472B6", "#FB7185", "#EC4899"),
        AvatarColor.Red to setOf("#FF4D6D", "#FF6B6B", "#E11D48"),
        AvatarColor.Orange to setOf("#FF7A59", "#FFA94D", "#F97316", "#FFD166", "#F7DC6F", "#FBBF24"),
    )
