package app.dodora.dodostream.shared.feature.tracks

import androidx.compose.runtime.Immutable
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.subtitles.AddonSubtitles
import app.dodora.dodostream.core.data.subtitles.allSubtitles
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.tracks.AudioTrack
import app.dodora.dodostream.core.model.tracks.RecommendedOrder
import app.dodora.dodostream.core.model.tracks.SubtitleOption
import app.dodora.dodostream.core.model.tracks.TrackLanguage

/** What the panel shows. The choice itself belongs to the player. */
@Immutable
internal data class TracksState(
    /** In the order of the file. */
    val audio: List<AudioTrack> = emptyList(),
    val audioKey: String? = null,
    /** What is in the file or came with the stream. */
    val subtitles: List<SubtitleOption> = emptyList(),
    /** The add-ons that were asked, in the user's order. */
    val addons: List<AddonSubtitles> = emptyList(),
    /** Null while subtitles are off. */
    val subtitleKey: String? = null,
    /** Positive: the subtitles come later. */
    val subtitleDelayMs: Long = 0,
    /** Of the profile, most important first. They come first in the panel. */
    val languages: List<String> = emptyList(),
    /** Keys of the subtitles whose file could not be loaded. */
    val failedSubtitles: Set<String> = emptySet(),
)

/** Sound and subtitles are a panel each. */
internal enum class TracksKind {
    Audio,
    Subtitles,
}

/** One line of the panel, so that focus and scrolling know every place. */
@Immutable
internal sealed interface TracksEntry {
    val key: String

    data class Audio(
        val track: AudioTrack,
        val isCurrent: Boolean,
    ) : TracksEntry {
        override val key get() = "audio-${track.key}"
    }

    data object Timing : TracksEntry {
        override val key get() = "timing"
    }

    data class Off(
        val isCurrent: Boolean,
    ) : TracksEntry {
        override val key get() = "off"
    }

    /**
     * Either one option, or a whole language with [sources] to take the best one from. The row keeps its key when the
     * language opens after a press, and with it the focus.
     */
    data class Subtitles(
        val option: SubtitleOption,
        val isCurrent: Boolean,
        val hasFailed: Boolean,
        /** Tells options of the same add-on and language apart. */
        val number: Int? = null,
        /** Of the closed language; empty for a single option. */
        val sources: List<SubtitleOption.Source> = emptyList(),
    ) : TracksEntry {
        override val key get() = "subtitles-${option.key}"
    }

    /** Shows the rest of a long [group]. */
    data class More(
        val group: String,
        val count: Int,
    ) : TracksEntry {
        override val key get() = "more-$group"
    }

    data object Loading : TracksEntry {
        override val key get() = "loading"
    }

    data class Failed(
        val addon: AddonId,
        val name: String,
    ) : TracksEntry {
        override val key get() = "failed-${addon.value}"
    }
}

/** The lines of the panel for [kind]; [open] names the long groups that somebody wants to see completely. */
internal fun tracksEntries(
    kind: TracksKind,
    state: TracksState,
    open: Set<String>,
    nameOf: (TrackLanguage) -> String,
): List<TracksEntry> =
    when (kind) {
        TracksKind.Audio -> audioEntries(state, open)
        TracksKind.Subtitles -> subtitleEntries(state, open, nameOf)
    }

/** How early each language comes: those of the profile first. */
private fun TracksState.rank(language: TrackLanguage?): Int {
    val wanted = languages.mapNotNull { TrackLanguage.of(it)?.code }
    return wanted.indexOf(language?.code).let { if (it < 0) wanted.size else it }
}

private fun audioEntries(
    state: TracksState,
    open: Set<String>,
): List<TracksEntry> =
    buildList {
        val tracks = state.audio.sortedBy { state.rank(it.language) }.map { TracksEntry.Audio(it, it.key == state.audioKey) }
        addShortened(tracks, AUDIO, open) { it.isCurrent }
    }

/**
 * A language is one line, however many files an add-on has for it: a press takes the best one.
 * Only the language that is on lies open, because another file of the same language helps when the text does not fit.
 */
private fun subtitleEntries(
    state: TracksState,
    open: Set<String>,
    nameOf: (TrackLanguage) -> String,
): List<TracksEntry> =
    buildList {
        if (state.subtitleKey != null) add(TracksEntry.Timing)
        add(TracksEntry.Off(state.subtitleKey == null))
        val languages =
            allSubtitles(state.subtitles, state.addons)
                .groupBy { it.language }
                .toList()
                .sortedWith(
                    compareBy(
                        { (language, _) -> language == null },
                        { (language, _) -> state.rank(language) },
                        { (language, _) -> language?.let(nameOf) },
                    ),
                )
        for ((language, options) in languages) {
            val best = options.sortedWith(RecommendedOrder)
            if (options.size > 1 && options.none { it.key == state.subtitleKey }) {
                add(
                    TracksEntry.Subtitles(
                        best.first(),
                        isCurrent = false,
                        hasFailed = false,
                        sources = best.map { it.source }.distinctBy { it.name },
                    ),
                )
            } else {
                addShortened(numbered(best, state), language?.tag.orEmpty(), open) { it.isCurrent }
            }
        }
        if (state.addons.any { it.answer == Cached.Loading }) add(TracksEntry.Loading)
        // Nobody has to read which add-ons know nothing.
        state.addons.filter { it.answer is Cached.Failed }.forEach { add(TracksEntry.Failed(it.addon, it.name)) }
    }

private val SubtitleOption.Source.name: String?
    get() = (this as? SubtitleOption.Source.Addon)?.name

private fun numbered(
    options: List<SubtitleOption>,
    state: TracksState,
): List<TracksEntry.Subtitles> {
    // What the line says apart from the language, with its badge. Only lines that would say the same get a number.
    fun text(option: SubtitleOption) = listOf(option.source.name, option.label, option.isForced, option.isForHardOfHearing, option.format)

    val total = options.groupingBy(::text).eachCount()
    val seen = mutableMapOf<List<Any?>, Int>()
    return options.map { option ->
        val text = text(option)
        val number = (seen[text] ?: 0) + 1
        seen[text] = number
        TracksEntry.Subtitles(
            option = option,
            isCurrent = option.key == state.subtitleKey,
            hasFailed = option.key in state.failedSubtitles,
            number = number.takeIf { total.getValue(text) > 1 },
        )
    }
}

/** The first of [entries] and the current one, and a line for the rest if it is worth one. */
private fun <T : TracksEntry> MutableList<TracksEntry>.addShortened(
    entries: List<T>,
    group: String,
    open: Set<String>,
    isCurrent: (T) -> Boolean,
) {
    val shown = entries.filterIndexed { index, entry -> index < AT_FIRST || isCurrent(entry) }
    val hidden = entries.size - shown.size
    if (hidden < 2 || group in open) {
        addAll(entries)
    } else {
        addAll(shown)
        add(TracksEntry.More(group, hidden))
    }
}

/** What the panel starts at: what is on, which may be "off". Null while there is nothing. */
internal fun List<TracksEntry>.start(): String? {
    val current = find { it is TracksEntry.Subtitles && it.isCurrent } ?: find { it is TracksEntry.Audio && it.isCurrent }
    return (current ?: find { it is TracksEntry.Off } ?: firstOrNull())?.key
}

private const val AUDIO = "audio"

/** Start value. */
private const val AT_FIRST = 5
