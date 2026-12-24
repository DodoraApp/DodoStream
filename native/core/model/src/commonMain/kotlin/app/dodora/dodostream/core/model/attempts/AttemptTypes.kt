package app.dodora.dodostream.core.model.attempts

import app.dodora.dodostream.core.model.AddonId
import kotlin.jvm.JvmInline

/** Start values, tuned in Stream selection and Player. */
data class AttemptLimits(
    /** Streams per start. */
    val streams: Int = 5,
    /** Without a picture and without data. */
    val silenceMs: Long = 12_000,
    /** How long a stream that is there waits for add-ons before it in the list. */
    val earlierAddonsMs: Long = 3_000,
    /** Playing this long without a pause counts as a start that worked: the next failure has all attempts again. */
    val steadyMs: Long = 60_000,
)

/** Tells the events of an engine that was already closed from those of the current one. */
@JvmInline
value class AttemptId(
    val value: Int,
)

enum class EngineChoice {
    Usual,

    /** After the usual one could not decode the stream. */
    Other,
}

enum class StreamFailure {
    /** The server answered, but not with the stream. */
    Refused,
    NotFound,
    Unreachable,

    /** Not a video, or a damaged one. */
    Unreadable,

    /** The only failure another engine can help with. */
    Decoder,

    /** Reported by the rules themselves: no picture and no data. */
    Silent,

    /** The user did not want to wait any longer. */
    Skipped,
}

/** What happened. Events of the engine name the attempt they belong to. */
sealed interface AttemptEvent {
    /** Bytes arrived, even if they are not enough for a picture. */
    data class DataArrived(
        val attempt: AttemptId,
    ) : AttemptEvent

    /** Also sent when the engine opens the same stream again. */
    data class FirstPicture(
        val attempt: AttemptId,
        val isLive: Boolean = false,
    ) : AttemptEvent

    /** Only while the picture moves, at least every few seconds. */
    data class Progress(
        val attempt: AttemptId,
        val positionMs: Long,
    ) : AttemptEvent

    /** The picture stands because data is missing. Not for a pause. */
    data class Stalled(
        val attempt: AttemptId,
    ) : AttemptEvent

    data class Paused(
        val attempt: AttemptId,
    ) : AttemptEvent

    data class Seeked(
        val attempt: AttemptId,
        val positionMs: Long,
    ) : AttemptEvent

    /**
     * Also for a live stream that ends. Without a network every host fails at once, so the sender first asks the device
     * and sends [OnlineChanged]; otherwise all attempts are used up before the system reports the loss.
     */
    data class Failed(
        val attempt: AttemptId,
        val failure: StreamFailure,
    ) : AttemptEvent

    /** The answer to [AttemptCommand.RequestAgain] or [AttemptCommand.LoadStreams]. Null if the request failed. */
    data class AddonAnswered(
        val addon: AddonId,
        val streams: List<StreamOption>?,
        /** True only for the answer to [AttemptCommand.RequestAgain]. */
        val isFresh: Boolean = false,
    ) : AttemptEvent

    data class OnlineChanged(
        val isOnline: Boolean,
    ) : AttemptEvent

    /** [StreamAttempts.deadline] is reached. */
    data object TimePassed : AttemptEvent

    data object TryAnother : AttemptEvent

    /** Goes on after a pause in a live stream that cannot be sought: what was missed is gone. */
    data object Rejoin : AttemptEvent

    /** After the device was offline. */
    data object TryAgain : AttemptEvent

    data object ChooseMyself : AttemptEvent

    /** Back, or leaving the player. */
    data object Cancel : AttemptEvent
}

/** What has to be done, in this order. */
sealed interface AttemptCommand {
    /** Always follows the [Close] of the attempt before. */
    data class Open(
        val attempt: AttemptId,
        val stream: StreamKey,
        val link: StreamLink,
        val engine: EngineChoice,
        /** Null: the live edge, or wherever the stream begins. */
        val positionMs: Long?,
    ) : AttemptCommand

    data class Close(
        val attempt: AttemptId,
    ) : AttemptCommand

    /** Past every cache, because the link that is known does not work. */
    data class RequestAgain(
        val addon: AddonId,
    ) : AttemptCommand

    /** Every add-on must answer in the end, also with a failure. */
    data class LoadStreams(
        val addons: List<AddonId>,
    ) : AttemptCommand
}

/** What the user sees. */
sealed interface AttemptPhase {
    /** Asking for the same stream again. */
    data object Refreshing : AttemptPhase

    data object WaitingForStreams : AttemptPhase

    /** [isSlow]: offer "Try another". */
    data class Opening(
        val stream: StreamKey,
        val isSlow: Boolean = false,
    ) : AttemptPhase

    /** The first picture was there, so this stream is remembered. */
    data class Playing(
        val stream: StreamKey,
        val isSlow: Boolean = false,
    ) : AttemptPhase

    /** Offer "Try again". */
    data object Offline : AttemptPhase

    /** The end: the user chooses. [focus] is the first untried stream. */
    data class ListOpen(
        val focus: StreamKey?,
    ) : AttemptPhase

    /** The end: the user left. */
    data object Cancelled : AttemptPhase
}
