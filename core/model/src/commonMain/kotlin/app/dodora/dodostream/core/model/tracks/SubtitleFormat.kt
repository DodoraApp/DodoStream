package app.dodora.dodostream.core.model.tracks

/** How subtitles are written. [label] is the short name people know from files, the same in every language. */
enum class SubtitleFormat(
    val label: String,
) {
    Srt("SRT"),
    Vtt("VTT"),

    /** Also its predecessor SSA. */
    Ass("ASS"),
    Ttml("TTML"),
    Tx3g("TX3G"),

    /** Closed captions inside the picture. */
    Captions("CC"),

    /** The pictures of a Blu-ray. */
    Pgs("PGS"),

    /** The pictures of a DVD. */
    VobSub("VobSub"),
    Dvb("DVB"),
    ;

    companion object {
        /** From the end of the file name in [url]. Null if it does not say it, as many add-ons send an address without one. */
        fun ofAddress(url: String): SubtitleFormat? =
            when (fileName(url).substringAfterLast('.', "").lowercase()) {
                "srt" -> Srt
                "vtt" -> Vtt
                "ass", "ssa" -> Ass
                else -> null
            }

        private fun fileName(url: String) =
            url
                .substringBefore('#')
                .substringBefore('?')
                .substringAfter("://")
                .substringAfter('/', "")
                .substringAfterLast('/')
    }
}
