package app.dodora.dodostream

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import javax.crypto.KeyGenerator

/** With a key of the JVM; the key store of Android exists only on a device. */
class KeystoreBoxTest {
    private fun box(): KeystoreBox {
        val key = KeyGenerator.getInstance("AES").generateKey()
        return KeystoreBox { key }
    }

    @Test
    fun `only the same key opens it, and it never looks the same twice`() {
        val box = box()
        val content = "a sign-in".encodeToByteArray()
        val sealed = box.seal(content)
        assertArrayEquals(content, box.open(sealed))
        assertFalse(sealed.contentEquals(box.seal(content)))
        assertNull(box().open(sealed))
    }

    @Test
    fun `damage is noticed`() {
        val box = box()
        val sealed = box.seal(ByteArray(40))
        assertNull(box.open(sealed.copyOf(sealed.size - 1)))
        assertNull(box.open(sealed.also { it[20] = (it[20] + 1).toByte() }))
        assertNull(box.open(ByteArray(0)))
    }
}
