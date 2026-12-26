package app.dodora.dodostream.core.model.streams

import app.dodora.dodostream.core.model.Stream

/**
 * Peer-to-peer: a torrent, a magnet link or a torrent file. DodoStream contains no BitTorrent and never requests,
 * plays, downloads or opens one; this recognises them only to refuse them. Streams an add-on serves over http(s) are
 * ordinary streams, whatever their origin.
 */
val Stream.isPeerToPeer: Boolean
    get() = !infoHash.isNullOrBlank() || isPeerToPeerAddress(url) || isPeerToPeerAddress(externalUrl)

/** A magnet link or the address of a torrent file. */
fun isPeerToPeerAddress(address: String?): Boolean {
    val value = address?.trim().orEmpty()
    if (value.isEmpty()) return false
    return value.startsWith("magnet:", ignoreCase = true) ||
        value.substringBefore('#').substringBefore('?').endsWith(".torrent", ignoreCase = true)
}
