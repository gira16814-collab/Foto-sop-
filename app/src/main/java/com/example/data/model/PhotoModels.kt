package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PhotoSourceType(val displayName: String) {
    ADMIN_UPLOAD("Admin Upload"),
    WEB_IMAGE("Web Image Search"),
    WALLHAVEN("Wallhaven HD"),
    APP_STORE_LOGO("App & Game Icons"),
    UNSPLASH("Unsplash"),
    PIXABAY("Pixabay"),
    WIKIMEDIA("Wikimedia Commons"),
    OPENVERSE("Openverse CC"),
    PICSUM("Editorial Curated")
}

data class PhotoItem(
    val id: String,
    val title: String,
    val photoUrl: String,
    val thumbnailUrl: String,
    val downloadUrl: String,
    val category: String,
    val sourceName: String,
    val sourceType: PhotoSourceType,
    val photographerName: String = "",
    val licenseInfo: String = "Authorized for personal & wallpaper download",
    val uploadDate: String = "",
    val isTrending: Boolean = false,
    val isPopular: Boolean = false,
    val isFeatured: Boolean = false,
    val localUri: String? = null,
    val width: Int = 0,
    val height: Int = 0
)

@IgnoreExtraProperties
data class FirestorePhoto(
    @DocumentId val photoId: String = "",
    val photoTitle: String = "",
    val photoUrl: String = "",
    val thumbnailUrl: String = "",
    val category: String = "",
    val sourceName: String = "Admin Upload",
    val downloadUrl: String = "",
    val uploadDate: String = "",
    val isTrending: Boolean = false,
    val isPopular: Boolean = false,
    val isFeatured: Boolean = false,
    val isPublic: Boolean = true,
    val uploadedBy: String = "",
    val photographerName: String = "",
    val licenseInfo: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): PhotoItem = PhotoItem(
        id = photoId,
        title = photoTitle,
        photoUrl = photoUrl,
        thumbnailUrl = thumbnailUrl,
        downloadUrl = downloadUrl.ifBlank { photoUrl },
        category = category,
        sourceName = sourceName.ifBlank { "Admin Upload" },
        sourceType = PhotoSourceType.ADMIN_UPLOAD,
        photographerName = photographerName,
        licenseInfo = licenseInfo.ifBlank { "Curated by PhotoSearch Admin" },
        uploadDate = uploadDate,
        isTrending = isTrending,
        isPopular = isPopular,
        isFeatured = isFeatured
    )
}

@IgnoreExtraProperties
data class FirestoreCategory(
    @DocumentId val id: String = "",
    val name: String = "",
    val slug: String = "",
    val coverUrl: String = "",
    val sortOrder: Long = 0L,
    val isActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): CategoryItem = CategoryItem(
        id = id,
        name = name,
        slug = slug,
        coverUrl = coverUrl,
        sortOrder = sortOrder.toInt(),
        isRemote = true
    )
}

data class CategoryItem(
    val id: String,
    val name: String,
    val slug: String,
    val coverUrl: String,
    val sortOrder: Int,
    val isRemote: Boolean = false
)

@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val totalDownloads: Long = 0L,
    val totalFavourites: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class FavouritePhoto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val photoId: String = "",
    val photoTitle: String = "",
    val photoUrl: String = "",
    val thumbnailUrl: String = "",
    val downloadUrl: String = "",
    val category: String = "",
    val sourceName: String = "",
    val photographerName: String = "",
    val licenseInfo: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toDomain(): PhotoItem = PhotoItem(
        id = photoId,
        title = photoTitle,
        photoUrl = photoUrl,
        thumbnailUrl = thumbnailUrl,
        downloadUrl = downloadUrl.ifBlank { photoUrl },
        category = category,
        sourceName = sourceName,
        sourceType = when {
            sourceName.contains("Web", ignoreCase = true) -> PhotoSourceType.WEB_IMAGE
            sourceName.contains("Wallhaven", ignoreCase = true) -> PhotoSourceType.WALLHAVEN
            sourceName.contains("App", ignoreCase = true) -> PhotoSourceType.APP_STORE_LOGO
            sourceName.contains("Unsplash", ignoreCase = true) -> PhotoSourceType.UNSPLASH
            sourceName.contains("Pixabay", ignoreCase = true) -> PhotoSourceType.PIXABAY
            sourceName.contains("Wikimedia", ignoreCase = true) -> PhotoSourceType.WIKIMEDIA
            sourceName.contains("Openverse", ignoreCase = true) -> PhotoSourceType.OPENVERSE
            sourceName.contains("Admin", ignoreCase = true) -> PhotoSourceType.ADMIN_UPLOAD
            else -> PhotoSourceType.PICSUM
        },
        photographerName = photographerName,
        licenseInfo = licenseInfo.ifBlank { "Saved Favourite" }
    )
}

@IgnoreExtraProperties
data class DownloadRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val photoId: String = "",
    val photoTitle: String = "",
    val photoUrl: String = "",
    val thumbnailUrl: String = "",
    val downloadUrl: String = "",
    val localUri: String = "",
    val localPath: String = "",
    val category: String = "",
    val sourceName: String = "",
    val downloadedDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toDomain(): PhotoItem = PhotoItem(
        id = photoId,
        title = photoTitle,
        photoUrl = photoUrl,
        thumbnailUrl = thumbnailUrl,
        downloadUrl = downloadUrl.ifBlank { photoUrl },
        category = category,
        sourceName = sourceName,
        sourceType = when {
            sourceName.contains("Web", ignoreCase = true) -> PhotoSourceType.WEB_IMAGE
            sourceName.contains("Wallhaven", ignoreCase = true) -> PhotoSourceType.WALLHAVEN
            sourceName.contains("App", ignoreCase = true) -> PhotoSourceType.APP_STORE_LOGO
            sourceName.contains("Unsplash", ignoreCase = true) -> PhotoSourceType.UNSPLASH
            sourceName.contains("Pixabay", ignoreCase = true) -> PhotoSourceType.PIXABAY
            sourceName.contains("Wikimedia", ignoreCase = true) -> PhotoSourceType.WIKIMEDIA
            sourceName.contains("Openverse", ignoreCase = true) -> PhotoSourceType.OPENVERSE
            sourceName.contains("Admin", ignoreCase = true) -> PhotoSourceType.ADMIN_UPLOAD
            else -> PhotoSourceType.PICSUM
        },
        uploadDate = downloadedDate,
        localUri = localUri.ifBlank { null },
        licenseInfo = "Saved in $localPath"
    )
}

@IgnoreExtraProperties
data class AdminUser(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "moderator",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class AppSettingsDoc(
    @DocumentId val id: String = "",
    val privacyPolicyText: String = DEFAULT_PRIVACY_POLICY,
    val termsText: String = DEFAULT_TERMS,
    val aboutText: String = DEFAULT_ABOUT,
    val contactEmail: String = "support@photosearch.app",
    val bannerAdsEnabled: Boolean = true,
    val appOpenAdsEnabled: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val DEFAULT_PRIVACY_POLICY =
            "PhotoSearch respects your privacy. Google Sign-In is used solely to synchronize your favourite photos, download history, and profile preferences across sessions. Downloaded images are saved directly to Pictures/PhotoSearch on your device without scanning or accessing unrelated personal files."
        const val DEFAULT_TERMS =
            "All photographs displayed in PhotoSearch are sourced from authorized public photography APIs (Wikimedia Commons, Openverse, Unsplash, Pixabay) and administrator-curated collections. Please respect individual creator attributions and Creative Commons or Unsplash/Pixabay licensing terms for commercial or editorial reuse."
        const val DEFAULT_ABOUT =
            "PhotoSearch is a modern HD photo discovery and offline gallery saver. Search across millions of licensed photographs, organize your favourites, and download full-resolution wallpapers directly to your phone."

        fun defaultPayload(): Map<String, Any> = mapOf(
            "privacyPolicyText" to DEFAULT_PRIVACY_POLICY,
            "termsText" to DEFAULT_TERMS,
            "aboutText" to DEFAULT_ABOUT,
            "contactEmail" to "support@photosearch.app",
            "bannerAdsEnabled" to true,
            "appOpenAdsEnabled" to true,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

fun sanitizeFirestoreId(raw: String): String {
    val cleaned = raw.replace(Regex("[^a-zA-Z0-9_-]"), "_")
    return cleaned.take(120).ifBlank { "doc_${System.currentTimeMillis()}" }
}
