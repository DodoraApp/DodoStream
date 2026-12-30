package app.dodora.dodostream.core.model

/** What a `stremio` link asks for. Never logged: it may hold a personal key, or say what somebody watches. */
sealed interface AppLink {
    /** The "Install" of the website of an add-on. */
    data class Install(
        val address: String,
    ) : AppLink

    /** The page of a title, at the episode [videoId] if it names one. */
    data class Detail(
        val type: String,
        val id: String,
        val videoId: String? = null,
    ) : AppLink

    data class Search(
        val text: String,
    ) : AppLink
}

/**
 * The meaning of [link], or null for any other one. Links to a page come from anywhere, so they are read strictly; an
 * install link is taken as [isInstallLink] says, and asks before anything happens.
 */
fun appLink(link: String): AppLink? = if (isInstallLink(link)) AppLink.Install(link) else pageLink(link)

private fun pageLink(link: String): AppLink? {
    val isReadable = link.length <= MOST_LINK && link.none { it.isWhitespace() || it.isISOControl() }
    // Three slashes: these links have no host.
    if (!isReadable || !link.startsWith(PAGE, ignoreCase = true)) return null
    val rest = link.substring(PAGE.length)
    return when {
        '#' in rest -> null
        rest.startsWith(DETAIL) -> detailLink(rest.removePrefix(DETAIL))
        rest.startsWith(SEARCH) -> searchLink(rest.removePrefix(SEARCH))
        else -> null
    }
}

private fun detailLink(path: String): AppLink? {
    val parts = path.split('/')
    if ('?' in path || parts.size !in 2..3) return null
    val type = segment(parts[0], MOST_TYPE)?.takeIf { '/' !in it }
    val id = segment(parts[1], MOST_ID)
    val videoId = parts.getOrNull(2)?.let { segment(it, MOST_ID) ?: return null }
    return if (type == null || id == null) null else AppLink.Detail(type, id, videoId)
}

private fun searchLink(text: String): AppLink? = if ('&' in text) null else part(text, MOST_SEARCH)?.let(AppLink::Search)

/** A part of a path. "." and ".." would lead elsewhere in the address of a request. */
private fun segment(
    encoded: String,
    most: Int,
): String? = part(encoded, most)?.takeIf { it != "." && it != ".." }

private fun part(
    encoded: String,
    most: Int,
): String? = percentDecoded(encoded)?.takeIf { it.isNotBlank() && it.length <= most && it.none(Char::isISOControl) }

/** Takes off one layer of percent encoding, or null where an escape is broken or the bytes are no UTF-8. */
private fun percentDecoded(encoded: String): String? {
    val pieces = encoded.split('%')
    var bytes = pieces.first().encodeToByteArray()
    for (piece in pieces.drop(1)) {
        val digits = piece.take(2)
        if (digits.length < 2 || !digits.all { it in HEX }) return null
        bytes += digits.toInt(16).toByte()
        bytes += piece.drop(2).encodeToByteArray()
    }
    return try {
        bytes.decodeToString(throwOnInvalidSequence = true)
    } catch (_: CharacterCodingException) {
        null
    }
}

private const val PAGE = "stremio:///"
private const val DETAIL = "detail/"
private const val SEARCH = "search?search="
private const val HEX = "0123456789abcdefABCDEF"

// Start values. Longest first: the whole link, an ID of a title or video, a text to search for, a type.
private const val MOST_LINK = 2_048
private const val MOST_ID = 512
private const val MOST_SEARCH = 200
private const val MOST_TYPE = 64
