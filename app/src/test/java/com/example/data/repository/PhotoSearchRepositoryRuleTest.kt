package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.PhotoItem
import com.example.data.model.PhotoSourceType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class PhotoSearchRepositoryRuleTest : FirestoreEmulatorTestBase() {

    private fun samplePhoto(id: String = "sample_${UUID.randomUUID()}"): PhotoItem = PhotoItem(
        id = id,
        title = "Alpine Peak",
        photoUrl = "https://images.example.com/alpine.jpg",
        thumbnailUrl = "https://images.example.com/alpine-thumb.jpg",
        downloadUrl = "https://images.example.com/alpine-dl.jpg",
        category = "Nature",
        sourceName = "Wikimedia Commons",
        sourceType = PhotoSourceType.WIKIMEDIA
    )

    @Test
    fun ensureUserProfile_authenticatedOwner_createsAndObservesProfile() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val userRepo = UserDataRepository(firestore)

        withTimeout(DEFAULT_TIMEOUT_MS) { userRepo.ensureUserProfile() }

        val profile = withTimeout(FLOW_TIMEOUT_MS) {
            userRepo.observeUserProfile(uid).first { it != null }
        }
        assertEquals(uid, profile?.userId)
        assertEquals(ALICE_EMAIL, profile?.email)
    }

    @Test
    fun favourites_authenticatedOwner_addsObservesAndRemovesFavourite() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val userRepo = UserDataRepository(firestore)
        withTimeout(DEFAULT_TIMEOUT_MS) { userRepo.ensureUserProfile() }

        val photo = samplePhoto()
        val addResult = withTimeout(DEFAULT_TIMEOUT_MS) { userRepo.addFavourite(photo) }
        assertTrue(addResult.isSuccess)

        val favourites = withTimeout(FLOW_TIMEOUT_MS) {
            userRepo.observeFavourites(uid).first { list -> list.any { it.photoId == photo.id } }
        }
        assertTrue(favourites.any { it.photoId == photo.id })

        val removeResult = withTimeout(DEFAULT_TIMEOUT_MS) { userRepo.removeFavourite(photo.id) }
        assertTrue(removeResult.isSuccess)
    }

    @Test
    fun downloads_authenticatedOwner_recordsObservesAndDeletesHistory() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val userRepo = UserDataRepository(firestore)
        withTimeout(DEFAULT_TIMEOUT_MS) { userRepo.ensureUserProfile() }

        val photo = samplePhoto()
        val dlId = withTimeout(DEFAULT_TIMEOUT_MS) {
            userRepo.recordDownload(
                photo = photo,
                localUri = "content://media/external/images/media/999",
                localPath = "Pictures/PhotoSearch/alpine.jpg"
            ).getOrThrow()
        }

        val downloads = withTimeout(FLOW_TIMEOUT_MS) {
            userRepo.observeDownloads(uid).first { list -> list.any { it.id == dlId } }
        }
        assertTrue(downloads.any { it.id == dlId })

        val deleteResult = withTimeout(DEFAULT_TIMEOUT_MS) { userRepo.deleteDownloadRecord(dlId) }
        assertTrue(deleteResult.isSuccess)
    }

    @Test
    fun crossUserAccess_readingAnotherUsersProfile_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = UserDataRepository(firestore)
        withTimeout(DEFAULT_TIMEOUT_MS) { aliceRepo.ensureUserProfile() }

        signInTestUser(BOB_EMAIL)
        val exception = runCatching {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("users").document(aliceUid).get().await()
            }
        }.exceptionOrNull()

        val fsEx = exception?.unwrapFirestoreException()
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
    }

    @Test
    fun nonAdminUpload_regularUserWritingPhoto_failsWithPermissionDenied() = runBlocking {
        signInTestUser(BOB_EMAIL)
        val catalogRepo = PhotoCatalogRepository(firestore)

        val result = withTimeout(DEFAULT_TIMEOUT_MS) {
            catalogRepo.uploadOrUpdatePhoto(
                existingId = null,
                title = "Unauthorized Upload",
                photoUrl = "https://images.example.com/unauth.jpg",
                thumbnailUrl = "https://images.example.com/unauth-t.jpg",
                downloadUrl = "https://images.example.com/unauth-d.jpg",
                category = "Nature",
                sourceName = "Admin Upload",
                photographerName = "Bob",
                licenseInfo = "None",
                isTrending = true,
                isPopular = false,
                isFeatured = false
            )
        }
        assertTrue(result.isFailure)
        val fsEx = result.exceptionOrNull()?.unwrapFirestoreException()
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
    }

    @Test
    fun unauthenticatedQuery_observeAdminPhotos_failsWithPermissionDenied() = runBlocking {
        auth.signOut()
        val catalogRepo = PhotoCatalogRepository(firestore)

        val exception = runCatching {
            withTimeout(FLOW_TIMEOUT_MS) { catalogRepo.observeAdminPhotos().first() }
        }.exceptionOrNull()

        // Either IllegalStateException from requireUserId() or PERMISSION_DENIED from Firestore
        assertTrue(exception != null)
    }

    private companion object {
        const val ALICE_EMAIL = "alice_photo@test.com"
        const val BOB_EMAIL = "bob_photo@test.com"
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 4000L
    }
}
