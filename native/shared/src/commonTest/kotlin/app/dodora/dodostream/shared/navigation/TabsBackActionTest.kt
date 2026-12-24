package app.dodora.dodostream.shared.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

class TabsBackActionTest {
    @Test
    fun `the remote goes to the navigation first and leaves from there on any tab`() {
        AppTab.entries.forEach { tab ->
            assertEquals(TabsBackAction.FocusNavigation, tabsBackAction(touch = false, navigationFocused = false, tab = tab))
            assertEquals(TabsBackAction.LeaveApp, tabsBackAction(touch = false, navigationFocused = true, tab = tab))
        }
    }

    @Test
    fun `touch returns to Home first and leaves from there`() {
        AppTab.entries.forEach { tab ->
            val expected = if (tab == AppTab.Home) TabsBackAction.LeaveApp else TabsBackAction.SelectHome
            assertEquals(expected, tabsBackAction(touch = true, navigationFocused = false, tab = tab))
        }
    }
}
