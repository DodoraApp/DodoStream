package app.dodora.dodostream.core.data.update

/** The three numbers of `native/version.properties`. */
data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int = compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        /** Null for anything else than three numbers. */
        fun parse(text: String): AppVersion? {
            val numbers = text.split('.').map { it.toIntOrNull() ?: return null }
            return if (numbers.size == 3) AppVersion(numbers[0], numbers[1], numbers[2]) else null
        }
    }
}
