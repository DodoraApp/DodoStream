package app.dodora.dodostream.core.data.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A newer version of the app. */
data class AppUpdate(
    val version: AppVersion,
    /** The page of the release, for whoever has to install it by hand. */
    val page: String,
    val file: String,
    val url: String,
    val bytes: Long,
    val sha256: String,
)

/** A release as the API of GitHub describes it. */
@Serializable
internal data class GithubRelease(
    @SerialName("tag_name") val tag: String,
    @SerialName("html_url") val page: String,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GithubAsset> = emptyList(),
)

@Serializable
internal data class GithubAsset(
    val name: String,
    val size: Long,
    /** `sha256:` and the checksum. GitHub counts it itself. */
    val digest: String? = null,
    @SerialName("browser_download_url") val url: String,
)

/**
 * The newest release above [current]. One file runs on every device, and its name tells our releases from those of the RN
 * app in the same repository. A file without a checksum does not count, because nobody could check the download.
 * Prereleases are for whoever has a version below 1.0, because those are all betas.
 */
internal fun List<GithubRelease>.updateFor(current: AppVersion): AppUpdate? =
    filter { !it.draft && (!it.prerelease || current.major == 0) }
        .mapNotNull { release -> release.version()?.let { it to release } }
        .filter { (version, _) -> version > current }
        // Of two releases of one version the later one is first in the list, and stays first.
        .sortedByDescending { (version, _) -> version }
        .firstNotNullOfOrNull { (version, release) -> release.update(version) }

private fun GithubRelease.version(): AppVersion? = AppVersion.parse(tag.removePrefix("v"))

private fun GithubRelease.update(version: AppVersion): AppUpdate? {
    val asset = assets.find { it.name == "DodoStream-$version-universal.apk" } ?: return null
    val sha256 = asset.digest?.takeIf { it.startsWith(SHA256) }?.removePrefix(SHA256) ?: return null
    return AppUpdate(version, page, asset.name, asset.url, asset.size, sha256)
}

private const val SHA256 = "sha256:"
