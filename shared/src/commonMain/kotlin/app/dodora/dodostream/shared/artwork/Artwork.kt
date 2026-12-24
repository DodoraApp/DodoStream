package app.dodora.dodostream.shared.artwork

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.Uri
import coil3.annotation.ExperimentalCoilApi
import coil3.disk.DiskCache
import coil3.fetch.Fetcher
import coil3.key.Keyer
import coil3.network.CacheStrategy
import coil3.network.ConcurrentRequestStrategy
import coil3.network.ConnectivityChecker
import coil3.network.NetworkFetcher
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.network.ktor3.asNetworkClient
import io.ktor.client.HttpClient
import okio.Path

private const val LIBRARY = "library+"

// Start values.
private const val CATALOG_BYTES = 250_000_000L
private const val LIBRARY_BYTES = 100_000_000L

/**
 * The address for a picture of a title in the library, such as a cover in Continue Watching. It is kept apart from the
 * pictures of catalogs, so browsing never displaces it.
 */
fun libraryArtwork(url: String): String = if (url.startsWith("http")) LIBRARY + url else url

/** Loads every picture of the app and keeps them below [directory], which may be deleted at any time. */
@OptIn(ExperimentalCoilApi::class)
fun createImageLoader(
    context: PlatformContext,
    httpClient: HttpClient,
    directory: Path,
): ImageLoader {
    val library = lazy { diskCache(directory / "library", LIBRARY_BYTES) }
    return ImageLoader
        .Builder(context)
        .components {
            // A picture shown in both places is in memory only once.
            add(Keyer<Uri> { data, _ -> data.libraryUrl() })
            add(libraryFetcherFactory(httpClient, library))
            add(KtorNetworkFetcherFactory(httpClient))
        }.diskCache { diskCache(directory / "catalog", CATALOG_BYTES) }
        .build()
}

private fun diskCache(
    directory: Path,
    bytes: Long,
) = DiskCache
    .Builder()
    .directory(directory)
    .maxSizeBytes(bytes)
    .build()

@OptIn(ExperimentalCoilApi::class)
private fun libraryFetcherFactory(
    httpClient: HttpClient,
    cache: Lazy<DiskCache>,
) = Fetcher.Factory<Uri> { data, options, _ ->
    data.libraryUrl()?.let { url ->
        NetworkFetcher(
            url = url,
            options = options,
            networkClient = lazy { httpClient.asNetworkClient() },
            diskCache = cache,
            cacheStrategy = lazy { CacheStrategy.DEFAULT },
            connectivityChecker = lazy { ConnectivityChecker(options.context) },
            concurrentRequestStrategy = lazy { ConcurrentRequestStrategy.UNCOORDINATED },
        )
    }
}

private fun Uri.libraryUrl(): String? = toString().takeIf { it.startsWith(LIBRARY) }?.removePrefix(LIBRARY)
