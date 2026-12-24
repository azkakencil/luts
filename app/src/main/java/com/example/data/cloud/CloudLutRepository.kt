package com.example.data.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.annotation.Keep
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.domain.model.InputProfile
import com.example.domain.model.LutCategory
import com.example.domain.model.LutFormat
import com.example.domain.model.LutItem
import com.example.domain.model.SampleScene
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface CloudSyncState {
    data object Idle : CloudSyncState
    data object Connecting : CloudSyncState
    data class Live(val syncedCount: Int, val lastUpdatedMillis: Long) : CloudSyncState
    data class Error(val message: String) : CloudSyncState
}

data class CloudLutPayload(
    val item: LutItem,
    val inlineCubeContent: String?,
    val previewThumbBase64: String?
)

@Keep
@IgnoreExtraProperties
data class CloudLutDoc(
    @DocumentId val id: String = "",
    val publisherUid: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "CINEMATIC",
    val tags: List<String> = emptyList(),
    val author: String = "LutStudio Admin",
    val license: String = "Free to use",
    val gridSize: Long = 17L,
    val fileSizeBytes: Long = 1L,
    val format: String = "CUBE",
    val inputProfile: String = "STANDARD",
    val recommendedIntensity: Long = 80L,
    val version: Long = 1L,
    val sha256: String = "",
    val downloadUrl: String? = null,
    val inlineCubeContent: String? = null,
    val previewSample: String = "LANDSCAPE",
    val previewImageUrl: String? = null,
    val previewThumbBase64: String? = null,
    val hidden: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): LutItem {
        val cat = enumValues<LutCategory>().firstOrNull { it.name == category } ?: LutCategory.CINEMATIC
        val fmt = enumValues<LutFormat>().firstOrNull { it.name == format } ?: LutFormat.CUBE
        val prof = enumValues<InputProfile>().firstOrNull { it.name == inputProfile } ?: InputProfile.STANDARD
        val sample = enumValues<SampleScene>().firstOrNull { it.name == previewSample } ?: SampleScene.LANDSCAPE
        val docId = id.removePrefix("cloud_")
        return LutItem(
            id = "cloud_$docId",
            name = name,
            description = description,
            category = cat,
            tags = tags,
            author = author,
            license = license,
            gridSize = gridSize.toInt().let { if (it in setOf(17, 33, 65)) it else 17 },
            fileSizeBytes = fileSizeBytes.coerceAtLeast(1L),
            format = fmt,
            inputProfile = prof,
            recommendedIntensity = recommendedIntensity.toInt().coerceIn(0, 100),
            addedAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            version = version.toInt().coerceAtLeast(1),
            sha256 = sha256,
            previewSample = sample,
            isBuiltIn = false,
            isFavorite = false,
            isHidden = hidden,
            isImported = false,
            isCloud = true,
            popularityScore = 88,
            cloudDownloadUrl = downloadUrl,
            customPreviewUri = previewImageUrl
        )
    }
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Firebase Firestore + Google Sign-In (Credential Manager) repository for shared Admin LUTs.
 * Always initializes Firestore using R.string.firestore_database_id.
 */
class CloudLutRepository(private val context: Context) {
    private val auth: FirebaseAuth?
        get() = runCatching { Firebase.auth }.getOrNull()

    private val db: FirebaseFirestore? by lazy {
        runCatching {
            val dbId = context.applicationContext.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId)
        }.getOrNull()
    }

    val isConfigured: Boolean get() = db != null
    val currentUser: FirebaseUser? get() = auth?.currentUser

    private fun requireUserId(): String {
        return auth?.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Login Google Admin diperlukan untuk mengubah katalog cloud.")
    }

    private fun logFirestoreError(e: Exception, op: String, path: String) {
        val code = (e as? FirebaseFirestoreException)?.code?.name ?: e.javaClass.simpleName
        Log.e("CloudLutRepo", "Firestore $op failed at $path [$code]: ${e.message}")
    }

    /**
     * Real-time stream of ALL visible public LUTs (aligned with rule: hidden == false).
     * Automatically fires whenever an admin publishes, edits, hides, or deletes a LUT.
     */
    fun observePublicCatalog(): Flow<Result<List<CloudLutPayload>>> {
        val firestore = db ?: return flowOf(Result.failure(IllegalStateException("Firestore belum terkonfigurasi.")))
        return firestore.collection("luts")
            .whereEqualTo("hidden", false)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.toObjects(CloudLutDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { CloudLutPayload(it.toDomain(), it.inlineCubeContent, it.previewThumbBase64) }
                Result.success(list)
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: (error as? Exception) ?: Exception(error.message)
                logFirestoreError(root, "LIST", "luts")
                emit(Result.failure(root))
            }
    }

    /**
     * Real-time stream of all LUTs published by the signed-in admin (including hidden ones).
     * Aligned with rule: publisherUid == request.auth.uid.
     */
    fun observeAdminOwnedCatalog(): Flow<Result<List<CloudLutPayload>>> {
        val firestore = db ?: return flowOf(Result.success(emptyList()))
        val uid = auth?.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return flowOf(Result.success(emptyList()))
        return firestore.collection("luts")
            .whereEqualTo("publisherUid", uid)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.toObjects(CloudLutDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { CloudLutPayload(it.toDomain(), it.inlineCubeContent, it.previewThumbBase64) }
                Result.success(list)
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: (error as? Exception) ?: Exception(error.message)
                logFirestoreError(root, "LIST_ADMIN", "luts")
                emit(Result.failure(root))
            }
    }

    /**
     * Publishes or updates a LUT document in Firestore so it appears immediately on every device.
     * Uses canonical document ID without the local "cloud_" prefix.
     */
    suspend fun publishOrUpdateLut(
        docId: String,
        item: LutItem,
        inlineCubeText: String?,
        previewThumbBase64: String?,
        isUpdate: Boolean
    ): Result<Unit> {
        val cleanDocId = docId.removePrefix("cloud_").replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
        val docPath = "luts/$cleanDocId"
        return try {
            val firestore = db ?: return Result.failure(IllegalStateException("Firestore belum tersedia."))
            val uid = requireUserId()
            val docRef = firestore.collection("luts").document(cleanDocId)
            val safeInline = inlineCubeText?.takeIf { it.length <= 345_000 }
            val safeThumb = previewThumbBase64?.takeIf { it.length <= 92_000 }
            val safeName = item.name.trim().let { if (it.length < 2) "$it LUT" else it }.take(80)

            val commonFields = mapOf(
                "name" to safeName,
                "description" to item.description.ifBlank { "LUT pilihan LutStudio." }.take(600),
                "category" to item.category.name,
                "tags" to item.tags.take(10),
                "author" to item.author.ifBlank { "LutStudio Admin" }.take(80),
                "license" to item.license.ifBlank { "CC0 / Bebas Distribusi" }.take(120),
                "gridSize" to if (item.gridSize in setOf(17, 33, 65)) item.gridSize else 17,
                "fileSizeBytes" to item.fileSizeBytes.coerceIn(1L, 20_971_520L),
                "format" to item.format.name,
                "inputProfile" to item.inputProfile.name,
                "recommendedIntensity" to item.recommendedIntensity.coerceIn(0, 100),
                "version" to item.version.coerceAtLeast(1),
                "sha256" to item.sha256.ifBlank { "0000000000000000" }.take(64),
                "downloadUrl" to item.cloudDownloadUrl?.takeIf { it.startsWith("https://") }?.take(1000),
                "inlineCubeContent" to safeInline,
                "previewSample" to item.previewSample.name,
                "previewImageUrl" to item.customPreviewUri?.takeIf { it.startsWith("https://") }?.take(1000),
                "previewThumbBase64" to safeThumb,
                "hidden" to item.isHidden,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            if (isUpdate) {
                docRef.update(commonFields).await()
            } else {
                val createPayload = commonFields + mapOf(
                    "publisherUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, if (isUpdate) "UPDATE" else "CREATE", docPath)
            Result.failure(e)
        }
    }

    suspend fun setLutHidden(lutId: String, hidden: Boolean): Result<Unit> {
        val rawId = lutId.removePrefix("cloud_")
        val docPath = "luts/$rawId"
        return try {
            val firestore = db ?: return Result.failure(IllegalStateException("Firestore belum tersedia."))
            requireUserId()
            firestore.collection("luts").document(rawId)
                .update(mapOf("hidden" to hidden, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, "UPDATE", docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudLut(lutId: String): Result<Unit> {
        val rawId = lutId.removePrefix("cloud_")
        val docPath = "luts/$rawId"
        return try {
            val firestore = db ?: return Result.failure(IllegalStateException("Firestore belum tersedia."))
            requireUserId()
            firestore.collection("luts").document(rawId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, "DELETE", docPath)
            Result.failure(e)
        }
    }

    fun launchGoogleSignIn(
        uiContext: Context,
        scope: CoroutineScope,
        onSuccess: (FirebaseUser) -> Unit,
        onError: (String) -> Unit,
        onCancelled: () -> Unit
    ) {
        val activity = uiContext.findActivity() ?: run {
            onError("Tidak dapat membuka Google Sign-In tanpa konteks Activity.")
            return
        }
        val clientId = try {
            uiContext.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onError("Konfigurasi Google Sign-In belum ditemukan (default_web_client_id).")
            return
        }
        val credentialManager = CredentialManager.create(uiContext)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val firebaseAuth = auth ?: run {
                        onError("Firebase Auth belum tersedia.")
                        return@launch
                    }
                    val result = firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    val user = result.user
                    if (user != null) onSuccess(user) else onError("Akun Google tidak ditemukan.")
                } else {
                    onError("Tipe kredensial tidak didukung.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                onError(e.localizedMessage ?: "Login Google gagal.")
            }
        }
    }

    fun signOut(uiContext: Context, scope: CoroutineScope, onDone: () -> Unit) {
        val cm = CredentialManager.create(uiContext)
        scope.launch {
            withContext(NonCancellable) {
                try {
                    cm.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    auth?.signOut()
                    onDone()
                }
            }
        }
    }
}
