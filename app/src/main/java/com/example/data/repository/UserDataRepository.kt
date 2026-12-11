package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.DownloadRecord
import com.example.data.model.FavouritePhoto
import com.example.data.model.PhotoItem
import com.example.data.model.UserProfile
import com.example.data.model.sanitizeFirestoreId
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class UserDataRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun ensureUserProfile() {
        val user = auth.currentUser ?: return
        val uid = user.uid
        val docRef = db.collection("users").document(uid)
        try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to (user.displayName?.take(100)?.ifBlank { "PhotoSearch User" } ?: "PhotoSearch User"),
                    "email" to (user.email?.take(150) ?: ""),
                    "totalDownloads" to 0L,
                    "totalFavourites" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                user.photoUrl?.toString()?.take(500)?.takeIf { it.isNotBlank() }?.let {
                    payload["photoUrl"] = it
                }
                docRef.set(payload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeFavourites(userId: String): Flow<List<FavouritePhoto>> = flow {
        val path = "favourites"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FavouritePhoto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addFavourite(photo: PhotoItem): Result<String> = runCatching {
        val uid = requireUserId()
        val favId = sanitizeFirestoreId("${uid}_${photo.id}")
        val docRef = db.collection("favourites").document(favId)
        val payload = mapOf(
            "userId" to uid,
            "photoId" to photo.id.take(128),
            "photoTitle" to photo.title.take(120).ifBlank { "Untitled Photo" },
            "photoUrl" to photo.photoUrl,
            "thumbnailUrl" to photo.thumbnailUrl.ifBlank { photo.photoUrl },
            "downloadUrl" to photo.downloadUrl.ifBlank { photo.photoUrl },
            "category" to photo.category.take(60).ifBlank { "Wallpapers" },
            "sourceName" to photo.sourceName.take(80).ifBlank { "Curated" },
            "photographerName" to photo.photographerName.take(100),
            "licenseInfo" to photo.licenseInfo.take(200),
            "createdAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            incrementUserCounter(uid, "totalFavourites", 1L)
            favId
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun removeFavourite(photoId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val favId = sanitizeFirestoreId("${uid}_${photoId}")
        val docRef = db.collection("favourites").document(favId)
        try {
            docRef.delete().await()
            decrementUserCounterSafe(uid, "totalFavourites")
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    fun observeDownloads(userId: String): Flow<List<DownloadRecord>> = flow {
        val path = "downloads"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DownloadRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun recordDownload(
        photo: PhotoItem,
        localUri: String,
        localPath: String
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val dlId = sanitizeFirestoreId("${uid}_${photo.id}_${System.currentTimeMillis()}")
        val docRef = db.collection("downloads").document(dlId)
        val formattedDate = SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.US).format(Date())
        val payload = mapOf(
            "userId" to uid,
            "photoId" to photo.id.take(128),
            "photoTitle" to photo.title.take(120).ifBlank { "Downloaded Photo" },
            "photoUrl" to photo.photoUrl,
            "thumbnailUrl" to photo.thumbnailUrl.ifBlank { photo.photoUrl },
            "downloadUrl" to photo.downloadUrl.ifBlank { photo.photoUrl },
            "localUri" to localUri.take(1000),
            "localPath" to localPath.take(500),
            "category" to photo.category.take(60).ifBlank { "Wallpapers" },
            "sourceName" to photo.sourceName.take(80).ifBlank { "Curated" },
            "downloadedDate" to formattedDate,
            "createdAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            incrementUserCounter(uid, "totalDownloads", 1L)
            dlId
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun deleteDownloadRecord(downloadId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("downloads").document(downloadId)
        try {
            docRef.delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    suspend fun clearDownloadHistory(): Result<Unit> = runCatching {
        val uid = requireUserId()
        val path = "downloads"
        try {
            val docs = db.collection(path).whereEqualTo("userId", uid).get().await()
            val batch = db.batch()
            docs.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            throw e
        }
    }

    private suspend fun incrementUserCounter(uid: String, field: String, delta: Long) {
        val docRef = db.collection("users").document(uid)
        try {
            docRef.update(
                mapOf(
                    field to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
        }
    }

    private suspend fun decrementUserCounterSafe(uid: String, field: String) {
        val docRef = db.collection("users").document(uid)
        try {
            val snap = docRef.get().await()
            val current = snap.getLong(field) ?: 0L
            if (current > 0L) {
                docRef.update(
                    mapOf(
                        field to (current - 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
        }
    }
}
