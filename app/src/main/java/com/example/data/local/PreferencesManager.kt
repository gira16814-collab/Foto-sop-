package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.DownloadRecord
import com.example.data.model.FavouritePhoto
import com.example.data.model.PhotoItem
import com.example.ui.theme.ThemeMode
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "photosearch_prefs")

data class LocalFavouriteDto(
    val id: String = "",
    val photoId: String = "",
    val photoTitle: String = "",
    val photoUrl: String = "",
    val thumbnailUrl: String = "",
    val downloadUrl: String = "",
    val category: String = "",
    val sourceName: String = "",
    val photographerName: String = "",
    val licenseInfo: String = ""
) {
    fun toFavouritePhoto(): FavouritePhoto = FavouritePhoto(
        id = id,
        userId = "guest",
        photoId = photoId,
        photoTitle = photoTitle,
        photoUrl = photoUrl,
        thumbnailUrl = thumbnailUrl,
        downloadUrl = downloadUrl,
        category = category,
        sourceName = sourceName,
        photographerName = photographerName,
        licenseInfo = licenseInfo
    )
}

data class LocalDownloadDto(
    val id: String = "",
    val photoId: String = "",
    val photoTitle: String = "",
    val photoUrl: String = "",
    val thumbnailUrl: String = "",
    val downloadUrl: String = "",
    val localUri: String = "",
    val localPath: String = "",
    val category: String = "",
    val sourceName: String = "",
    val downloadedDate: String = ""
) {
    fun toDownloadRecord(): DownloadRecord = DownloadRecord(
        id = id,
        userId = "guest",
        photoId = photoId,
        photoTitle = photoTitle,
        photoUrl = photoUrl,
        thumbnailUrl = thumbnailUrl,
        downloadUrl = downloadUrl,
        localUri = localUri,
        localPath = localPath,
        category = category,
        sourceName = sourceName,
        downloadedDate = downloadedDate
    )
}

class PreferencesManager(private val context: Context) {

    private val themeKey = stringPreferencesKey("theme_mode")
    private val searchHistoryKey = stringPreferencesKey("search_history_csv")
    private val lastAppOpenAdTimeKey = longPreferencesKey("last_app_open_ad_ms")
    private val guestFavouritesKey = stringPreferencesKey("guest_favourites_json")
    private val guestDownloadsKey = stringPreferencesKey("guest_downloads_json")

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val favListType = Types.newParameterizedType(List::class.java, LocalFavouriteDto::class.java)
    private val favAdapter = moshi.adapter<List<LocalFavouriteDto>>(favListType)
    private val dlListType = Types.newParameterizedType(List::class.java, LocalDownloadDto::class.java)
    private val dlAdapter = moshi.adapter<List<LocalDownloadDto>>(dlListType)

    val themeModeFlow: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        when (prefs[themeKey]) {
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            ThemeMode.DARK.name -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    val searchHistoryFlow: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[searchHistoryKey].orEmpty()
        if (raw.isBlank()) emptyList()
        else raw.split("||").map { it.trim() }.filter { it.isNotBlank() }
    }

    val guestFavouritesFlow: Flow<List<FavouritePhoto>> = context.dataStore.data.map { prefs ->
        val json = prefs[guestFavouritesKey].orEmpty()
        if (json.isBlank()) emptyList()
        else runCatching { favAdapter.fromJson(json).orEmpty().map { it.toFavouritePhoto() } }
            .getOrElse { emptyList() }
    }

    val guestDownloadsFlow: Flow<List<DownloadRecord>> = context.dataStore.data.map { prefs ->
        val json = prefs[guestDownloadsKey].orEmpty()
        if (json.isBlank()) emptyList()
        else runCatching { dlAdapter.fromJson(json).orEmpty().map { it.toDownloadRecord() } }
            .getOrElse { emptyList() }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[themeKey] = mode.name
        }
    }

    suspend fun addSearchHistory(query: String) {
        val clean = query.trim().replace("||", " ")
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[searchHistoryKey].orEmpty()
                .split("||")
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
            val updated = (listOf(clean) + current).take(20)
            prefs[searchHistoryKey] = updated.joinToString("||")
        }
    }

    suspend fun removeSearchHistoryItem(query: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[searchHistoryKey].orEmpty()
                .split("||")
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.equals(query, ignoreCase = true) }
            prefs[searchHistoryKey] = current.joinToString("||")
        }
    }

    suspend fun clearSearchHistory() {
        context.dataStore.edit { prefs ->
            prefs.remove(searchHistoryKey)
        }
    }

    suspend fun addGuestFavourite(photo: PhotoItem) {
        context.dataStore.edit { prefs ->
            val current = runCatching {
                favAdapter.fromJson(prefs[guestFavouritesKey].orEmpty()).orEmpty()
            }.getOrElse { emptyList() }.filterNot { it.photoId == photo.id }

            val entry = LocalFavouriteDto(
                id = "guest_fav_${photo.id}",
                photoId = photo.id,
                photoTitle = photo.title,
                photoUrl = photo.photoUrl,
                thumbnailUrl = photo.thumbnailUrl.ifBlank { photo.photoUrl },
                downloadUrl = photo.downloadUrl.ifBlank { photo.photoUrl },
                category = photo.category,
                sourceName = photo.sourceName,
                photographerName = photo.photographerName,
                licenseInfo = photo.licenseInfo
            )
            prefs[guestFavouritesKey] = favAdapter.toJson(listOf(entry) + current)
        }
    }

    suspend fun removeGuestFavourite(photoId: String) {
        context.dataStore.edit { prefs ->
            val current = runCatching {
                favAdapter.fromJson(prefs[guestFavouritesKey].orEmpty()).orEmpty()
            }.getOrElse { emptyList() }.filterNot { it.photoId == photoId }
            prefs[guestFavouritesKey] = favAdapter.toJson(current)
        }
    }

    suspend fun addGuestDownload(photo: PhotoItem, localUri: String, localPath: String) {
        val formattedDate = SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.US).format(Date())
        context.dataStore.edit { prefs ->
            val current = runCatching {
                dlAdapter.fromJson(prefs[guestDownloadsKey].orEmpty()).orEmpty()
            }.getOrElse { emptyList() }
            val entry = LocalDownloadDto(
                id = "guest_dl_${photo.id}_${System.currentTimeMillis()}",
                photoId = photo.id,
                photoTitle = photo.title,
                photoUrl = photo.photoUrl,
                thumbnailUrl = photo.thumbnailUrl.ifBlank { photo.photoUrl },
                downloadUrl = photo.downloadUrl.ifBlank { photo.photoUrl },
                localUri = localUri,
                localPath = localPath,
                category = photo.category,
                sourceName = photo.sourceName,
                downloadedDate = formattedDate
            )
            prefs[guestDownloadsKey] = dlAdapter.toJson(listOf(entry) + current)
        }
    }

    suspend fun removeGuestDownload(downloadId: String) {
        context.dataStore.edit { prefs ->
            val current = runCatching {
                dlAdapter.fromJson(prefs[guestDownloadsKey].orEmpty()).orEmpty()
            }.getOrElse { emptyList() }.filterNot { it.id == downloadId }
            prefs[guestDownloadsKey] = dlAdapter.toJson(current)
        }
    }

    suspend fun clearGuestDownloads() {
        context.dataStore.edit { prefs ->
            prefs.remove(guestDownloadsKey)
        }
    }

    suspend fun getLastAppOpenAdTime(): Long {
        return context.dataStore.data.first()[lastAppOpenAdTimeKey] ?: 0L
    }

    suspend fun setLastAppOpenAdTime(timestampMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[lastAppOpenAdTimeKey] = timestampMs
        }
    }
}
