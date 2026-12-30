package app.dodora.dodostream.shared.artwork

import coil3.annotation.InternalCoilApi
import coil3.decode.Decoder
import coil3.util.DecoderServiceLoaderTarget
import java.util.concurrent.atomic.AtomicInteger

/**
 * Stands in for a library that registers itself with Coil, such as the one that animates GIFs on Android. It is named in
 * `META-INF/services` of these tests, and only counts how often it is asked.
 */
@OptIn(InternalCoilApi::class)
class SelfRegisteringDecoder : DecoderServiceLoaderTarget {
    override fun factory() =
        Decoder.Factory { _, _, _ ->
            asked.incrementAndGet()
            null
        }

    companion object {
        val asked = AtomicInteger()
    }
}
