package app.dodora.dodostream.shared

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.read
import androidx.savedstate.serialization.decodeFromSavedState
import androidx.savedstate.serialization.encodeToSavedState
import app.dodora.dodostream.shared.feature.catalog.CatalogSource
import app.dodora.dodostream.shared.navigation.CatalogRoute
import app.dodora.dodostream.shared.navigation.RouteStateConfiguration
import app.dodora.dodostream.shared.navigation.TabsRoute
import app.dodora.dodostream.shared.title.ShownTitle
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.serializer
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A route that is not registered breaks the app only when Android ends it in the background, so nobody would notice. */
class RoutesTest {
    @OptIn(ExperimentalSerializationApi::class)
    @Test
    fun `every route survives the end of the app`() {
        val directory = File(checkNotNull(TabsRoute::class.java.getResource("TabsRoute.class")).toURI()).parentFile
        val routes =
            directory
                .listFiles()
                .orEmpty()
                .filter { it.name.endsWith("Route.class") }
                .map { Class.forName("${TabsRoute::class.java.packageName}.${it.name.removeSuffix(".class")}") }
                .filter { NavKey::class.java.isAssignableFrom(it) }
        assertTrue(routes.size > 20)
        val missing =
            routes.filter {
                val name = serializer(it).descriptor.serialName
                RouteStateConfiguration.serializersModule.getPolymorphic(NavKey::class, name) == null
            }
        assertEquals(emptyList(), missing)
    }

    @Test
    fun `a catalog route comes back with each source`() {
        val title = ShownTitle(type = "movie", id = "i1", name = "Northern Sky", genres = listOf("Drama"))
        listOf(
            CatalogSource.Installed("1-movie-top"),
            CatalogSource.Part("test.collection", "movie", "first", "Drama"),
            CatalogSource.Part("test.collection", "movie", "first", null),
            CatalogSource.Fixed(listOf(title)),
        ).forEach {
            val route: NavKey = CatalogRoute("Winter Lights", it)
            assertEquals(route, decodeFromSavedState(routes, saved(route), RouteStateConfiguration))
        }
    }

    @Test
    fun `the saved route of a part holds no address`() {
        val route = CatalogRoute("Winter Lights", CatalogSource.Part("test.collection", "movie", "first", null))
        val saved = saved(route).read { contentDeepToString() }
        assertTrue("test.collection" in saved)
        assertFalse("://" in saved || "manifest" in saved)
    }

    private val routes = PolymorphicSerializer(NavKey::class)

    private fun saved(route: NavKey) = encodeToSavedState(routes, route, RouteStateConfiguration)
}
