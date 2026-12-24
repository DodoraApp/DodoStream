package app.dodora.dodostream.shared

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasRequestFocusAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.dodora.dodostream.core.data.platform.AppChannel
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.gallery_menu_destructive
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import org.jetbrains.compose.resources.getString
import org.koin.core.context.stopKoin
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tabs, panels, pages, Back and focus of the real [App]. */
@OptIn(ExperimentalTestApi::class)
class AppNavigationTest : AppTest() {
    @Test
    fun `starting the app sends no request`() =
        runApp(Tv) {
            waitForIdle()
            assertEquals(emptyList(), requests)
        }

    @Test
    fun `the gallery is a destination of dev builds only`() {
        runApp(Tv, AppChannel.Release) {
            onNodeWithTag("nav-home").assertIsSelected()
            onNodeWithTag("nav-gallery").assertDoesNotExist()
        }
        stopKoin()
        runApp(Tv, AppChannel.Dev) { onNodeWithTag("nav-gallery").assertExists() }
    }

    @Test
    fun `every gallery section renders on TV, tablet and phone windows`() {
        mapOf(Tv to "nav", TabletLandscape to "nav", TabletPortrait to "tab", Phone to "tab").forEach { (size, chrome) ->
            runApp(size) {
                onNodeWithTag("$chrome-gallery").performClick()
                GallerySections.forEach { section ->
                    onNodeWithTag("gallery-list").performScrollToNode(hasTestTag("gallery-section-$section"))
                    onNodeWithTag("gallery-section-$section").assertExists()
                }
            }
            stopKoin()
        }
    }

    @Test
    fun `back from a pushed screen restores focus to the control that opened it`() {
        listOf(Tv to "nav", Phone to "tab").forEach { (size, chrome) ->
            runApp(size) {
                onNodeWithTag("$chrome-gallery").performClick()
                onNodeWithTag("gallery-list").performScrollToNode(hasTestTag("gallery-section-transitions"))
                onNodeWithTag("gallery-open-pushed").requestFocus()
                press("gallery-open-pushed")
                waitUntilFocused("gallery-pushed-back")

                pressBack()
                waitUntilFocused("gallery-open-pushed")
                assertEquals(0, exits)
            }
            stopKoin()
        }
    }

    @Test
    fun `back on wide windows moves focus to the selected rail item before it exits`() =
        runApp(Tv) {
            onNodeWithTag("nav-gallery").performClick()
            useRemote()
            onNodeWithTag("gallery-preset-sapphire").requestFocus()

            pressBack()
            onNodeWithTag("nav-gallery").assertIsFocused()
            assertEquals(0, exits)

            pressBack()
            assertEquals(1, exits)
        }

    @Test
    fun `after back to the rail, moving into the content returns to the item that was left`() =
        runApp(Tv) {
            onNodeWithTag("nav-gallery").performClick()
            useRemote()
            mapOf(
                "theme" to "gallery-preset-amethyst",
                "overlays" to "gallery-open-picker",
                "cards" to "gallery-landscape-1",
            ).forEach { (section, item) ->
                onNodeWithTag("gallery-list").performScrollToNode(hasTestTag("gallery-section-$section"))
                onNodeWithTag(item).requestFocus()
                pressBack()
                onNodeWithTag("nav-gallery").assertIsFocused()

                runOnIdle { focusManager.moveFocus(FocusDirection.Right) }
                waitForIdle()
                onNodeWithTag(item).assertIsFocused()
            }
        }

    @Test
    fun `a tab chosen in the rail takes focus, on its first item and later on the one that was left`() =
        runApp(Tv) {
            useRemote()
            waitUntilFocused("home-install")
            choose("nav-gallery")
            waitUntilFocused("gallery-preset-emerald")
            onNodeWithTag("gallery-preset-sapphire").requestFocus()

            choose("nav-library")
            waitUntilFocused("library-browse")
            choose("nav-gallery")
            waitUntilFocused("gallery-preset-sapphire")
            // Also when it is the open one.
            choose("nav-gallery")
            waitUntilFocused("gallery-preset-sapphire")
        }

    @Test
    fun `who only walks through the rail stays in it`() =
        runApp(Tv) {
            useRemote()
            waitUntilFocused("home-install")
            onNodeWithTag("nav-home").requestFocus()
            pressKey(Key.DirectionDown)
            waitForIdle()
            onNodeWithTag("nav-search").assertIsFocused()
        }

    private fun ComposeUiTest.choose(destination: String) {
        // The way in leads to the open destination first.
        repeat(2) { onNodeWithTag(destination).requestFocus() }
        pressKey(Key.Enter)
        waitForIdle()
    }

    @Test
    fun `back by touch returns to Home before it exits, with the rail and with the tab bar`() {
        listOf(TabletLandscape to "nav", Phone to "tab").forEach { (size, chrome) ->
            runApp(size) {
                onNodeWithTag("$chrome-library").performClick()

                pressBack()
                onNodeWithTag("$chrome-home").assertIsSelected()
                assertEquals(0, exits)

                pressBack()
                assertEquals(1, exits)
            }
            stopKoin()
        }
    }

    @Test
    fun `a panel opens over its page, back closes only the panel and focus returns to its origin`() {
        listOf(Tv to "dodo-panel-side", Phone to "dodo-panel-sheet").forEach { (size, panel) ->
            runApp(size) {
                openPanel(if (size == Tv) "nav" else "tab")
                onNodeWithTag(panel).assertExists()
                onNodeWithTag("gallery-list").assertExists()
                waitUntilFocused("gallery-panel-push")

                pressBack()
                onNodeWithTag(panel).assertDoesNotExist()
                waitUntilFocused("gallery-open-panel")
                assertEquals(0, exits)
            }
            stopKoin()
        }
    }

    @Test
    fun `back from a page opened by a panel returns to the panel, then to the button that opened it`() =
        runApp(Tv) {
            openPanel("nav")
            onNodeWithTag("gallery-panel-push").performClick()
            waitUntilFocused("gallery-pushed-back")

            pressBack()
            onNodeWithTag("dodo-panel-side").assertExists()
            waitUntilFocused("gallery-panel-push")

            pressBack()
            onNodeWithTag("dodo-panel-side").assertDoesNotExist()
            waitUntilFocused("gallery-open-panel")
        }

    @Test
    fun `the selected tab and the open pages survive process death`() {
        startApp(AppChannel.Dev)
        runSkikoComposeUiTest(Phone) {
            var registry by mutableStateOf<SaveableStateRegistry?>(SaveableStateRegistry(null) { true })
            setContent {
                registry?.let { current ->
                    CompositionLocalProvider(
                        LocalNavigationEventDispatcherOwner provides backOwner,
                        LocalSaveableStateRegistry provides current,
                    ) { App() }
                }
            }
            onNodeWithTag("tab-gallery").performClick()
            onNodeWithTag("gallery-list").performScrollToNode(hasTestTag("gallery-section-transitions"))
            press("gallery-open-pushed")
            waitForIdle()

            // A new registry with the saved values starts the app from scratch, as Android does after process death.
            val saved = runOnIdle { registry?.performSave() }
            registry = null
            waitForIdle()
            registry = SaveableStateRegistry(saved) { true }
            waitForIdle()
            onNodeWithTag("gallery-pushed-back").assertExists()

            pressBack()
            onNodeWithTag("tab-gallery").assertIsSelected()
        }
    }

    @Test
    fun `undo takes focus after a card is removed, and the end of the toast gives it back to the neighbour`() =
        runApp(Tv) {
            removeContinueCard()
            waitUntilFocused("dodo-toast-action")
            mainClock.advanceTimeBy(10_000)
            onNodeWithTag("dodo-toast").assertDoesNotExist()
            waitUntilFocused("gallery-continue-2")
        }

    @Test
    fun `undo brings the card back with its focus`() =
        runApp(Tv) {
            removeContinueCard()
            waitUntilFocused("dodo-toast-action")
            onNodeWithTag("dodo-toast-action").performClick()
            waitUntilFocused("gallery-continue-1")
        }

    @Test
    fun `undo by touch shows the first card again`() =
        runApp(Phone) {
            onNodeWithTag("tab-gallery").performClick()
            onNodeWithTag("gallery-list").performScrollToNode(hasTestTag("gallery-section-cards"))
            onNodeWithTag("gallery-continue-0").performScrollTo()
            onNode(hasAnyAncestor(hasTestTag("gallery-continue-0")) and hasRequestFocusAction())
                .performSemanticsAction(SemanticsActions.OnLongClick)
            waitForIdle()
            onNodeWithText(getString(Res.string.gallery_menu_destructive)).performSemanticsAction(SemanticsActions.OnClick)
            waitForIdle()
            onNodeWithTag("gallery-continue-0").assertDoesNotExist()

            onNodeWithTag("dodo-toast-action").performClick()
            waitForIdle()
            onNodeWithTag("gallery-continue-0").assertIsDisplayed()
        }

    @Test
    fun `undo brings the card back, and leaving the toast by D-pad returns to the page`() =
        runApp(Tv) {
            removeContinueCard()
            waitUntilFocused("dodo-toast-action")
            runOnIdle { focusManager.moveFocus(FocusDirection.Down) }
            waitUntilFocused("gallery-continue-2")

            onNodeWithTag("dodo-toast-action").performClick()
            waitForIdle()
            onNodeWithTag("gallery-continue-1").assertExists()
        }

    @Test
    fun `going offline is said once, a short drop is not`() =
        runApp(Phone) {
            online.value = false
            mainClock.advanceTimeBy(1_000)
            online.value = true
            mainClock.advanceTimeBy(3_000)
            onNodeWithTag("dodo-toast").assertDoesNotExist()

            online.value = false
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("dodo-toast")).fetchSemanticsNodes().isNotEmpty() }
        }

    @Test
    fun `the chosen theme is there on the next start`() {
        runApp(Tv) {
            onNodeWithTag("nav-gallery").performClick()
            onNodeWithTag("gallery-preset-sapphire").performClick()
            waitForIdle()
            onNodeWithTag("gallery-preset-sapphire").assertIsSelected()
        }
        stopKoin()
        runApp(Tv) {
            onNodeWithTag("nav-gallery").performClick()
            onNodeWithTag("gallery-preset-sapphire").assertIsSelected()
        }
    }

    @Test
    fun `damaged settings do not keep the app from starting, and it says so`() {
        FileSystem.SYSTEM.createDirectories(directory)
        FileSystem.SYSTEM.write(startFile) { writeUtf8("{") }
        runApp(Phone) {
            onNodeWithTag("tab-home").assertIsSelected()
            onNodeWithTag("dodo-toast").assertExists()
        }
    }

    private suspend fun ComposeUiTest.removeContinueCard() {
        onNodeWithTag("nav-gallery").performClick()
        onNodeWithTag("gallery-list").performScrollToNode(hasTestTag("gallery-section-cards"))
        useRemote()
        // The tag is on the whole card, focus and actions are on its artwork.
        val card = onNode(hasAnyAncestor(hasTestTag("gallery-continue-1")) and hasRequestFocusAction())
        card.requestFocus()
        card.performSemanticsAction(SemanticsActions.OnLongClick)
        waitForIdle()
        onNodeWithText(getString(Res.string.gallery_menu_destructive)).performSemanticsAction(SemanticsActions.OnClick)
    }

    private companion object {
        val GallerySections =
            listOf(
                "theme",
                "colors",
                "typography",
                "spacing",
                "buttons",
                "selection",
                "settings",
                "fields",
                "media-rows",
                "lists",
                "cards",
                "feedback",
                "states",
                "overlays",
                "chrome",
                "backdrop",
                "transitions",
            )
    }

    @Test
    fun `damaged saved data is reported once and the app starts`() {
        val file = directory / "user.db"
        FileSystem.SYSTEM.createDirectories(directory)
        FileSystem.SYSTEM.write(file) { writeUtf8("no database ".repeat(100)) }
        val message = hasText("Your saved data was damaged", substring = true)
        runApp(Tv) {
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(message).fetchSemanticsNodes().isNotEmpty() }
            onNodeWithTag("nav-home").assertExists()
        }
        stopKoin()
        runApp(Tv) {
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { runBlocking { userStore?.startedAnew() } == false }
            waitForIdle()
            onAllNodes(message).assertCountEquals(0)
        }
    }
}
