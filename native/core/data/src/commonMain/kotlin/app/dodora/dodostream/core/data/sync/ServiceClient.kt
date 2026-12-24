package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.model.library.ExternalId
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.sync.TrackingService
import kotlinx.serialization.Serializable

/** What the user enters on another device to connect an account. */
data class SignInCode(
    /** Proves to the service that it is this app that asks; never shown. */
    val secret: String,
    val userCode: String,
    /** Where to enter [userCode]. */
    val address: String,
    /** The same with the code filled in, for a QR code. */
    val quickAddress: String,
    val expiresInSeconds: Int,
    val intervalSeconds: Int,
)

sealed interface SignInAnswer {
    data class Accepted(
        val tokens: Tokens,
    ) : SignInAnswer

    data object Waiting : SignInAnswer

    /** Asked too often. */
    data object TooFast : SignInAnswer

    data object Declined : SignInAnswer

    data object Expired : SignInAnswer
}

@Serializable
data class Tokens(
    val access: String,
    val refresh: String,
    /** Epoch milliseconds. */
    val expiresAt: Long,
) {
    /** Never into a log. */
    override fun toString() = "Tokens"
}

data class ServiceAccount(
    val id: String,
    val name: String,
)

/** A title at a service with everything it holds of it. */
class RemoteTitle(
    /** Unique at the service, without a colon. */
    val id: String,
    val kind: TitleKind,
    val name: String?,
    val year: Int?,
    val ids: List<ExternalId>,
    val plays: List<RemoteViewing> = emptyList(),
    /** When it was put on the list that stands for My List. */
    val listedAt: Long? = null,
    /** The IDs of the show this broadcast block of an anime is a part of. */
    val show: List<ExternalId> = emptyList(),
)

class RemoteViewing(
    /** Unique within the title. */
    val key: String,
    val season: Int?,
    val number: Int?,
    /** Null if the service knows no time. */
    val playedAt: Long?,
    /** Season and number in [RemoteTitle.show]. */
    val place: Pair<Int, Int>? = null,
)

/** All that a service holds of the titles in [covers], or of every title if that is null. */
class RemoteArea(
    val titles: List<RemoteTitle>,
    val covers: Set<String>? = null,
)

class ServicePull(
    /** What to hand in next time. Kept only once everything else is stored. */
    val saved: String,
    val plays: RemoteArea? = null,
    val list: RemoteArea? = null,
)

/** A change for the service, or a question about it. */
class Outgoing(
    val id: Long,
    val kind: TitleKind,
    val ids: List<ExternalId>,
    val name: String,
    val year: Int?,
    val season: Int? = null,
    val number: Int? = null,
    /** The show and the numbers at IMDb, if the title itself is only a part of that show. */
    val place: OutgoingPlace? = null,
    /** Null for a viewing without a known time. */
    val playedAt: Long? = null,
    /** The entries at the service to remove, as `title:key`. */
    val remoteKeys: List<String> = emptyList(),
    /** Something of the title counts as watched. */
    val isWatched: Boolean = false,
)

class OutgoingPlace(
    val imdb: String,
    val season: Int,
    val number: Int,
)

enum class ChangeKind { AddPlays, RemovePlays, AddToList, RemoveFromList }

enum class Rejection(
    /** The text in the database. */
    val key: String,
) {
    /** The service does not know the title or the episode. */
    Unknown("unknown"),

    /** The account may hold no more. */
    Full("full"),

    /** It would destroy something else there, so the service stays as it is. Not worth a word to the user. */
    Needless("needless"),
    ;

    companion object {
        fun stored(key: String?): Rejection = entries.find { it.key == key } ?: Unknown
    }
}

/** One service. Every call may throw a [ServiceFailure]; none keeps a state between two calls but its limits. */
interface ServiceClient {
    val service: TrackingService

    /** Whether the account keeps one viewing of an episode, not every repeat. [saved] is that of the last [pull]. */
    fun keepsOneViewing(saved: String?): Boolean

    /** In which order changes go out; null for the one in which they happened. */
    val order: List<ChangeKind>? get() = null

    /** A change depends on the state the changes before it left, so the app looks in between. */
    val looksBetweenKinds: Boolean get() = false

    /** How many changes fit into one request. */
    val batchSize: Int

    suspend fun startSignIn(): SignInCode

    suspend fun checkSignIn(code: SignInCode): SignInAnswer

    suspend fun refresh(tokens: Tokens): Tokens

    suspend fun revoke(tokens: Tokens)

    suspend fun account(session: ServiceSession): ServiceAccount

    /**
     * What changed since [saved]. Null if nothing did. [thorough] looks at the content even if the service claims that
     * nothing changed, to find out what became of a report; a service whose times can be relied on may answer without
     * content instead. [inDoubt] names the titles of such reports.
     */
    suspend fun pull(
        session: ServiceSession,
        saved: String?,
        thorough: Boolean,
        inDoubt: Set<String>,
    ): ServicePull?

    /** Reports [changes], all of one [kind]. Returns those the service refuses for good. [saved] is that of the last [pull]. */
    suspend fun send(
        session: ServiceSession,
        saved: String?,
        kind: ChangeKind,
        changes: List<Outgoing>,
    ): Map<Long, Rejection>

    /** Tells what is on the screen right now. */
    suspend fun report(
        session: ServiceSession,
        item: Outgoing,
        isPlaying: Boolean,
        percent: Double,
    )
}

/** Runs a request with a valid access token and renews it when the service no longer takes it. */
interface ServiceSession {
    suspend fun <T> request(block: suspend (accessToken: String) -> T): T
}

class ServiceFailure(
    val reason: Reason,
    /** How long the service wants to be left alone. */
    val waitSeconds: Long? = null,
    detail: String? = null,
) : Exception("$reason${detail?.let { " ($it)" }.orEmpty()}") {
    enum class Reason(
        /** The text in the database. */
        val key: String,
    ) {
        Offline("offline"),
        Unreachable("unreachable"),

        /** Lost after it was sent: it may have arrived. */
        Unclear("unclear"),

        /** Too many requests. */
        Busy("busy"),

        /** The account has no requests left for today. */
        DailyLimit("daily_limit"),

        /** The account is no longer connected. */
        SignedOut("signed_out"),

        /** The service refuses the app or the account. */
        Refused("refused"),

        /** The service answers, but cannot do anything with this very request. */
        Invalid("invalid"),
        ;

        companion object {
            fun stored(key: String?): Reason = entries.find { it.key == key } ?: Unreachable
        }
    }
}
