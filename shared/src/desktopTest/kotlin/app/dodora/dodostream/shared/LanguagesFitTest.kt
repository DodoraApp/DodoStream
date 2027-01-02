package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import app.dodora.dodostream.core.data.platform.AppChannel
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.settings.AppLanguage
import org.koin.core.context.GlobalContext
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

/** The places with the least room, in every language: no text is cut off and no word broken that is whole in English. */
@OptIn(ExperimentalTestApi::class)
class LanguagesFitTest : WindowScreenshotTest() {
    private val problems = mutableListOf<String>()

    @Test
    fun `the pages on a TV`() = pages(Tv, "nav")

    @Test
    fun `the pages on a phone`() = pages(Phone, "tab")

    @Test
    fun `what an extended add-on says about a series on a TV`() = extended(Tv)

    @Test
    fun `what an extended add-on says about a series on a phone`() = extended(Phone)

    private fun extended(size: Size) {
        withCinema = true
        withExtended = true
        runApp(size, AppChannel.Release) {
            waitForTag("hero-action")
            if (size == Tv) useRemote() else useTouch()
            openCard(if (size == Tv) "hero-details" else "hero-action-1")
            waitForTag("details-episode-s2e4")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-episodes"))
            everyLanguage("episodes")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-people"))
            everyLanguage("people")
        }
        assertEquals("", problems.joinToString("\n"))
    }

    @Test
    fun `the player on a TV`() = player(Tv)

    @Test
    fun `the player on a phone`() = player(PhoneLandscape)

    @Test
    fun `the question about AniSkip on a TV`() = aniSkipQuestion(Tv)

    @Test
    fun `the question about AniSkip on a phone`() = aniSkipQuestion(PhoneLandscape)

    @Test
    fun `what Trakt adds on a TV`() = trakt(Tv)

    @Test
    fun `what Trakt adds on a phone`() = trakt(Phone)

    @Test
    fun `the collection page on a TV`() = collection(Tv)

    @Test
    fun `the collection page on a phone`() = collection(Phone)

    private fun collection(size: Size) {
        withCollection = true
        collectionFixture.mode = CollectionFixture.Mode.NotInstalled
        runApp(size, AppChannel.Release) {
            waitForTag("hero-action")
            if (size == Tv) useRemote() else useTouch()
            openCard("home-1-movie-pick-c1")
            waitForText("The add-ons of this collection are not installed")
            everyLanguage("collection")
        }
        assertEquals("", problems.joinToString("\n"))
    }

    private fun trakt(size: Size) {
        withCinema = true
        withTrakt = true
        runApp(size, AppChannel.Release) {
            waitForTag("hero-action")
            if (size == Tv) useRemote() else useTouch()
            openPage("home-continue-ferry")
            waitForTag("details-people")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-extras-offer"))
            everyLanguage("offer of Trakt")
            press("offer-decline")
            waitForTag("details-extras-off")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-extras-off"))
            everyLanguage("Trakt is off")
            onNode(hasClickAction() and hasAnyAncestor(hasTestTag("details-extras-off"))).performSemanticsAction(SemanticsActions.OnClick)
            waitForTag("extras-dialog")
            everyLanguage("dialog about Trakt")
            if (size == Tv) showsAllOf("extras-dialog")
            onNode(hasClickAction() and hasText("Turn on") and hasAnyAncestor(hasTestTag("extras-dialog")))
                .performSemanticsAction(SemanticsActions.OnClick)
            waitForTag("title-ratings")
            pressBack()
            press(if (size == Tv) "nav-settings" else "tab-settings")
            waitForTag("settings-online")
            everyLanguage("settings")
            press("settings-online")
            waitForTag("online-trakt")
            everyLanguage("online services")
        }
        assertEquals("", problems.joinToString("\n"))
    }

    /** A remote moves between buttons only, so all of the text has to be in sight. */
    private suspend fun SkikoComposeUiTest.showsAllOf(tag: String) {
        for (language in AppLanguage.entries) {
            val _ = inLanguage(language)
            val range =
                onNode(hasScrollAction() and hasAnyAncestor(hasTestTag(tag)))
                    .fetchSemanticsNode()
                    .config[SemanticsProperties.VerticalScrollAxisRange]
            if (range.maxValue() > 0) problems += "${language.code}: ${range.maxValue()} too high"
        }
        val _ = inLanguage(AppLanguage.English)
    }

    private fun aniSkipQuestion(size: Size) {
        withCinema = true
        withStreams = true
        withAnime = true
        runApp(size, AppChannel.Release) {
            openAniSkipQuestion(size)
            everyLanguage("question about AniSkip")
            if (size == Tv) showsAllOf("aniskip-question")
        }
        assertEquals("", problems.joinToString("\n"))
    }

    private fun pages(
        size: Size,
        chrome: String,
    ) {
        withCinema = true
        withMyList = true
        // Its details have the longest line of facts and every rating.
        withRich = true
        // The released app has no tab for the gallery.
        runApp(size, AppChannel.Release) {
            waitForTag("hero-action")
            if (size == Tv) useRemote() else useTouch()
            everyLanguage("home")
            press("$chrome-library")
            everyLanguage("library")
            press("$chrome-search")
            everyLanguage("search")
            press("$chrome-settings")
            waitForTag("settings-profile")
            everyLanguage("settings")
            for (page in listOf("playback", "subtitles", "about", "profile")) {
                press("settings-$page")
                waitForTag("settings-$page-page")
                everyLanguage("settings, $page")
                if (page != "profile") pressBack()
            }
            press("profile-pin")
            waitForTag("pin-panel")
            everyLanguage("PIN")
            pressBack()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("pin-panel")).fetchSemanticsNodes().isEmpty() }
            press("profile-delete")
            everyLanguage("question before deleting")
            pressBack()
            pressBack()
            press("$chrome-home")
            waitForTag("hero-action")
            openCard(if (size == Tv) "hero-details" else "hero-action-1")
            waitForTag("details-action")
            everyLanguage("details")
        }
        assertEquals("", problems.joinToString("\n"))
    }

    private fun player(size: Size) {
        withCinema = true
        withStreams = true
        stoppedAt = NOW_MILLIS
        runApp(size, AppChannel.Release) {
            waitForTag("hero-action")
            if (size == Tv) useRemote() else useTouch()
            openCard(if (size == Tv) "hero-details" else "hero-action-1")
            waitForText("Resume S2 E4 · 18 min left")
            press("details-action")
            waitForText("Lantern\n4K HDR")
            everyLanguage("streams")
            click("Lantern\n4K HDR")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.lastOrNull()?.state?.value?.isMoving == true }
            engines.last().seekTo(1_234_000)
            engines.last().pause()
            waitForTag("player-picture")
            if (size == Tv) {
                waitUntilFocused("player-picture")
                pressKey(Key.DirectionUp)
            } else {
                onNodeWithTag("player-picture").performTouchInput { click(center) }
            }
            waitForTag("player-bar")
            everyLanguage("player")
            onNode(hasClickAction() and hasAnyAncestor(hasTestTag("player-more"))).performSemanticsAction(SemanticsActions.OnClick)
            waitForText("Fill screen")
            everyLanguage("player, more")
        }
        assertEquals("", problems.joinToString("\n"))
    }

    /** Checks what is on screen in every language and leaves it in English. */
    private suspend fun SkikoComposeUiTest.everyLanguage(place: String) {
        val inEnglish = inLanguage(AppLanguage.English).map { it.first }.toSet()
        for (language in AppLanguage.entries - AppLanguage.English) {
            for ((text, problem) in inLanguage(language)) {
                if (text !in inEnglish && text !in Cinema.texts) problems += "$place, ${language.code}: $problem \"$text\""
            }
        }
        inLanguage(AppLanguage.English)
    }

    private suspend fun SkikoComposeUiTest.inLanguage(language: AppLanguage): List<Pair<String, String>> {
        GlobalContext.get().get<ProfileStore>().setLanguage(ProfileId(1), language)
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { Locale.getDefault().toLanguageTag() == language.code }
        rest()
        return onAllNodes(hasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { node ->
            val layouts = mutableListOf<TextLayoutResult>()
            val _ = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
            val layout = layouts.firstOrNull() ?: return@mapNotNull null
            layout.problem()?.let { layout.layoutInput.text.text to it }
        }
    }

    private fun TextLayoutResult.problem(): String? {
        val text = layoutInput.text.text
        val lines = 0..<lineCount
        val isCut =
            multiParagraph.didExceedMaxLines || lines.any { isLineEllipsized(it) || getLineRight(it) - getLineLeft(it) > size.width + 1 }
        val ends = lines.map { getLineEnd(it) }.filter { it in 1..<text.length }
        return when {
            isCut -> "cuts off"
            ends.any { text[it - 1].isLetter() && text[it].isLetter() } -> "breaks a word of"
            else -> null
        }
    }

    private companion object {
        val hasTextLayout =
            SemanticsMatcher("has a text layout") { SemanticsActions.GetTextLayoutResult in it.config }
    }
}
