package app.dodora.dodostream.core.model.profile

import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.settings.AppLanguage

data class Profile(
    val id: ProfileId,
    val name: String,
    val avatar: Avatar,
    /** Protected by a PIN. */
    val locked: Boolean,
    val lastUsedAt: Long,
    /** The ID of the theme, or null for the default one. */
    val theme: String? = null,
    /** Null for the language of the device. */
    val language: AppLanguage? = null,
)

/** Every profile on this device in its fixed order, and who is watching. */
data class Profiles(
    val all: List<Profile>,
    /** Who was picked since the app started. */
    val chosen: ProfileId? = null,
) {
    /** Who is watching. Null without a profile, and while the picker has to ask. */
    val active: Profile? = all.firstOrNull { it.id == chosen } ?: all.singleOrNull()?.takeIf { !it.locked }

    /**
     * Whether whoever is watching may delete [profile] without its PIN, so that a forgotten one does not lock it for good.
     * Only from a profile without a PIN, and never the own one, whose page asks for the PIN.
     */
    fun mayDeleteWithoutPin(profile: Profile): Boolean = active != null && !active.locked && profile.id != active.id

    /** The profiles, the last used first. */
    val byLastUse: List<Profile> get() = all.sortedByDescending { it.lastUsedAt }

    /** Whose theme and language the app has. While the picker asks, that is the one it preselects. */
    val face: Profile? get() = active ?: all.maxByOrNull { it.lastUsedAt }
}
