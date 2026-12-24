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
import io.ktor.http.HttpStatusCode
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

class ArtworkTest {
    private val directory = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dodo-artwork-${Random.nextLong()}"
    private var reachable = true
    private var requests = 0
    private val picture =
        ByteArrayOutputStream().also { ImageIO.write(BufferedImage(2, 3, BufferedImage.TYPE_INT_RGB), "png", it) }.toByteArray()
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
                    if (reachable) respond(picture) else respondError(HttpStatusCode.ServiceUnavailable)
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
    fun `pictures inside the app keep their address`() = assertEquals("file:///a.png", libraryArtwork("file:///a.png"))
}
