package app.dodora.dodostream.buildlogic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ServiceClientIdTest {
    @Test
    fun `a value is read by its name, and an empty or missing one is none`() {
        val env = "# IDs\nSIMKL_CLIENT_ID=abc \nTRAKT_CLIENT_ID=\n"
        assertEquals("abc", envValue(env, "SIMKL_CLIENT_ID"))
        assertNull(envValue(env, "TRAKT_CLIENT_ID"))
        assertNull(envValue(env, "OTHER"))
    }
}
