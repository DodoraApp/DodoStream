package app.dodora.dodostream.core.model.library

/** What a title is for the app. The add-on's own type is free text and kept beside it. */
enum class TitleKind(
    /** The text in the database. */
    val key: String,
) {
    Movie("movie"),
    Series("series"),
    Channel("channel"),
    ;

    companion object {
        fun stored(key: String): TitleKind = entries.first { it.key == key }
    }
}
