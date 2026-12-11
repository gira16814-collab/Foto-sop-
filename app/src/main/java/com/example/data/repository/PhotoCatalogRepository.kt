package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AdminUser
import com.example.data.model.AppSettingsDoc
import com.example.data.model.CategoryItem
import com.example.data.model.CuratedCatalog
import com.example.data.model.FirestoreCategory
import com.example.data.model.FirestorePhoto
import com.example.data.model.PhotoItem
import com.example.data.model.sanitizeFirestoreId
import com.example.data.remote.PhotoApiClients
import com.example.data.remote.WebImageSearchClient
import com.example.data.remote.toDomain
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PhotoCatalogRepository(private val db: FirebaseFirestore) {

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

    fun observeAdminPhotos(): Flow<List<PhotoItem>> = flow {
        val path = "photos"
        val uid = requireUserId()
        emitAllSafely(
            flow = db.collection(path)
                .whereEqualTo("isPublic", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestorePhoto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                },
            operationType = OperationType.LIST,
            path = path,
            uid = uid
        )
    }

    fun observeCategories(): Flow<List<CategoryItem>> = flow {
        val path = "categories"
        val uid = requireUserId()
        emitAllSafely(
            flow = db.collection(path)
                .whereEqualTo("isActive", true)
                .snapshots()
                .map { snapshot ->
                    val remote = snapshot.toObjects(
                        FirestoreCategory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                    mergeCategories(remote)
                },
            operationType = OperationType.LIST,
            path = path,
            uid = uid
        )
    }

    fun observeAppSettings(): Flow<AppSettingsDoc> = flow {
        val path = "app_settings/global"
        val uid = requireUserId()
        emitAllSafely(
            flow = db.collection("app_settings")
                .document("global")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            AppSettingsDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: AppSettingsDoc()
                    } else {
                        AppSettingsDoc()
                    }
                },
            operationType = OperationType.GET,
            path = path,
            uid = uid
        )
    }

    suspend fun checkIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.email.equals("gira16814@gmail.com", ignoreCase = true) && user.isEmailVerified) {
            return true
        }
        val path = "admins/${user.uid}"
        return try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            false
        }
    }

    suspend fun getTotalUsersCount(): Int {
        val path = "users"
        return try {
            db.collection(path).get().await().size()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            0
        }
    }

    suspend fun fetchAdmins(): List<AdminUser> {
        val path = "admins"
        return try {
            db.collection(path).get().await()
                .toObjects(AdminUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    suspend fun uploadOrUpdatePhoto(
        existingId: String?,
        title: String,
        photoUrl: String,
        thumbnailUrl: String,
        downloadUrl: String,
        category: String,
        sourceName: String,
        photographerName: String,
        licenseInfo: String,
        isTrending: Boolean,
        isPopular: Boolean,
        isFeatured: Boolean
    ): Result<String> = runCatching {
        val uid = requireUserId()
        require(photoUrl.startsWith("https://")) { "Photo URL must start with https://" }
        val cleanThumb = thumbnailUrl.ifBlank { photoUrl }
        val cleanDownload = downloadUrl.ifBlank { photoUrl }
        require(cleanThumb.startsWith("https://") && cleanDownload.startsWith("https://")) {
            "All photo URLs must use HTTPS."
        }
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        if (existingId.isNullOrBlank()) {
            val docRef = db.collection("photos").document()
            val payload = mapOf(
                "photoTitle" to title.trim().take(120),
                "photoUrl" to photoUrl.trim(),
                "thumbnailUrl" to cleanThumb.trim(),
                "downloadUrl" to cleanDownload.trim(),
                "category" to category.trim().ifBlank { "Wallpapers" },
                "sourceName" to sourceName.trim().ifBlank { "Admin Upload" },
                "uploadDate" to today,
                "isTrending" to isTrending,
                "isPopular" to isPopular,
                "isFeatured" to isFeatured,
                "isPublic" to true,
                "uploadedBy" to uid,
                "photographerName" to photographerName.trim(),
                "licenseInfo" to licenseInfo.trim().ifBlank { "Authorized Admin Upload" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(payload).await()
                docRef.id
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path)
                throw e
            }
        } else {
            val docRef = db.collection("photos").document(existingId)
            val updates = mapOf(
                "photoTitle" to title.trim().take(120),
                "photoUrl" to photoUrl.trim(),
                "thumbnailUrl" to cleanThumb.trim(),
                "downloadUrl" to cleanDownload.trim(),
                "category" to category.trim().ifBlank { "Wallpapers" },
                "sourceName" to sourceName.trim().ifBlank { "Admin Upload" },
                "uploadDate" to today,
                "isTrending" to isTrending,
                "isPopular" to isPopular,
                "isFeatured" to isFeatured,
                "isPublic" to true,
                "photographerName" to photographerName.trim(),
                "licenseInfo" to licenseInfo.trim().ifBlank { "Authorized Admin Upload" },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.update(updates).await()
                existingId
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw e
            }
        }
    }

    suspend fun deletePhoto(photoId: String): Result<Unit> = runCatching {
        requireUserId()
        val docRef = db.collection("photos").document(photoId)
        try {
            docRef.delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    suspend fun addCategory(name: String, coverUrl: String, sortOrder: Int): Result<String> = runCatching {
        requireUserId()
        val cleanName = name.trim().take(60)
        require(cleanName.isNotBlank()) { "Category name cannot be empty" }
        val cleanCover = coverUrl.trim().ifBlank { "https://picsum.photos/seed/${cleanName.lowercase()}/600/450" }
        require(cleanCover.startsWith("https://")) { "Cover URL must use HTTPS" }
        val docId = sanitizeFirestoreId("cat_${cleanName.lowercase()}")
        val docRef = db.collection("categories").document(docId)
        val payload = mapOf(
            "name" to cleanName,
            "slug" to cleanName.lowercase(),
            "coverUrl" to cleanCover,
            "sortOrder" to sortOrder,
            "isActive" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            docId
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> = runCatching {
        requireUserId()
        val docRef = db.collection("categories").document(categoryId)
        try {
            docRef.delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    suspend fun updateAppSettings(settings: AppSettingsDoc): Result<Unit> = runCatching {
        requireUserId()
        val docRef = db.collection("app_settings").document("global")
        val payload = mapOf(
            "privacyPolicyText" to settings.privacyPolicyText.take(5000),
            "termsText" to settings.termsText.take(5000),
            "aboutText" to settings.aboutText.take(2000),
            "contactEmail" to settings.contactEmail.take(150),
            "bannerAdsEnabled" to settings.bannerAdsEnabled,
            "appOpenAdsEnabled" to settings.appOpenAdsEnabled,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    // --- MULTI-SOURCE PHOTO DISCOVERY & SEARCH ---

    suspend fun fetchHomeSections(): HomePhotoSections = withContext(Dispatchers.IO) {
        coroutineScope {
            val trendingDeferred = async { searchExternalApis("scenic nature mountain", page = 1, perPage = 12, markTrending = true) }
            val popularDeferred = async { fetchPicsumSection(page = 1, limit = 16, popular = true) }
            val latestDeferred = async { fetchPicsumSection(page = 2, limit = 16) }
            val featuredDeferred = async { searchExternalApis("3d abstract neon background", page = 1, perPage = 12, markFeatured = true) }

            HomePhotoSections(
                trending = trendingDeferred.await(),
                popular = popularDeferred.await(),
                latest = latestDeferred.await(),
                featured = featuredDeferred.await()
            )
        }
    }

    suspend fun searchPhotos(query: String, page: Int = 1): List<PhotoItem> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim().ifBlank { "nature" }
        searchExternalApis(cleanQuery, page = page, perPage = 24)
    }

    private fun isAppOrGameLogoQuery(query: String): Boolean {
        val q = query.lowercase()
        val keywords = listOf(
            "logo", "icon", "app", "game", "gaming", "apk", "badge", "emblem",
            "pubg", "free fire", "minecraft", "roblox", "whatsapp", "instagram",
            "facebook", "youtube", "tiktok", "telegram", "discord", "spotify",
            "netflix", "snapchat", "clash", "ludo", "gta", "valorant", "fortnite", "fifa"
        )
        return keywords.any { q.contains(it) }
    }

    private fun buildItunesSearchTerm(query: String): String {
        val lower = query.lowercase()
        if (lower.contains("gaming app logo") || lower == "games logo") return "top action games"
        if (lower.contains("mobile app logo") || lower == "apps logo") return "popular apps"
        val cleaned = query
            .replace(Regex("""\b(logo|icon|png|hd|4k|app|apps|photo|image|images|wallpaper)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned.ifBlank { "popular games apps" }
    }

    private suspend fun searchExternalApis(
        query: String,
        page: Int,
        perPage: Int,
        markTrending: Boolean = false,
        markFeatured: Boolean = false
    ): List<PhotoItem> = coroutineScope {
        val categoryLabel = query.split(" ").firstOrNull()?.replaceFirstChar { it.uppercase() } ?: "Discover"
        val results = mutableListOf<PhotoItem>()

        val unsplashKey = BuildConfig.UNSPLASH_ACCESS_KEY
        val pixabayKey = BuildConfig.PIXABAY_API_KEY

        val unsplashJob = if (unsplashKey.isNotBlank() && !unsplashKey.startsWith("YOUR_")) {
            async {
                runCatching {
                    PhotoApiClients.unsplashService.searchPhotos(
                        authHeader = "Client-ID $unsplashKey",
                        query = query,
                        page = page,
                        perPage = perPage
                    ).results.map {
                        it.toDomain(categoryLabel).copy(isTrending = markTrending, isFeatured = markFeatured)
                    }
                }.getOrElse {
                    Log.w(TAG, "Unsplash search fallback: ${it.message}")
                    emptyList()
                }
            }
        } else null

        val pixabayJob = if (pixabayKey.isNotBlank() && !pixabayKey.startsWith("YOUR_")) {
            async {
                runCatching {
                    PhotoApiClients.pixabayService.searchPhotos(
                        apiKey = pixabayKey,
                        query = query,
                        page = page,
                        perPage = perPage
                    ).hits.map {
                        it.toDomain(categoryLabel).copy(isTrending = markTrending, isFeatured = markFeatured)
                    }
                }.getOrElse {
                    Log.w(TAG, "Pixabay search fallback: ${it.message}")
                    emptyList()
                }
            }
        } else null

        // Keyless internet-wide Web Image Search (DuckDuckGo + Bing fallback)
        val webImageJob = async {
            runCatching {
                WebImageSearchClient.searchWebImages(query, page, categoryLabel).map {
                    it.copy(isTrending = markTrending, isFeatured = markFeatured)
                }
            }.getOrElse {
                Log.w(TAG, "Web image search note: ${it.message}")
                emptyList()
            }
        }

        // Crisp 512x512 App & Game Logos when searching for apps, games, icons, or logos
        val appIconJob = if (page == 1 && isAppOrGameLogoQuery(query)) {
            async {
                runCatching {
                    val term = buildItunesSearchTerm(query)
                    PhotoApiClients.itunesService.searchAppIcons(term = term, limit = 18)
                        .results.mapNotNull {
                            it.toDomain(categoryLabel)?.copy(isTrending = markTrending, isFeatured = markFeatured)
                        }
                }.getOrElse {
                    Log.w(TAG, "App icon search note: ${it.message}")
                    emptyList()
                }
            }
        } else null

        // Wallhaven HD/4K Backgrounds & Wallpapers
        val wallhavenJob = async {
            runCatching {
                PhotoApiClients.wallhavenService.searchWallpapers(
                    query = query,
                    page = page
                ).data.take(16).mapNotNull {
                    it.toDomain(categoryLabel)?.copy(isTrending = markTrending, isFeatured = markFeatured)
                }
            }.getOrElse {
                Log.w(TAG, "Wallhaven search note: ${it.message}")
                emptyList()
            }
        }

        val openverseJob = async {
            runCatching {
                PhotoApiClients.openverseService.searchPhotos(
                    query = query,
                    page = page,
                    pageSize = perPage
                ).results.mapNotNull {
                    it.toDomain(categoryLabel)?.copy(isTrending = markTrending, isFeatured = markFeatured)
                }
            }.getOrElse {
                Log.w(TAG, "Openverse search note: ${it.message}")
                emptyList()
            }
        }

        val wikimediaJob = async {
            runCatching {
                val offset = (page - 1) * perPage
                PhotoApiClients.wikimediaService.searchPhotos(
                    query = query,
                    limit = perPage,
                    offset = offset
                ).query?.pages?.values?.mapNotNull {
                    it.toDomain(categoryLabel)?.copy(isTrending = markTrending, isFeatured = markFeatured)
                }.orEmpty()
            }.getOrElse {
                Log.w(TAG, "Wikimedia search note: ${it.message}")
                emptyList()
            }
        }

        val webResults = webImageJob.await()
        val appIcons = appIconJob?.await().orEmpty()
        val wallhavenResults = wallhavenJob.await()
        val openverseResults = openverseJob.await()
        val wikimediaResults = wikimediaJob.await()

        unsplashJob?.await()?.let { results.addAll(it) }
        pixabayJob?.await()?.let { results.addAll(it) }
        // Mix top App/Game icons first when searching for logos/apps/games alongside broad Web Image Search
        if (appIcons.isNotEmpty()) {
            results.addAll(appIcons.take(8))
        }
        results.addAll(webResults)
        if (appIcons.size > 8) {
            results.addAll(appIcons.drop(8))
        }
        results.addAll(wallhavenResults)
        results.addAll(wikimediaResults)
        results.addAll(openverseResults)

        if (results.isEmpty()) {
            // Curated Picsum fallback if all external search endpoints are temporarily unavailable
            results.addAll(
                fetchPicsumSection(page = page, limit = 14, trending = markTrending, featured = markFeatured)
                    .map { it.copy(category = categoryLabel, title = "$categoryLabel Frame by ${it.photographerName}") }
            )
        }

        results.distinctBy { it.photoUrl }
    }

    private suspend fun fetchPicsumSection(
        page: Int,
        limit: Int,
        trending: Boolean = false,
        popular: Boolean = false,
        featured: Boolean = false
    ): List<PhotoItem> {
        return runCatching {
            PhotoApiClients.picsumService.getPhotos(page = page, limit = limit)
                .map { it.toDomain("Editorial", trending = trending, popular = popular, featured = featured) }
        }.getOrElse {
            Log.w(TAG, "Picsum fallback note: ${it.message}")
            emptyList()
        }
    }

    private fun mergeCategories(remote: List<CategoryItem>): List<CategoryItem> {
        val bySlug = LinkedHashMap<String, CategoryItem>()
        CuratedCatalog.defaultCategories.forEach { bySlug[it.slug.lowercase()] = it }
        remote.forEach { bySlug[it.slug.lowercase()] = it }
        return bySlug.values.sortedBy { it.sortOrder }
    }

    private suspend fun <T> FlowCollector<T>.emitAllSafely(
        flow: Flow<T>,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        emitAll(
            flow.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, operationType, path)
                }
                throw error
            }
        )
    }

    private companion object {
        const val TAG = "PhotoCatalogRepo"
    }
}

data class HomePhotoSections(
    val trending: List<PhotoItem> = emptyList(),
    val popular: List<PhotoItem> = emptyList(),
    val latest: List<PhotoItem> = emptyList(),
    val featured: List<PhotoItem> = emptyList()
)
