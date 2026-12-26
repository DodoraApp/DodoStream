package app.dodora.dodostream.buildlogic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DodoVersionTest {
    @Test
    fun `versionCode packs major minor and patch`() {
        assertEquals(DodoVersion("0.12.3", 12_003), DodoVersion.parse("0.12.3"))
        assertEquals(1_000_000, DodoVersion.parse("1.0.0").code)
        assertEquals(2_999_999, DodoVersion.parse("2.999.999").code)
    }

    @Test
    fun `versionCode increases across minor and major boundaries`() {
        val ordered = listOf("0.12.3", "0.12.10", "0.13.0", "0.999.999", "1.0.0").map { DodoVersion.parse(it).code }
        assertEquals(ordered.sorted(), ordered)
    }

    @Test
    fun `minor or patch of 1000 fails`() {
        assertFailsWith<IllegalArgumentException> { DodoVersion.parse("0.1000.0") }
        assertFailsWith<IllegalArgumentException> { DodoVersion.parse("0.1.1000") }
    }

    @Test
    fun `versionCode above the Google Play maximum fails`() {
        assertEquals(2_100_000_000, DodoVersion.parse("2100.0.0").code)
        assertFailsWith<IllegalArgumentException> { DodoVersion.parse("2100.0.1") }
    }

    @Test
    fun `non core versions fail`() {
        listOf("1.2", "1.2.3-beta.1", "1.2.3+build", "01.2.3", "v1.2.3", "").forEach { version ->
            assertFailsWith<IllegalArgumentException>(version) { DodoVersion.parse(version) }
        }
    }
}
