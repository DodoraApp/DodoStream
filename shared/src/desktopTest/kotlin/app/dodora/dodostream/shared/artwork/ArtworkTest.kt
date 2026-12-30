package app.dodora.dodostream.shared.artwork

import app.dodora.dodostream.core.data.network.createDodoHttpClient
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private const val LARGEST = 8_000_000
private const val TOO_LARGE = LARGEST + 1

class ArtworkTest {
    private val directory = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dodo-artwork-${Random.nextLong()}"
    private var reachable = true
    private var requests = 0
    private val picture =
        ByteArrayOutputStream().also { ImageIO.write(BufferedImage(2, 3, BufferedImage.TYPE_INT_RGB), "png", it) }.toByteArray()
    private var body = picture
    private var isAnnounced = false
    private val cover = "https://main.test/poster/1.png"

    @AfterTest
    fun deleteFiles() = FileSystem.SYSTEM.deleteRecursively(directory)

    /** The app after a start: nothing is in memory. */
    private fun loader() =
        createImageLoader(
            PlatformContext.INSTANCE,
            createDodoHttpClient(
                MockEngine {
                    requests++
                    val headers = if (isAnnounced) headersOf(HttpHeaders.ContentLength, "${body.size}") else headersOf()
                    if (reachable) respond(ByteReadChannel(body), headers = headers) else respondError(HttpStatusCode.ServiceUnavailable)
                },
            ),
            directory,
        )

    private suspend fun ImageLoader.load(url: String) = execute(ImageRequest.Builder(PlatformContext.INSTANCE).data(url).build())

    @Test
    fun `covers of the library survive when the pictures of catalogs are gone`() =
        runBlocking {
            loader().run {
                assertIs<SuccessResult>(load(libraryArtwork(cover)))
                assertIs<SuccessResult>(load("https://main.test/poster/2.png"))
                shutdown()
            }
            FileSystem.SYSTEM.deleteRecursively(directory / "catalog")
            reachable = false

            val restarted = loader()
            assertIs<SuccessResult>(restarted.load(libraryArtwork(cover)))
            assertIs<ErrorResult>(restarted.load("https://main.test/poster/2.png"))
            restarted.shutdown()
        }

    @Test
    fun `a cover in memory serves both places`() =
        runBlocking {
            val loader = loader()
            assertIs<SuccessResult>(loader.load(cover))
            assertIs<SuccessResult>(loader.load(libraryArtwork(cover)))
            assertEquals(1, requests)
            loader.shutdown()
        }

    @Test
    fun `animated posters are kept apart from the pictures of catalogs`() =
        runBlocking {
            loader().run {
                assertIs<SuccessResult>(load(animatedArtwork(cover)))
                shutdown()
            }
            FileSystem.SYSTEM.deleteRecursively(directory / "catalog")
            reachable = false

            assertEquals(2, cachedFiles("animated").size)
            val restarted = loader()
            assertIs<SuccessResult>(restarted.load(animatedArtwork(cover)))
            restarted.shutdown()
        }

    @Test
    fun `an animated poster announced as larger than 8 MB is neither kept nor asked for again`() = assertTooLarge(announced = true)

    @Test
    fun `an animated poster that turns out larger than 8 MB is neither kept nor asked for again`() = assertTooLarge(announced = false)

    private fun assertTooLarge(announced: Boolean) =
        runBlocking {
            body = picture.copyOf(TOO_LARGE)
            isAnnounced = announced
            val loader = loader()
            assertIs<ErrorResult>(loader.load(animatedArtwork(cover)))
            assertEquals(emptyList(), cachedFiles("animated"))
            assertIs<ErrorResult>(loader.load(animatedArtwork(cover)))
            assertEquals(1, requests)
            loader.shutdown()
        }

    @Test
    fun `an animated poster of 8 MB without a length is shown`() =
        runBlocking {
            body = picture.copyOf(LARGEST)
            val loader = loader()
            assertIs<SuccessResult>(loader.load(animatedArtwork(cover)))
            loader.shutdown()
        }

    @Test
    fun `no library registers itself, so an ordinary GIF poster stays still`() =
        runBlocking {
            val before = SelfRegisteringDecoder.asked.get()
            body = ByteArrayOutputStream().also { ImageIO.write(BufferedImage(2, 3, BufferedImage.TYPE_INT_RGB), "gif", it) }.toByteArray()
            val loader = loader()
            assertIs<SuccessResult>(loader.load("https://main.test/poster/1.gif"))
            assertEquals(before, SelfRegisteringDecoder.asked.get())
            loader.shutdown()
        }

    private fun cachedFiles(cache: String) =
        FileSystem.SYSTEM
            .listOrNull(directory / cache)
            .orEmpty()
            .filterNot { it.name.startsWith("journal") }

    @Test
    fun `pictures inside the app keep their address`() = assertEquals("file:///a.png", libraryArtwork("file:///a.png"))
}
