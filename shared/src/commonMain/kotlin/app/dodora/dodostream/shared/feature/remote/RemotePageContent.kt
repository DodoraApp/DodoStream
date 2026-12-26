package app.dodora.dodostream.shared.feature.remote

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.dodora.dodostream.core.data.remote.RemoteContent
import app.dodora.dodostream.core.data.remote.RemotePhone
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_title
import app.dodora.dodostream.core.designsystem.resources.profiles_title
import app.dodora.dodostream.core.designsystem.resources.remote_connect
import app.dodora.dodostream.core.designsystem.resources.remote_enter_code
import app.dodora.dodostream.core.designsystem.resources.remote_language
import app.dodora.dodostream.core.designsystem.resources.remote_too_many
import app.dodora.dodostream.core.designsystem.resources.remote_unreachable
import app.dodora.dodostream.core.designsystem.resources.remote_wrong_code
import app.dodora.dodostream.core.designsystem.theme.DodoThemePresets
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.profile.Profiles
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Puzzle
import com.composables.icons.lucide.Smartphone
import com.composables.icons.lucide.Users
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.getString

/** The page for the phone, with the texts, the fonts and the colors of the app. */
internal class RemotePageContent(
    private val profiles: Flow<Profiles?>,
    private val name: RemoteName,
    private val addons: RemoteAddons,
    private val profilePages: RemoteProfiles,
) : RemoteContent {
    private enum class Section {
        AddOns,
        Profiles,
    }

    private var section = Section.Profiles

    override suspend fun file(name: String): ByteArray? =
        when (name) {
            in PAGE -> Res.readBytes("files/remote/$name")
            in FONTS -> Res.readBytes("font/$name")
            "start.json" -> start().encodeToByteArray()
            "theme.css" -> theme().encodeToByteArray()
            else -> null
        }

    override suspend fun screen(): String {
        val model =
            when {
                name.isAsked() -> {
                    section = Section.Profiles
                    profilePages.reset()
                    name.screen()
                }

                section == Section.AddOns -> {
                    addons.screen()
                }

                else -> {
                    profilePages.screen()
                }
            }
        val tabs = if (name.isAsked()) emptyList() else tabs()
        return DodoJson.encodeToString(RemoteScreen.serializer(), model.copy(tabs = tabs))
    }

    override suspend fun act(
        action: List<String>,
        value: String,
    ): String? {
        val reply =
            when {
                action.firstOrNull() == TAB -> {
                    if (name.isAsked()) return null
                    val next =
                        when (action.getOrNull(1)) {
                            ADDONS -> Section.AddOns
                            PROFILES -> Section.Profiles
                            else -> return null
                        }
                    section = next
                    profilePages.reset()
                    RemoteReply()
                }

                name.isAsked() -> {
                    name.act(action, value)
                }

                section == Section.AddOns -> {
                    addons.act(action, value)
                }

                else -> {
                    profilePages.act(action, value)
                }
            }
        return reply?.let { DodoJson.encodeToString(RemoteReply.serializer(), it) }
    }

    override fun onPhone(phone: RemotePhone) {
        if (phone != RemotePhone.Connected) {
            section = Section.Profiles
            profilePages.reset()
        }
    }

    private suspend fun tabs() =
        listOf(
            RemoteTab(
                label = getString(Res.string.profiles_title),
                icon = Lucide.Users.svgPath(),
                action = "$TAB/$PROFILES",
                isSelected = section == Section.Profiles,
            ),
            RemoteTab(
                label = getString(Res.string.addons_title),
                icon = Lucide.Puzzle.svgPath(),
                action = "$TAB/$ADDONS",
                isSelected = section == Section.AddOns,
            ),
        )

    private suspend fun start(): String =
        DodoJson.encodeToString(
            RemoteStart.serializer(),
            RemoteStart(getString(Res.string.remote_language), Lucide.Smartphone.svgPath(), TEXTS.mapValues { getString(it.value) }),
        )

    private suspend fun theme(): String {
        val id =
            profiles
                .first()
                ?.face
                ?.theme ?: DodoThemePresets.DEFAULT_ID
        val colors =
            with(DodoThemePresets.byId(id).colors) {
                mapOf(
                    "background" to background,
                    "on-background" to onBackground,
                    "on-surface" to onSurface,
                    "on-surface-variant" to onSurfaceVariant,
                    "surface-container" to surfaceContainer,
                    "surface-container-high" to surfaceContainerHigh,
                    "surface-container-highest" to surfaceContainerHighest,
                    "primary" to primary,
                    "on-primary" to onPrimary,
                    "primary-container" to primaryContainer,
                    "on-primary-container" to onPrimaryContainer,
                    "outline" to outline,
                    "error" to error,
                )
            }
        return colors.entries.joinToString("", ":root{color-scheme:dark;", "}") { (name, color) -> "--$name:${color.css()};" }
    }

    private companion object {
        const val TAB = "tab"
        const val ADDONS = "addons"
        const val PROFILES = "profiles"
        val PAGE = setOf("index.html", "page.css", "page.js")
        val FONTS = setOf("outfit_semibold.ttf", "poppins_regular.ttf")
        val TEXTS =
            mapOf(
                "enter" to Res.string.remote_enter_code,
                "connect" to Res.string.remote_connect,
                "unreachable" to Res.string.remote_unreachable,
                "403" to Res.string.remote_wrong_code,
                "429" to Res.string.remote_too_many,
            )
    }
}

internal fun Color.css() = "#" + (toArgb() and 0xFFFFFF).toString(16).padStart(6, '0')
