package app.dodora.dodostream

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import app.dodora.dodostream.core.data.sync.SecretBox
import okio.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypts with a key that Android keeps for this installation of the app. [key] is replaced only in tests. */
internal class KeystoreBox(
    private val key: () -> SecretKey = ::deviceKey,
) : SecretBox {
    /** The initialization vector, which is new every time, and then the content. */
    override fun seal(content: ByteArray): ByteArray =
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
            cipher.iv + cipher.doFinal(content)
        } catch (error: GeneralSecurityException) {
            throw IOException("No key", error)
        } catch (error: ProviderException) {
            // How the key store of some devices says that it is out of order.
            throw IOException("No key", error)
        }

    override fun open(sealed: ByteArray): ByteArray? {
        if (sealed.size <= IV_BYTES) return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
            cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: ProviderException) {
            null
        }
    }
}

private fun deviceKey(): SecretKey {
    val store = KeyStore.getInstance(STORE).apply { load(null) }
    (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
    val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
    val spec =
        KeyGenParameterSpec
            .Builder(ALIAS, purposes)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
    return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).apply { init(spec) }.generateKey()
}

private const val STORE = "AndroidKeyStore"
private const val ALIAS = "accounts"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val IV_BYTES = 12
private const val TAG_BITS = 128
