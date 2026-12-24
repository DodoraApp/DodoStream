package app.dodora.dodostream.shared

import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okio.ByteString.Companion.toByteString

/** GitHub with one release of the app. */
class ScriptedReleases {
    var version = "0.2.0"

    /** What the download gets instead of the right file. */
    var file: AddonReply? = null
    private val app = ByteArray(300_000) { it.toByte() }

    val host =
        ScriptedAddon("github", buildJsonObject { put("id", "github") }) { call ->
            if (call.path == "/releases") AddonReply.Json(releases()) else file ?: AddonReply.File(app)
        }

    private fun releases(): String {
        val name = "DodoStream-$version-universal.apk"
        val digest = app.toByteString().sha256().hex()
        return """[{"tag_name":"v$version","html_url":"$PAGE","assets":[{"name":"$name","size":${app.size},""" +
            """"digest":"sha256:$digest","browser_download_url":"https://github.test/$name"}]}]"""
    }

    companion object {
        const val URL = "https://github.test/releases"
        const val PAGE = "https://github.test/next"
    }
}
