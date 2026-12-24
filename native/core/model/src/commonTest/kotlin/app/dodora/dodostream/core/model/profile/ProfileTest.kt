package app.dodora.dodostream.core.model.profile

import app.dodora.dodostream.core.model.ProfileId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProfileTest {
    private fun profile(
        id: Long,
        locked: Boolean = false,
        lastUsedAt: Long = id,
    ) = Profile(ProfileId(id), "Profile $id", Avatar.stored(""), locked, lastUsedAt)

    @Test
    fun `every avatar is read as it was stored`() {
        for (symbol in AvatarSymbol.entries) {
            for (color in AvatarColor.entries) {
                assertEquals(Avatar(symbol, color), Avatar.stored(Avatar(symbol, color).key))
            }
        }
    }

    @Test
    fun `an unknown part of an avatar does not change the other`() {
        assertEquals(Avatar(AvatarSymbol.Cat, AvatarColor.Blue), Avatar.stored("dragon:blue"))
        assertEquals(Avatar(AvatarSymbol.Rocket, AvatarColor.Green), Avatar.stored("rocket:plaid"))
        assertEquals(Avatar(AvatarSymbol.Cat, AvatarColor.Green), Avatar.stored(""))
    }

    @Test
    fun `new profiles look different from each other`() {
        val avatars = mutableListOf<Avatar>()
        repeat(AvatarColor.entries.size) { avatars += Avatar.unlike(avatars) }
        assertEquals(avatars.size, avatars.distinctBy { it.color }.size)
        assertEquals(avatars.size, avatars.distinctBy { it.symbol }.size)
    }

    @Test
    fun `only a single profile without a PIN is active without asking`() {
        assertNull(Profiles(emptyList()).active)
        assertEquals(ProfileId(1), Profiles(listOf(profile(1))).active?.id)
        assertNull(Profiles(listOf(profile(1, locked = true))).active)
        assertNull(Profiles(listOf(profile(1), profile(2))).active)
    }

    @Test
    fun `the chosen profile is active until it is gone`() {
        val both = listOf(profile(1), profile(2))
        assertEquals(ProfileId(2), Profiles(both, chosen = ProfileId(2)).active?.id)
        assertNull(Profiles(both, chosen = ProfileId(3)).active)
    }

    @Test
    fun `the last used comes first`() {
        val profiles = Profiles(listOf(profile(1, lastUsedAt = 5), profile(2, lastUsedAt = 9), profile(3, lastUsedAt = 7)))
        assertEquals(listOf(2L, 3L, 1L), profiles.byLastUse.map { it.id.value })
    }

    @Test
    fun `only from a profile without a PIN another one may be deleted without its PIN`() {
        val locked = profile(1, locked = true)
        val open = profile(2)
        val alsoLocked = profile(3, locked = true)
        val all = listOf(locked, open, alsoLocked)
        assertEquals(true, Profiles(all, chosen = open.id).mayDeleteWithoutPin(locked))
        assertEquals(false, Profiles(all, chosen = open.id).mayDeleteWithoutPin(open))
        assertEquals(false, Profiles(all, chosen = alsoLocked.id).mayDeleteWithoutPin(locked))
        assertEquals(false, Profiles(all).mayDeleteWithoutPin(locked))
    }
}
