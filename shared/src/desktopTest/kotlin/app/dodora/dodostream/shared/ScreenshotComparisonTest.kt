package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasRequestFocusAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeLeft
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.home.HomeLayoutStore
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.platform.AppChannel
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.attempts.StreamFailure
import app.dodora.dodostream.core.model.chapters.ChapterMark
import app.dodora.dodostream.core.model.rules.HomeRowId
import app.dodora.dodostream.core.model.settings.AppLanguage
import app.dodora.dodostream.core.model.settings.PlaybackSettings
import app.dodora.dodostream.core.model.tracks.AudioTrack
import app.dodora.dodostream.core.model.tracks.SubtitleOption
import app.dodora.dodostream.shared.feature.player.SimulatedStream
import app.dodora.dodostream.shared.language.DeviceLocale
import kotlinx.coroutines.flow.first
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import java.awt.image.BufferedImage
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** What counts as a difference between two images. */
class ScreenshotComparisonTest {
    @Test
    fun `a moved or missing detail is a difference, anti-aliasing is not`() {
        val image = BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB)
        val softer = BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB).apply { setRGB(3, 3, 0x080808) }
        val withLine = BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB).apply { (0..9).forEach { setRGB(it, 5, 0xFFFFFF) } }
        assertNull(difference(image, softer))
        assertNotNull(difference(image, withLine))
        assertNotNull(difference(image, BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB)))
    }

    @Test
    fun `on another system only the edges of letters may differ`() {
        val stem = BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB).apply { column(50, 0xFFFFFF, 0xFFFFFF, 0x404040) }
        val smoother = BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB).apply { column(50, 0xC0C0C0, 0xFFFFFF, 0x909090) }
        val moved = BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB).apply { column(53, 0xFFFFFF, 0xFFFFFF, 0x404040) }
        val missing = BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB)
        assertNotNull(difference(stem, smoother))
        assertNull(difference(stem, smoother, sameLetters = false))
        assertNotNull(difference(stem, moved, sameLetters = false))
        assertNotNull(difference(stem, missing, sameLetters = false))
        assertNotNull(difference(missing, stem, sameLetters = false))
    }

    @Test
    fun `the difference image marks what changed and what only one image covers`() {
        val before = BufferedImage(20, 10, BufferedImage.TYPE_INT_ARGB)
        val after = BufferedImage(30, 10, BufferedImage.TYPE_INT_ARGB).apply { setRGB(3, 3, 0xFFFFFF) }
        val marked = differenceImage(before, after)
        assertEquals(30, marked.width)
        assertEquals(0xFF0000, marked.getRGB(3, 3) and 0xFFFFFF)
        assertEquals(0xFF0000, marked.getRGB(25, 0) and 0xFFFFFF)
        assertEquals(0, marked.getRGB(0, 0) and 0xFFFFFF)
    }

    private fun BufferedImage.column(
        x: Int,
        vararg colors: Int,
    ) = colors.forEachIndexed { index, color -> (0 until height).forEach { y -> setRGB(x + index, y, color) } }
}
