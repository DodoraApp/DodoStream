package app.dodora.dodostream.shared.launcher

import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.library.TitleKind

/** The home screen of the device, if it takes rows from apps. That is the one of Android TV. */
interface LauncherHost {
    val isSupported: Boolean

    /** The rows people see there. They can also hide one on the home screen itself. */
    suspend fun visible(): Set<LauncherRowId>

    /** Makes these all the rows of the app. The very first one may appear without a question. */
    suspend fun show(rows: List<LauncherRow>)

    /** Lets the system ask whether [row], one of those shown, may appear. True if it does. */
    suspend fun ask(row: LauncherRowId): Boolean
}

data class LauncherRowId(
    val profile: ProfileId,
    /** The key of the row on Home. */
    val key: String,
)

data class LauncherRow(
    val id: LauncherRowId,
    val name: String,
    /** Null leaves those that are there. */
    val cards: List<LauncherCard>?,
)

data class LauncherCard(
    /** Unique in its row. */
    val key: String,
    val kind: TitleKind,
    val name: String,
    val description: String?,
    val pictureUrl: String?,
    val shape: Shape,
    /** What [LauncherLinks.open] takes when somebody presses the card. */
    val link: String,
    val season: Int? = null,
    val episode: Int? = null,
    val episodeName: String? = null,
    val positionMs: Long? = null,
    val durationMs: Long? = null,
) {
    enum class Shape { Wide, Poster, Square }
}
