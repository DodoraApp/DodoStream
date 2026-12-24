package app.dodora.dodostream.core.model.library

/** How sure the time of a viewing is, the surest first. */
enum class TimeKind(
    /** The text in the database. */
    val key: String,
) {
    Exact("exact"),
    Bulk("bulk"),
    Unknown("unknown"),
    ;

    companion object {
        fun stored(key: String): TimeKind = entries.first { it.key == key }
    }
}
