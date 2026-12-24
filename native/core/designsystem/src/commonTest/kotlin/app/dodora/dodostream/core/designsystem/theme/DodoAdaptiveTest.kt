package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DodoAdaptiveTest {
    @Test
    fun `phone portrait uses the tab bar, slides and a bottom sheet`() {
        val sizeClass = DodoWindowSizeClass.fromDp(width = 400.dp, height = 800.dp)
        assertEquals(DodoWidthSizeClass.Compact, sizeClass.width)
        assertEquals(DodoHeightSizeClass.Medium, sizeClass.height)
        assertTrue(sizeClass.usesTabBar)
        assertFalse(sizeClass.usesNavRail)
        assertTrue(sizeClass.usesSlideTransitions)
        assertFalse(sizeClass.usesDialogs)
    }

    @Test
    fun `phone landscape keeps the tab bar and slides despite expanded width`() {
        val sizeClass = DodoWindowSizeClass.fromDp(width = 915.dp, height = 412.dp)
        assertEquals(DodoWidthSizeClass.Expanded, sizeClass.width)
        assertEquals(DodoHeightSizeClass.Compact, sizeClass.height)
        assertTrue(sizeClass.usesTabBar)
        assertTrue(sizeClass.usesSlideTransitions)
        assertFalse(sizeClass.usesDialogs)
    }

    @Test
    fun `tablet portrait uses the tab bar and a dialog`() {
        val sizeClass = DodoWindowSizeClass.fromDp(width = 800.dp, height = 1280.dp)
        assertEquals(DodoWidthSizeClass.Medium, sizeClass.width)
        assertEquals(DodoHeightSizeClass.Expanded, sizeClass.height)
        assertTrue(sizeClass.usesTabBar)
        assertTrue(sizeClass.usesSlideTransitions)
        assertTrue(sizeClass.usesDialogs)
    }

    @Test
    fun `tablet landscape and TV use the nav rail and fade transitions`() {
        listOf(1280.dp to 800.dp, 1280.dp to 720.dp).forEach { (width, height) ->
            val sizeClass = DodoWindowSizeClass.fromDp(width = width, height = height)
            assertEquals(DodoWidthSizeClass.Expanded, sizeClass.width)
            assertEquals(DodoHeightSizeClass.Medium, sizeClass.height)
            assertTrue(sizeClass.usesNavRail)
            assertFalse(sizeClass.usesTabBar)
            assertFalse(sizeClass.usesSlideTransitions)
            assertTrue(sizeClass.usesDialogs)
        }
    }

    @Test
    fun `a short expanded window is treated as phone landscape rather than a rail`() {
        val sizeClass = DodoWindowSizeClass.fromDp(width = 1280.dp, height = 400.dp)
        assertEquals(DodoHeightSizeClass.Compact, sizeClass.height)
        assertTrue(sizeClass.usesTabBar)
        assertTrue(sizeClass.usesSlideTransitions)
        assertFalse(sizeClass.usesDialogs)
    }
}
