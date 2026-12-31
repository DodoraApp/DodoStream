package app.dodora.dodostream.core.model.tracks

/** A range beyond the standard one. [label] is its name in every language. */
enum class DynamicRange(
    val label: String,
) {
    DolbyVision("Dolby Vision"),
    Hdr10("HDR10"),
    Hlg("HLG"),
}

/** The picture that plays. [range] is null for the standard range and while it is unknown. */
data class PictureFormat(
    val width: Int,
    val height: Int,
    val range: DynamicRange? = null,
) {
    /**
     * The usual name of the size. Films are cut to their shape and videos of a phone stand upright, so one side that nearly
     * reaches the size is enough.
     */
    val resolution: String
        get() {
            val long = maxOf(width, height)
            val short = minOf(width, height)
            return sizes.firstOrNull { long.nearly(it.long) || short.nearly(it.short) }?.label ?: "${short}p"
        }

    private fun Int.nearly(nominal: Int) = this * 10 >= nominal * 9

    private class Size(
        val long: Int,
        val short: Int,
        val label: String,
    )

    private companion object {
        val sizes =
            listOf(
                Size(7680, 4320, "8K"),
                Size(3840, 2160, "4K"),
                Size(2560, 1440, "1440p"),
                Size(1920, 1080, "1080p"),
                Size(1280, 720, "720p"),
                Size(1024, 576, "576p"),
                Size(854, 480, "480p"),
            )
    }
}
