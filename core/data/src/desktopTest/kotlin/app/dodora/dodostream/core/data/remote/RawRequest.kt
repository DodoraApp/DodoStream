package app.dodora.dodostream.core.data.remote

import java.net.Socket
import java.net.URI

internal const val HERE = "127.0.0.1"

/** Written by hand, because a client would not let the test choose the host. */
internal fun ask(
    url: String,
    host: String = URI(url).authority,
    line: String = "GET /",
    headers: String = "",
    body: String = "",
): String =
    Socket(HERE, URI(url).port).use { socket ->
        socket.getOutputStream().write(
            "$line HTTP/1.1\r\nHost: $host\r\nContent-Length: ${body.length}\r\n${headers}Connection: close\r\n\r\n$body"
                .encodeToByteArray(),
        )
        socket.getInputStream().readBytes().decodeToString()
    }
