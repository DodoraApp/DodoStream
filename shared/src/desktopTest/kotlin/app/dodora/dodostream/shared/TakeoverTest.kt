package app.dodora.dodostream.shared

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.dodora.dodostream.core.data.legacy.LegacyContent
import app.dodora.dodostream.core.data.legacy.TakenProfile
import app.dodora.dodostream.core.data.legacy.TakeoverReport
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.settings.AppLanguage
import app.dodora.dodostream.shared.feature.takeover.TakeoverPage
import app.dodora.dodostream.shared.language.DeviceLocale
import app.dodora.dodostream.shared.language.ProvideAppLanguage
import org.koin.core.context.stopKoin
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test

/** The first start as an update of the old app (up to 0.12). */
@OptIn(ExperimentalTestApi::class)
class TakeoverTest : AppTest() {
    override val addons = LineUps.normal()

    @AfterTest
    fun restoreLocale() = Locale.setDefault(DeviceLocale)

    private fun found(
        people: List<String>,
        addons: List<String>,
        lost: Int = 0,
    ): LegacyContent {
        val icons = listOf("rocket", "flower", "game-controller", "moon", "pizza", "fish")
        val colors = listOf("#3B82F6", "#F472B6", "#22C55E", "#7C3AED", "#F97316", "#14B8A6")
        val profiles =
            people.withIndex().joinToString { (index, name) ->
                val pin = if (index == 0) ""","pin":"123456"""" else ""
                """"p$index":{"id":"p$index","name":"$name","avatarIcon":"${icons[index % icons.size]}",
                    "avatarColor":"${colors[index % colors.size]}","createdAt":1,"lastUsedAt":${100 - index}$pin}"""
            }
        val installed =
            addons.withIndex().joinToString { (index, name) ->
                val url = if (index >= addons.size - lost) "" else "https://a$index.test/manifest.json"
                """"a$index":{"id":"a$index","manifestUrl":"$url","installedAt":$index,
                    "manifest":{"id":"a$index","name":"$name","version":"1.0.0","types":["movie"],"resources":["stream"]}}"""
            }
        return LegacyContent.Found("""{"state":{"profiles":{$profiles}}}""", """{"state":{"addons":{$installed}},"version":3}""")
    }

    @Test
    fun `the page comes first, then who is watching`() {
        legacy = found(listOf("Mia", "Jonas"), listOf("Cinema"))
        runApp(Tv, people = emptyList()) {
            waitForTag("takeover")
            waitUntilFocused("takeover-continue")
            waitForText("PINs now have 4 digits. Use the first 4 of the old PIN: Mia")
            press("takeover-continue")
            waitForTag("profile-picker")
        }
        // The next start knows it is done.
        stopKoin()
        runApp(Tv, people = emptyList()) { waitForTag("profile-picker") }
    }

    @Test
    fun `one person without a PIN gets to Home`() {
        legacy = LegacyContent.Found("""{"state":{"profiles":{"a":{"name":"Mia"}}}}""", null)
        runApp(Phone, people = emptyList()) {
            waitForTag("takeover-continue")
            press("takeover-continue")
            waitForTag("tab-home")
        }
    }

    @Test
    fun `unreadable data leads to the setup`() {
        legacy = LegacyContent.Unreadable
        runApp(Tv, people = emptyList()) {
            waitUntilFocused("takeover-continue")
            assertScreenshot("tv/takeover-failed")
            press("takeover-continue")
            waitForTag("profile-form")
        }
    }

    @Test
    fun `how the page looks`() {
        legacy = found(listOf("Mia", "Jonas", "Lena"), listOf("Cinema", "Northern Lights", "Subtitle Island"))
        show("takeover", listOf(Tv, Phone, TabletPortrait))
    }

    @Test
    fun `a lot fits on a TV`() {
        val people = listOf("Mia", "Jonas", "Lena", "Maximilian", "Ada", "Tom", "Kim", "Grandma", "Guest", "Noah")
        legacy = found(people, List(14) { "Quite a long add-on ${it + 1}" }, lost = 5)
        show("takeover-full", listOf(Tv, Phone))
    }

    @Test
    fun `the longer German texts fit on a TV`() =
        runSkikoComposeUiTest(Tv * 2f, Density(2f)) {
            val people = List(10) { TakenProfile("Maximilian ${it + 1}", "cat:green", pinShortened = true) }
            val names = List(12) { "Quite a long add-on ${it + 1}" }
            setContent {
                ProvideAppLanguage(AppLanguage.German) {
                    DodoTheme { TakeoverPage(TakeoverReport(people, names, names), {}, Modifier.background(DodoTheme.colors.background)) }
                }
            }
            assertScreenshot("tv/takeover-german")
        }

    private fun show(
        name: String,
        sizes: List<Size>,
    ) {
        for (size in sizes) {
            runApp(size, density = 2f, people = emptyList()) { picture(name, size) }
            forgetEverything()
        }
    }

    private fun SkikoComposeUiTest.picture(
        name: String,
        size: Size,
    ) {
        waitForTag("takeover")
        if (size == Tv) useRemote() else useTouch()
        if (size == Tv) waitUntilFocused("takeover-continue")
        onNodeWithTag("takeover-continue").assertIsDisplayed()
        val window = mapOf(Tv to "tv", Phone to "phone", TabletPortrait to "tablet").getValue(size)
        assertScreenshot("$window/$name")
    }
}
