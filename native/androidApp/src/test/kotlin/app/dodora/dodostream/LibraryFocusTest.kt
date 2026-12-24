package app.dodora.dodostream

import android.view.KeyEvent
import app.dodora.dodostream.core.data.library.ListRepository
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Between the tabs, the filters and the list of the library. Android gives lost focus to the navigation. */
@RunWith(RobolectricTestRunner::class)
// Another version than the other tests: Compose keeps state per process that a second activity test would inherit.
@Config(sdk = [33], qualifiers = "en-w960dp-h540dp-land-television-xhdpi")
class LibraryFocusTest : RemoteTest() {
    @Test
    fun `down leads from the tabs and the filters into the list, and a chosen tab keeps focus`() =
        onTv(
            prepare = { koin ->
                val whole = watch(koin, "tt1", "Whole Movie", minutes = 99)
                val half = watch(koin, "tt2", "Half a Movie", minutes = 50)
                koin.get<ListRepository>().add(whole)
                koin.get<ListRepository>().add(half)
            },
        ) {
            waitFor("the card") { "home-continue-tt2" in focusedTags() }
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            repeat(2) { press(KeyEvent.KEYCODE_DPAD_DOWN) }
            assertFocus("nav-library")
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertFocus("my-list")

            press(KeyEvent.KEYCODE_DPAD_UP)
            assertFocus("my-list-filter-started")
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            assertFocus("my-list-sort")
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            assertFocus("my-list")

            repeat(2) { press(KeyEvent.KEYCODE_DPAD_UP) }
            assertFocus("library-tabs")
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            waitFor("the history") { "history" in tags() }
            assertFocus("library-tabs")
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            assertFocus("history")

            // The open destination chosen again leads back to where somebody was.
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            assertFocus("nav-library")
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertFocus("history")
        }

    private fun assertFocus(tag: String) = waitFor("focus on $tag") { tag in focusedTags() }
}
