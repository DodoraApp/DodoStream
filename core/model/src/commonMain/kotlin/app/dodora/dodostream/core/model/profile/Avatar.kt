package app.dodora.dodostream.core.model.profile

/** The color of an avatar. The app theme decides how each one looks. */
enum class AvatarColor(
    /** The text in the database. */
    val key: String,
) {
    Green("green"),
    Teal("teal"),
    Blue("blue"),
    Indigo("indigo"),
    Violet("violet"),
    Pink("pink"),
    Red("red"),
    Orange("orange"),
}

/** The symbol of an avatar, in the order it is offered. */
enum class AvatarSymbol(
    /** The text in the database. */
    val key: String,
) {
    Cat("cat"),
    Dog("dog"),
    Rabbit("rabbit"),
    Bird("bird"),
    Fish("fish"),
    Turtle("turtle"),
    Squirrel("squirrel"),
    Ghost("ghost"),
    Rocket("rocket"),
    Star("star"),
    Heart("heart"),
    Crown("crown"),
    Leaf("leaf"),
    Flower("flower"),
    Sun("sun"),
    Moon("moon"),
    Mountain("mountain"),
    Music("music"),
    Gamepad("gamepad"),
    Pizza("pizza"),
    Coffee("coffee"),
    IceCream("ice-cream"),
    Camera("camera"),
    Bike("bike"),
}

/** How a profile looks. Stored as one text, such as `rocket:blue`. */
data class Avatar(
    val symbol: AvatarSymbol,
    val color: AvatarColor,
) {
    val key: String get() = "${symbol.key}:${color.key}"

    companion object {
        /** Never fails: a part this version does not know becomes the first one. */
        fun stored(key: String): Avatar =
            Avatar(
                symbol = AvatarSymbol.entries.firstOrNull { it.key == key.substringBefore(':') } ?: AvatarSymbol.entries.first(),
                color = AvatarColor.entries.firstOrNull { it.key == key.substringAfter(':', "") } ?: AvatarColor.entries.first(),
            )

        /** An avatar for a new profile whose symbol and, while there are enough, color nobody in [taken] has. */
        fun unlike(taken: List<Avatar>): Avatar =
            Avatar(
                symbol = AvatarSymbol.entries.minBy { symbol -> taken.count { it.symbol == symbol } },
                color = AvatarColor.entries.minBy { color -> taken.count { it.color == color } },
            )
    }
}
