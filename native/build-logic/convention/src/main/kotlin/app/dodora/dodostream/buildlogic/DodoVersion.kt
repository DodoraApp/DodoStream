package app.dodora.dodostream.buildlogic

/**
 * App version parsed from the native `version.properties`, the single source of truth.
 *
 * `versionCode = major * 1_000_000 + minor * 1_000 + patch`, so codes increase with the version and
 * never collide. Minor and patch must stay below 1000, and the code within Google Play's limit.
 */
data class DodoVersion(
    val name: String,
    val code: Int,
) {
    companion object {
        private const val MAX_COMPONENT = 999L
        private const val MAX_VERSION_CODE = 2_100_000_000L
        private val CORE_VERSION = Regex("""(0|[1-9]\d{0,8})\.(0|[1-9]\d{0,8})\.(0|[1-9]\d{0,8})""")

        fun parse(versionName: String): DodoVersion {
            val match =
                requireNotNull(CORE_VERSION.matchEntire(versionName)) {
                    "version \"$versionName\" must be MAJOR.MINOR.PATCH without a pre-release or build suffix."
                }
            val (major, minor, patch) = match.destructured.toList().map(String::toLong)
            require(minor <= MAX_COMPONENT && patch <= MAX_COMPONENT) {
                "version \"$versionName\": minor and patch must be at most $MAX_COMPONENT to keep versionCode unique."
            }
            val code = major * 1_000_000 + minor * 1_000 + patch
            require(code <= MAX_VERSION_CODE) {
                "version \"$versionName\" gives versionCode $code, above Google Play's maximum $MAX_VERSION_CODE."
            }
            return DodoVersion(versionName, code.toInt())
        }
    }
}
