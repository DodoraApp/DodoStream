package app.dodora.dodostream

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import app.dodora.dodostream.core.data.addons.AddonLinks
import app.dodora.dodostream.core.data.legacy.LegacyTakeover
import app.dodora.dodostream.core.data.legacy.Takeover
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.shared.App
import app.dodora.dodostream.shared.launcher.LauncherLinks
import org.koin.core.context.GlobalContext

/** Single activity for phone, tablet, and TV (`LAUNCHER` and `LEANBACK_LAUNCHER`). */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // The app is always dark, so system bar icons are always light.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val app = application as DodoApplication
        app.platformUi.attach(this)
        // A window that comes back brings its old link along.
        if (savedInstanceState == null) openLink(intent)
        val profiles = GlobalContext.get().get<ProfileStore>()
        val takeover = GlobalContext.get().get<LegacyTakeover>().state
        holdFirstFrameUntil {
            when (takeover.value) {
                Takeover.Checking -> false
                Takeover.Failed, is Takeover.Taken -> true
                Takeover.Over -> app.startSettings.settings.value != null && profiles.profiles.value != null
            }
        }
        // Lets agent-device find controls by their test tag.
        setContent { App(Modifier.semantics { testTagsAsResourceId = true }) }
    }

    override fun onStart() {
        super.onStart()
        // Power saving and the system's animations may have changed while the app was away.
        (application as DodoApplication).posterAnimation.refresh()
    }

    override fun onStop() {
        super.onStop()
        // Nobody sees the home screen while the app is open, so its rows are written now.
        LauncherWorker.write(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openLink(intent)
    }

    private fun openLink(intent: Intent) {
        // The list of recent apps starts the app with the last link once more.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val card = cardLink(intent)
        if (card != null) {
            GlobalContext.get().get<LauncherLinks>().open(card)
        } else {
            intent.dataString?.let(GlobalContext.get().get<AddonLinks>()::open)
        }
    }

    /** Keeps the system's start screen until [ready], so the app never draws the wrong theme or page first. */
    private fun holdFirstFrameUntil(ready: () -> Boolean) {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (ready()) content.viewTreeObserver.removeOnPreDrawListener(this)
                    return ready()
                }
            },
        )
    }

    override fun onDestroy() {
        (application as DodoApplication).platformUi.detach(this)
        super.onDestroy()
    }
}
