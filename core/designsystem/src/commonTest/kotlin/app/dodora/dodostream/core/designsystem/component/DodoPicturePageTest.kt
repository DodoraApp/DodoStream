package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import app.dodora.dodostream.core.designsystem.setDodoContent
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DodoPicturePageTest {
    private val plain = DodoStageTitle(id = "ferry", name = "Ferry", description = "A ferry leaves at night.")
    private val pictured = plain.copy(backdropUrl = "https://artwork.test/ferry.webp")

    private class Mode(
        override val inputMode: InputMode,
    ) : InputModeManager {
        override fun requestInputMode(inputMode: InputMode) = false
    }

    private fun onPage(
        title: DodoStageTitle,
        input: InputMode,
        block: ComposeUiTest.() -> Unit,
    ) = runComposeUiTest {
        setDodoContent {
            CompositionLocalProvider(LocalInputModeManager provides Mode(input)) {
                val list = rememberLazyListState()
                DodoPicturePage(title, list, onBack = {}, tag = "page") { head ->
                    LazyColumn(state = list) { item { head(Modifier) } }
                }
            }
        }
        block()
    }

    @Test
    fun `without a background the head is a top bar and the description`() =
        onPage(plain, InputMode.Touch) {
            onNodeWithText("Ferry").assertExists()
            onNodeWithTag("page-description").assertExists()
            onNodeWithTag("page-background").assertDoesNotExist()
            onNodeWithTag("title-back").assertDoesNotExist()
        }

    @Test
    fun `with a background the way back over the picture is only for touch`() {
        onPage(pictured, InputMode.Touch) {
            onNodeWithTag("page-background").assertExists()
            onNodeWithTag("page-title").assertExists()
            onNodeWithTag("title-back").assertExists()
        }
        onPage(pictured, InputMode.Keyboard) {
            onNodeWithTag("page-background").assertExists()
            onNodeWithTag("title-back").assertDoesNotExist()
        }
    }
}
