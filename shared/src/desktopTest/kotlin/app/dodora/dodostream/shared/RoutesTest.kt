package app.dodora.dodostream.shared

import androidx.navigation3.runtime.NavKey
import app.dodora.dodostream.shared.navigation.RouteStateConfiguration
import app.dodora.dodostream.shared.navigation.TabsRoute
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.serializer
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
