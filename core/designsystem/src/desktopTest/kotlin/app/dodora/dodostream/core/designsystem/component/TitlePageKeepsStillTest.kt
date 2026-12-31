package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** What arrives late or scrolls by must not push the rest of a title page around. */
@OptIn(ExperimentalTestApi::class)
class TitlePageKeepsStillTest {
    private var title by mutableStateOf(DodoStageTitle(id = "ferry", name = "Ferry", isComplete = false))
    private val complete = title.copy(facts = listOf("2024", "1 h 41 min"), description = "A ferry leaves at night.", isComplete = true)

    private fun onPage(
        window: DpSize,
        block: ComposeUiTest.() -> Unit,
    ) = runComposeUiTest {
        setContent {
            DodoTheme {
                Column(Modifier.size(window)) {
                    DodoTitlePage(
                        title = title,
                        onBack = {},
                        mainAction = { DodoButton("Play", onClick = {}, modifier = it.testTag("play")) },
                        moreActions = {},
                    ) {}
                }
            }
        }
        block()
    }

    @Test
    fun `the main action stays where it is when the details arrive`() =
        listOf(DpSize(400.dp, 800.dp), DpSize(960.dp, 540.dp)).forEach { window ->
            title = DodoStageTitle(id = "ferry", name = "Ferry", isComplete = false)
            onPage(window) {
                val before = onNodeWithTag("play").getUnclippedBoundsInRoot()
                onNodeWithText("Ferry").assertDoesNotExist()
                title = complete
                waitForIdle()
                onNodeWithText("A ferry leaves at night.").assertExists()
                assertEquals(before, onNodeWithTag("play").getUnclippedBoundsInRoot(), "$window")
            }
        }

    @Test
    fun `the name waits for a logo only for a while`() =
        onPage(DpSize(400.dp, 800.dp)) {
            mainClock.advanceTimeBy(1_000)
            onNodeWithText("Ferry").assertDoesNotExist()
            mainClock.advanceTimeBy(1_500)
            onNodeWithText("Ferry").assertExists()
        }

    @Test
    fun `a window lower than the text rises still has the main action`() =
        runSkikoComposeUiTest(Size(250f, 140f)) {
            setContent {
                DodoTheme {
                    DodoTitlePage(
                        title = complete,
                        onBack = {},
                        mainAction = { DodoButton("Play", onClick = {}, modifier = it.testTag("play")) },
                        moreActions = {},
                    ) {}
                }
            }
            onNodeWithTag("play").assertExists()
        }

    @Test
    fun `the people take the same height whatever their names are`() =
        runComposeUiTest {
            setContent {
                DodoTheme {
                    Column {
                        DodoPeopleRail("Cast", listOf(DodoPerson("Bo", "Cook")), {}, Modifier.testTag("short"))
                        DodoPeopleRail(
                            "Cast",
                            listOf(DodoPerson("Maximiliana Featherstone", "Cook"), DodoPerson("Bo")),
                            {},
                            Modifier.testTag("long"),
                        )
                    }
                }
            }
            val heights = listOf("short", "long").map { onNodeWithTag(it).getUnclippedBoundsInRoot().let { box -> box.bottom - box.top } }
            assertEquals(heights.first(), heights.last())
        }
}
