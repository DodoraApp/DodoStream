package app.dodora.dodostream.shared.time

import androidx.compose.runtime.Composable

/** What the clock on the wall shows at the time [at], written as if it were UTC. */
internal expect fun localMillis(at: Long): Long

/** The time at which the clock on the wall shows [local]. */
internal fun timeOfLocal(local: Long): Long = local - (localMillis(local) - local)

/** Writes the time of day like the rest of the device does, "21:40" or "9:40 PM". */
@Composable
internal expect fun rememberTimeFormat(): (at: Long) -> String

/** Some languages put a narrow space before "PM", which the font of the app does not have. */
internal fun String.withPlainSpaces() = replace('\u202f', ' ')
