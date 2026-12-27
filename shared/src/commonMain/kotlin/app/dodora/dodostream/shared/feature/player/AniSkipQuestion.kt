package app.dodora.dodostream.shared.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoPanel
import app.dodora.dodostream.core.designsystem.component.DodoPanelContent
import app.dodora.dodostream.core.designsystem.component.DodoPanelState
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.aniskip_question
import app.dodora.dodostream.core.designsystem.resources.aniskip_question_about
import app.dodora.dodostream.core.designsystem.resources.aniskip_question_no
import app.dodora.dodostream.core.designsystem.resources.aniskip_question_yes
import app.dodora.dodostream.core.designsystem.resources.settings_playback_aniskip_about
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Asks once whether AniSkip may be asked, and says who then learns what. Closing the question is a no: whoever wants it
 * later finds the switch in the settings.
 */
@Composable
internal fun AniSkipQuestion(onDecide: (isWanted: Boolean) -> Unit) {
    val panel = remember { DodoPanelState() }
    val scope = rememberCoroutineScope()
    val close: (Boolean) -> Unit = { isWanted ->
        scope.launch {
            panel.hide()
            onDecide(isWanted)
        }
    }
    DodoPanel(onDismissRequest = { close(false) }, state = panel, modifier = Modifier.testTag("aniskip-question")) {
        DodoScreenFocus {
            DodoPanelContent(
                title = stringResource(Res.string.aniskip_question),
                text =
                    stringResource(Res.string.aniskip_question_about) + "\n" +
                        stringResource(Res.string.settings_playback_aniskip_about),
            ) {
                DodoButton(
                    text = stringResource(Res.string.aniskip_question_yes),
                    onClick = { close(true) },
                    modifier = Modifier.screenFocus("yes", initial = true).testTag("aniskip-yes"),
                )
                DodoButton(
                    text = stringResource(Res.string.aniskip_question_no),
                    onClick = { close(false) },
                    variant = DodoButtonVariant.Secondary,
                    modifier = Modifier.screenFocus("no").testTag("aniskip-no"),
                )
            }
        }
    }
}
