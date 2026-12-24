package app.dodora.dodostream.core.model

import kotlin.jvm.JvmInline

// Row numbers of user.db. Never reused, so an old one cannot point to something new.

@JvmInline
value class ProfileId(
    val value: Long,
)

/** A title of one profile. Two profiles that watch the same film have two titles. */
@JvmInline
value class TitleId(
    val value: Long,
)

/** One viewing in the journal. */
@JvmInline
value class PlayId(
    val value: Long,
)

@JvmInline
value class AddonId(
    val value: Long,
)
