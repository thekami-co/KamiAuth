package tech.thekami.kamiauth.backup.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import tech.thekami.kamiauth.backup.domain.BackupCipher
import tech.thekami.kamiauth.backup.domain.BackupError
import tech.thekami.kamiauth.backup.domain.BackupKeyDerivation
import tech.thekami.kamiauth.backup.domain.BackupRepository
import tech.thekami.kamiauth.backup.domain.BackupResult
import tech.thekami.kamiauth.backup.domain.OtpEntryCodec
import tech.thekami.kamiauth.backup.domain.model.BackupEntry
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

private const val METADATA_COLLECTION = "backup_metadata"
private const val METADATA_DOC = "config"
private const val ENTRIES_COLLECTION = "backup_entries"

private data class BackupMetadata(
    val salt: String = "",
    val iterations: Int = 0,
    val kdfAlgorithm: String = "",
    val createdAt: Long = 0L
)

private data class BackupEntryDocument(
    val ciphertext: String = "",
    val updatedAt: Long = 0L
)

@Singleton
class FirestoreBackupRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val firebaseAuth: FirebaseAuth,
    private val keyDerivation: BackupKeyDerivation,
    private val cipher: BackupCipher,
    private val otpEntryCodec: OtpEntryCodec
) : BackupRepository {

    private fun requireUid(): String? = firebaseAuth.currentUser?.uid

    private fun userDoc(uid: String) = firestore.collection("users").document(uid)

    private suspend fun getOrCreateKey(uid: String): BackupResult<javax.crypto.SecretKey> {
        val metadataRef = userDoc(uid).collection(METADATA_COLLECTION).document(METADATA_DOC)
        val snapshot = metadataRef.get().await()

        val metadata = if (snapshot.exists()) {
            snapshot.toObject(BackupMetadata::class.java)
                ?: return BackupResult.Failure(BackupError.Unknown(IllegalStateException("Malformed backup metadata")))
        } else {
            val newMetadata = BackupMetadata(
                salt = Base64.getEncoder().encodeToString(keyDerivation.generateSalt()),
                iterations = tech.thekami.kamiauth.backup.domain.BACKUP_KDF_ITERATIONS,
                kdfAlgorithm = "PBKDF2WithHmacSHA256",
                createdAt = System.currentTimeMillis()
            )
            metadataRef.set(newMetadata).await()
            newMetadata
        }

        val salt = Base64.getDecoder().decode(metadata.salt)
        val key = keyDerivation.deriveKey(uid, salt, metadata.iterations)
        return BackupResult.Success(key)
    }

    override suspend fun enableBackup(): BackupResult<Unit> {
        val uid = requireUid() ?: return BackupResult.Failure(BackupError.NotAuthenticated)

        return try {
            val metadataRef = userDoc(uid).collection(METADATA_COLLECTION).document(METADATA_DOC)
            val existing = metadataRef.get().await()
            if (existing.exists()) {
                return BackupResult.Failure(BackupError.BackupAlreadyEnabled)
            }

            val metadata = BackupMetadata(
                salt = Base64.getEncoder().encodeToString(keyDerivation.generateSalt()),
                iterations = tech.thekami.kamiauth.backup.domain.BACKUP_KDF_ITERATIONS,
                kdfAlgorithm = "PBKDF2WithHmacSHA256",
                createdAt = System.currentTimeMillis()
            )
            metadataRef.set(metadata).await()

            BackupResult.Success(Unit)
        } catch (e: Exception) {
            BackupResult.Failure(BackupError.Unknown(e))
        }
    }

    override suspend fun uploadEntries(entries: List<BackupEntry>): BackupResult<Unit> {
        val uid = requireUid() ?: return BackupResult.Failure(BackupError.NotAuthenticated)

        return try {
            val keyResult = getOrCreateKey(uid)
            if (keyResult is BackupResult.Failure) return keyResult
            val key = (keyResult as BackupResult.Success).value

            val entriesCollection = userDoc(uid).collection(ENTRIES_COLLECTION)
            val batch = firestore.batch()

            for (entry in entries) {
                val plaintext = otpEntryCodec.encode(entry.otpAuthUri).toByteArray(Charsets.UTF_8)
                val encryptResult = cipher.encrypt(plaintext, key)
                if (encryptResult is BackupResult.Failure) return encryptResult

                val ciphertext = (encryptResult as BackupResult.Success).value
                val doc = BackupEntryDocument(
                    ciphertext = Base64.getEncoder().encodeToString(ciphertext),
                    updatedAt = entry.updatedAtEpochMillis
                )
                batch.set(entriesCollection.document(entry.id), doc)
            }

            batch.commit().await()
            BackupResult.Success(Unit)
        } catch (e: Exception) {
            BackupResult.Failure(BackupError.Unknown(e))
        }
    }

    override suspend fun restoreEntries(): BackupResult<List<BackupEntry>> {
        val uid = requireUid() ?: return BackupResult.Failure(BackupError.NotAuthenticated)

        return try {
            val metadataRef = userDoc(uid).collection(METADATA_COLLECTION).document(METADATA_DOC)
            val snapshot = metadataRef.get().await()
            if (!snapshot.exists()) {
                return BackupResult.Failure(BackupError.BackupNotEnabled)
            }

            val keyResult = getOrCreateKey(uid)
            if (keyResult is BackupResult.Failure) return keyResult
            val key = (keyResult as BackupResult.Success).value

            val entriesSnapshot = userDoc(uid).collection(ENTRIES_COLLECTION).get().await()
            val restored = mutableListOf<BackupEntry>()

            for (doc in entriesSnapshot.documents) {
                val entryDoc = doc.toObject(BackupEntryDocument::class.java) ?: continue
                val ciphertext = Base64.getDecoder().decode(entryDoc.ciphertext)

                val decryptResult = cipher.decrypt(ciphertext, key)
                if (decryptResult is BackupResult.Failure) return decryptResult

                val plaintext = (decryptResult as BackupResult.Success).value.toString(Charsets.UTF_8)
                val otpAuthUri = otpEntryCodec.decode(plaintext) ?: continue

                restored.add(BackupEntry(doc.id, otpAuthUri, entryDoc.updatedAt))
            }

            BackupResult.Success(restored)
        } catch (e: Exception) {
            BackupResult.Failure(BackupError.Unknown(e))
        }
    }

    override suspend fun deleteEntry(entryId: String): BackupResult<Unit> {
        val uid = requireUid() ?: return BackupResult.Failure(BackupError.NotAuthenticated)
        return try {
            userDoc(uid).collection(ENTRIES_COLLECTION).document(entryId).delete().await()
            BackupResult.Success(Unit)
        } catch (e: Exception) {
            BackupResult.Failure(BackupError.Unknown(e))
        }
    }

    override suspend fun isBackupEnabled(): BackupResult<Boolean> {
        val uid = requireUid() ?: return BackupResult.Failure(BackupError.NotAuthenticated)
        return try {
            val snapshot = userDoc(uid).collection(METADATA_COLLECTION).document(METADATA_DOC).get().await()
            BackupResult.Success(snapshot.exists())
        } catch (e: Exception) {
            BackupResult.Failure(BackupError.Unknown(e))
        }
    }
}
