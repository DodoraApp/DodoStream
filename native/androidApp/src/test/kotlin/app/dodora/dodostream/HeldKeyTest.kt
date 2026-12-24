package app.dodora.dodostream

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Holding OK on a remote. Android repeats a held key and sends the rest of the press to a menu that opens meanwhile. */
@RunWith(RobolectricTestRunner::class)
// Another version than the other tests: Compose keeps state per process that a second activity test would inherit.
@Config(sdk = [34], qualifiers = "en-w960dp-h540dp-land-television-xhdpi")
class HeldKeyTest : RemoteTest() {
    @Test
    fun `holding ok opens a menu that waits for a press of its own, again and again`() =
        // Without an add-on, Home shows what was watched.
        onTv(prepare = { koin -> watch(koin, "tt1", "Half a Movie", minutes = 50) }) {
            waitFor("the card") { "home-continue-tt1" in focusedTags() }

            // Each choice changes the entry, so a wrong click would show at once.
            listOf(ADD, REMOVE, ADD).forEach { entry ->
                press(KeyEvent.KEYCODE_DPAD_CENTER, repeats = 6)
                assertEquals("the menu is open and nothing was chosen", listOf(entry), entries())
                press(KeyEvent.KEYCODE_DPAD_CENTER)
                waitFor("the choice of a press of its own") { entries().isEmpty() }
            }
        }

    private fun entries() = texts().filter { it == ADD || it == REMOVE }

    private companion object {
        const val ADD = "Add to My List"
        const val REMOVE = "Remove from My List"
    }
}
