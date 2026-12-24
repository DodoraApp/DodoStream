package app.dodora.dodostream.core.model.subtitles

/** Some lines of plain text and when they are shown. */
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val lines: List<String>,
)
