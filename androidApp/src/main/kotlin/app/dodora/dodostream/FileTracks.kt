package app.dodora.dodostream

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.Chapter
import app.dodora.dodostream.core.model.chapters.ChapterMark
import app.dodora.dodostream.core.model.tracks.AudioTrack
import app.dodora.dodostream.core.model.tracks.DynamicRange
import app.dodora.dodostream.core.model.tracks.SubtitleFormat
import app.dodora.dodostream.core.model.tracks.SubtitleOption
import app.dodora.dodostream.shared.feature.player.PlayerTracks

/** A group is one track for the user: a film has one format in it, an adaptive stream several qualities of the same. */
@OptIn(UnstableApi::class)
private fun Tracks.Group.key(): String = mediaTrackGroup.id

private fun Tracks.playable(type: Int) = groups.filter { it.type == type && it.isSupported }

private val Tracks.Group.format: Format get() = getTrackFormat((0 until length).first { isTrackSupported(it) })

private fun Format.has(role: Int) = roleFlags and role != 0

private val AudioTrackExtras = C.ROLE_FLAG_COMMENTARY or C.ROLE_FLAG_DESCRIBES_VIDEO or C.ROLE_FLAG_ENHANCED_DIALOG_INTELLIGIBILITY

/** Players offer these for every channel, whether or not it has any. */
@OptIn(UnstableApi::class)
private val Format.mayBeEmpty
    get() = language == null && (sampleMimeType == MimeTypes.APPLICATION_CEA608 || sampleMimeType == MimeTypes.APPLICATION_CEA708)

/** Null for the standard range, and if the file does not say it. */
@OptIn(UnstableApi::class)
internal fun Format.dynamicRange(): DynamicRange? =
    when {
        sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION -> DynamicRange.DolbyVision
        colorInfo?.colorTransfer == C.COLOR_TRANSFER_ST2084 -> DynamicRange.Hdr10
        colorInfo?.colorTransfer == C.COLOR_TRANSFER_HLG -> DynamicRange.Hlg
        else -> null
    }

/** Text that was already read names what it was before in the codecs. */
@OptIn(UnstableApi::class)
private fun Format.subtitleFormat(): SubtitleFormat? =
    when (if (sampleMimeType == MimeTypes.APPLICATION_MEDIA3_CUES) codecs else sampleMimeType) {
        MimeTypes.APPLICATION_SUBRIP -> SubtitleFormat.Srt
        MimeTypes.TEXT_VTT, MimeTypes.APPLICATION_MP4VTT -> SubtitleFormat.Vtt
        MimeTypes.TEXT_SSA -> SubtitleFormat.Ass
        MimeTypes.APPLICATION_TTML -> SubtitleFormat.Ttml
        MimeTypes.APPLICATION_TX3G -> SubtitleFormat.Tx3g
        MimeTypes.APPLICATION_CEA608, MimeTypes.APPLICATION_MP4CEA608, MimeTypes.APPLICATION_CEA708 -> SubtitleFormat.Captions
        MimeTypes.APPLICATION_PGS -> SubtitleFormat.Pgs
        MimeTypes.APPLICATION_VOBSUB -> SubtitleFormat.VobSub
        MimeTypes.APPLICATION_DVBSUBS -> SubtitleFormat.Dvb
        else -> null
    }

/** What the user can choose from in the file of request [id]. */
@OptIn(UnstableApi::class)
internal fun Tracks.toPlayerTracks(id: Int): PlayerTracks {
    val sound = playable(C.TRACK_TYPE_AUDIO)
    return PlayerTracks(
        id = id,
        audio =
            sound.map { group ->
                val format = group.format
                AudioTrack.of(
                    key = group.key(),
                    language = format.language,
                    label = format.label,
                    isDefault = format.selectionFlags and C.SELECTION_FLAG_DEFAULT != 0,
                    isExtra = format.has(AudioTrackExtras),
                    channels = format.channelCount.takeIf { it > 0 },
                )
            },
        audioKey = sound.find { it.isSelected }?.key(),
        subtitles =
            playable(C.TRACK_TYPE_TEXT).filterNot { it.format.mayBeEmpty }.map { group ->
                val format = group.format
                SubtitleOption.inFile(
                    id = group.key(),
                    language = format.language,
                    label = format.label,
                    isForced = format.selectionFlags and C.SELECTION_FLAG_FORCED != 0,
                    isDefault = format.selectionFlags and C.SELECTION_FLAG_DEFAULT != 0,
                    isForHardOfHearing = format.has(C.ROLE_FLAG_CAPTION or C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND),
                    isStyled = format.sampleMimeType == MimeTypes.TEXT_SSA,
                    format = format.subtitleFormat(),
                )
            },
        chapters = chapters(),
    )
}

/** Every track of a file carries all of them. */
@OptIn(UnstableApi::class)
private fun Tracks.chapters(): List<ChapterMark> =
    groups.firstNotNullOfOrNull { group ->
        val metadata = group.getTrackFormat(0).metadata ?: return@firstNotNullOfOrNull null
        (0 until metadata.length())
            .map { metadata[it] }
            .filterIsInstance<Chapter>()
            .filter { !it.isHidden && it.startTimeMs != C.TIME_UNSET }
            .map { ChapterMark(it.startTimeMs, it.endTimeMs.takeIf { end -> end != C.TIME_UNSET }, it.title?.value) }
            .ifEmpty { null }
    } ?: emptyList()

/** The picture is there but nothing on this device can show it. */
internal val Tracks.hasOnlyUnplayableVideo: Boolean
    get() = containsType(C.TRACK_TYPE_VIDEO) && !isTypeSelected(C.TRACK_TYPE_VIDEO)

/** Null if the file does not say it. */
internal val Tracks.frameRate: Float?
    get() {
        val group = groups.find { it.type == C.TRACK_TYPE_VIDEO && it.isSelected } ?: return null
        val format = group.getTrackFormat((0 until group.length).first(group::isTrackSelected))
        return format.frameRate.takeIf { it > 0 }
    }

/** Null if there is no such track any more. */
internal fun Tracks.withAudio(
    parameters: TrackSelectionParameters,
    key: String,
): TrackSelectionParameters? =
    playable(C.TRACK_TYPE_AUDIO).find { it.key() == key }?.let { parameters.buildUpon().setOverrideForType(it.whole()).build() }

/** With the subtitles of [optionKey], or without any. */
internal fun Tracks.withSubtitles(
    parameters: TrackSelectionParameters,
    optionKey: String?,
): TrackSelectionParameters {
    val group = playable(C.TRACK_TYPE_TEXT).find { SubtitleOption.inFile(it.key(), null).key == optionKey }
    val builder = parameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, group == null)
    if (group != null) builder.setOverrideForType(group.whole())
    return builder.build()
}

/** The choices of [parameters] for the same file, read by another reader. The numbers of its tracks may differ. */
@OptIn(UnstableApi::class)
internal fun Tracks.withSameChoices(parameters: TrackSelectionParameters): TrackSelectionParameters {
    val builder = parameters.buildUpon().clearOverrides()
    for (before in parameters.overrides.keys) {
        val sameLanguage = playable(before.type).filter { it.format.language == before.getFormat(0).language }
        val same = sameLanguage.find { it.key() == before.id } ?: sameLanguage.firstOrNull()
        if (same != null) {
            builder.setOverrideForType(same.whole())
        } else if (before.type == C.TRACK_TYPE_TEXT) {
            // Better none than those of another language.
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        }
    }
    return builder.build()
}

private fun Tracks.Group.whole() = TrackSelectionOverride(mediaTrackGroup, (0 until length).filter { isTrackSupported(it) })
