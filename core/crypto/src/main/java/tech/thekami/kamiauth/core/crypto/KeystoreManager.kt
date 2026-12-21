package tech.thekami.kamiauth.core.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

private const val ANDROID_KEYSTORE = "AndroidKeyStore"
private const val MASTER_KEY_ALIAS = "kamiauth_master_key_v1"

/**
 * Owns the lifecycle of the app's master key. StrongBox is preferred where
 * available; fallback does not imply a particular hardware security level.
 *
 * The key is generated once inside the Android Keystore with
 * [KeyProperties.PURPOSE_ENCRYPT] and [KeyProperties.PURPOSE_DECRYPT] and is
 * marked non-exportable by construction: [KeyGenParameterSpec] never grants
 * an exportable wrapping key, so raw key material can never be read out of
 * the Keystore by this process or any other. Every encryption call in the
 * app must go through [AesGcmCipher], which resolves its [SecretKey] via
 * this class rather than holding key bytes anywhere in memory or storage.
 */
@Singleton
class KeystoreManager @Inject constructor() {

    private val keyStore: KeyStore by lazy { KeyStore.getInstance(ANDROID_KEYSTORE).apply {
        load(null)
    } }

    fun getMasterKey(): CryptoResult<SecretKey> = try {
        val key = keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (key == null) CryptoResult.Failure(CryptoError.KeyNotFound) else CryptoResult.Success(key)
    } catch (_: Exception) {
        CryptoResult.Failure(CryptoError.KeyGenerationFailed)
    }

    @Synchronized
    fun getOrCreateMasterKey(): CryptoResult<SecretKey> {
        return try {
            val existing = keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
            if (existing != null) {
                CryptoResult.Success(existing)
            } else {
                CryptoResult.Success(generateMasterKey())
            }
        } catch (e: Exception) {
            CryptoResult.Failure(CryptoError.KeyGenerationFailed)
        }
    }

    private fun buildSpec(strongBoxBacked: Boolean): KeyGenParameterSpec =
        KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .apply { if (Build.VERSION.SDK_INT >= 28 && strongBoxBacked) setIsStrongBoxBacked(true) }
            .build()

    private fun generateMasterKey(): SecretKey {
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )

        return try {
            // Prefer StrongBox (dedicated secure element) when the device has one.
            keyGenerator.init(buildSpec(strongBoxBacked = true))
            keyGenerator.generateKey()
        } catch (e: StrongBoxUnavailableException) {
            keyGenerator.init(buildSpec(strongBoxBacked = false))
            keyGenerator.generateKey()
        }
    }

    fun deleteMasterKey(): CryptoResult<Unit> {
        return try {
            if (keyStore.containsAlias(MASTER_KEY_ALIAS)) {
                keyStore.deleteEntry(MASTER_KEY_ALIAS)
            }
            CryptoResult.Success(Unit)
        } catch (e: Exception) {
            CryptoResult.Failure(CryptoError.KeyGenerationFailed)
        }
    }
}
