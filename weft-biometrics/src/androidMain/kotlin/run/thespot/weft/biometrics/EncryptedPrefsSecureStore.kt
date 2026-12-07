package run.thespot.weft.biometrics

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.UnrecoverableKeyException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * An encrypted key-value store over a private `SharedPreferences` file.
 *
 * Each value is AES-256-GCM ciphertext with a fresh 96-bit IV, and the key lives in the Android
 * Keystore as a non-exportable `weft-biometrics:<store>` alias, hardware-backed where the device
 * provides a TEE. The key is not user-authentication bound in this version: the store protects
 * values at rest behind the device's file-based encryption and the Keystore, and a prompt proves the
 * user is present. Binding an item to a prompt's `CryptoObject` is a later milestone, described in
 * `docs/architecture/biometrics.md`.
 *
 * This class uses no `androidx.security` dependency: `EncryptedSharedPreferences` was deprecated
 * and its Tink dependency would come with an alpha release, while the Keystore envelope here is the
 * same primitive and stays inspectable.
 */
public class EncryptedPrefsSecureStore(
    context: Context,
    override val name: String = DEFAULT_STORE_NAME,
) : SecureStore {
    private val appContext: Context = context.applicationContext
    private val preferences = appContext.getSharedPreferences(name, Context.MODE_PRIVATE)

    override val isPersistent: Boolean
        get() = true

    override suspend fun state(): SecureStoreState = withContext(Dispatchers.IO) {
        if (runCatching { encryptionKey() }.isSuccess) {
            SecureStoreState.Available
        } else {
            SecureStoreState.NotConfigured
        }
    }

    override suspend fun put(key: String, value: ByteArray) {
        requireStoreKey(key)
        withContext(Dispatchers.IO) {
            try {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, encryptionKey())
                val encrypted = cipher.doFinal(value)
                val record = encodeRecord(cipher.iv, encrypted)
                check(preferences.edit().putString(key, record).commit()) {
                    "SharedPreferences refused the write"
                }
            } catch (exception: BiometricException) {
                throw exception
            } catch (exception: Exception) {
                throw storageFailure("Could not encrypt and store the value.", exception)
            }
        }
    }

    override suspend fun get(key: String): ByteArray? {
        requireStoreKey(key)
        return withContext(Dispatchers.IO) {
            val record = preferences.getString(key, null) ?: return@withContext null
            try {
                val decoded = decodeRecord(record)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    encryptionKey(),
                    GCMParameterSpec(GCM_TAG_BITS, decoded.iv),
                )
                cipher.doFinal(decoded.ciphertext)
            } catch (exception: KeyPermanentlyInvalidatedException) {
                forgetKey()
                throw BiometricException(
                    reason = BiometricFailureReason.KeyInvalidated,
                    message = "The Android Keystore invalidated this store's key; values under " +
                        "it must be written again.",
                    cause = exception,
                )
            } catch (exception: Exception) {
                throw storageFailure("Could not read and decrypt the value.", exception)
            }
        }
    }

    override suspend fun remove(key: String) {
        requireStoreKey(key)
        withContext(Dispatchers.IO) {
            preferences.edit().remove(key).commit()
        }
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) {
            preferences.edit().clear().commit()
            forgetKey()
        }
    }

    private fun encryptionKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(keyAlias(), null) as? SecretKey)?.let { return it }
        return generateKey(keyStore)
    }

    private fun generateKey(keyStore: KeyStore): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias(),
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_SIZE_BITS)
                .build(),
        )
        return generator.generateKey()
    }

    private fun forgetKey() {
        runCatching {
            KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }.deleteEntry(keyAlias())
        }
        preferences.edit().clear().commit()
    }

    private fun keyAlias(): String = "$KEY_ALIAS_PREFIX:$name"

    private fun encodeRecord(iv: ByteArray, ciphertext: ByteArray): String =
        Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)

    private fun decodeRecord(record: String): DecodedRecord {
        val separator = record.indexOf(':')
        check(separator > 0) { "The stored record has no IV separator." }
        val iv = Base64.decode(record.substring(0, separator), Base64.NO_WRAP)
        val ciphertext = Base64.decode(record.substring(separator + 1), Base64.NO_WRAP)
        return DecodedRecord(iv = iv, ciphertext = ciphertext)
    }

    private fun storageFailure(message: String, cause: Exception): BiometricException =
        BiometricException(
            reason = BiometricFailureReason.StorageFailure,
            message = message,
            cause = cause,
        )

    private class DecodedRecord(val iv: ByteArray, val ciphertext: ByteArray)

    public companion object {
        /** The `SharedPreferences` file name used when the app does not choose one. */
        public const val DEFAULT_STORE_NAME: String = "weft-biometrics"

        private const val ANDROID_KEY_STORE: String = "AndroidKeyStore"
        private const val KEY_ALIAS_PREFIX: String = "weft-biometrics"
        private const val TRANSFORMATION: String = "AES/GCM/NoPadding"
        private const val KEY_SIZE_BITS: Int = 256
        private const val GCM_TAG_BITS: Int = 128
    }
}
