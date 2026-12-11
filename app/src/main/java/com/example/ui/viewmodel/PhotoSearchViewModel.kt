package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import coil.imageLoader
import com.example.PhotoSearchApp
import com.example.data.local.DownloadProgressState
import com.example.data.local.PhotoDownloadManager
import com.example.data.local.PreferencesManager
import com.example.data.model.AppSettingsDoc
import com.example.data.model.CategoryItem
import com.example.data.model.CuratedCatalog
import com.example.data.model.DownloadRecord
import com.example.data.model.FavouritePhoto
import com.example.data.model.PhotoItem
import com.example.data.model.UserProfile
import com.example.data.repository.HomePhotoSections
import com.example.data.repository.PhotoCatalogRepository
import com.example.data.repository.UserDataRepository
import com.example.ui.theme.ThemeMode
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class PhotoSearchViewModel(
    private val catalogRepo: PhotoCatalogRepository,
    private val userRepo: UserDataRepository,
    private val prefsManager: PreferencesManager,
    private val downloadManager: PhotoDownloadManager,
    private val currentUserId: String?,
    private val appContext: Context
) : ViewModel() {

    val isSignedIn: Boolean = currentUserId != null

    val themeMode: StateFlow<ThemeMode> = prefsManager.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemeMode.SYSTEM)

    val searchHistory: StateFlow<List<String>> = prefsManager.searchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Strictly auth-gate all Firestore observers: when currentUserId == null, use local/built-in flows
    val userProfile: StateFlow<UserProfile?> = (
        if (currentUserId != null) userRepo.observeUserProfile(currentUserId).catch { emit(null) }
        else flowOf(null)
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val favourites: StateFlow<List<FavouritePhoto>> = (
        if (currentUserId != null) userRepo.observeFavourites(currentUserId).catch { emit(emptyList()) }
        else prefsManager.guestFavouritesFlow
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val favouritePhotoIds: StateFlow<Set<String>> = favourites
        .map { list -> list.map { it.photoId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val downloads: StateFlow<List<DownloadRecord>> = (
        if (currentUserId != null) userRepo.observeDownloads(currentUserId).catch { emit(emptyList()) }
        else prefsManager.guestDownloadsFlow
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminPhotos: StateFlow<List<PhotoItem>> = (
        if (currentUserId != null) catalogRepo.observeAdminPhotos().catch { emit(emptyList()) }
        else flowOf(emptyList())
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val categories: StateFlow<List<CategoryItem>> = (
        if (currentUserId != null) catalogRepo.observeCategories().catch { emit(CuratedCatalog.defaultCategories) }
        else flowOf(CuratedCatalog.defaultCategories)
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CuratedCatalog.defaultCategories)

    val appSettings: StateFlow<AppSettingsDoc> = (
        if (currentUserId != null) catalogRepo.observeAppSettings().catch { emit(AppSettingsDoc()) }
        else flowOf(AppSettingsDoc())
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppSettingsDoc())

    private val _homeSectionsState = MutableStateFlow<UiState<HomePhotoSections>>(UiState.Loading)
    val homeSectionsState: StateFlow<UiState<HomePhotoSections>> = _homeSectionsState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearchResultsVisible = MutableStateFlow(false)
    val isSearchResultsVisible: StateFlow<Boolean> = _isSearchResultsVisible.asStateFlow()

    private val _searchResultsState = MutableStateFlow<UiState<List<PhotoItem>>>(UiState.Success(emptyList()))
    val searchResultsState: StateFlow<UiState<List<PhotoItem>>> = _searchResultsState.asStateFlow()

    private val _searchPage = MutableStateFlow(1)
    private val _isLoadingMoreSearch = MutableStateFlow(false)
    val isLoadingMoreSearch: StateFlow<Boolean> = _isLoadingMoreSearch.asStateFlow()

    private val _selectedCategory = MutableStateFlow<CategoryItem?>(null)
    val selectedCategory: StateFlow<CategoryItem?> = _selectedCategory.asStateFlow()

    private val _categoryPhotosState = MutableStateFlow<UiState<List<PhotoItem>>>(UiState.Loading)
    val categoryPhotosState: StateFlow<UiState<List<PhotoItem>>> = _categoryPhotosState.asStateFlow()

    private val _viewerPhoto = MutableStateFlow<PhotoItem?>(null)
    val viewerPhoto: StateFlow<PhotoItem?> = _viewerPhoto.asStateFlow()

    private val _downloadProgress = MutableStateFlow<DownloadProgressState>(DownloadProgressState.Idle)
    val downloadProgress: StateFlow<DownloadProgressState> = _downloadProgress.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _totalUsersCount = MutableStateFlow(0)
    val totalUsersCount: StateFlow<Int> = _totalUsersCount.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    private var realtimeSearchJob: Job? = null

    init {
        if (currentUserId != null) {
            viewModelScope.launch {
                userRepo.ensureUserProfile()
                val admin = catalogRepo.checkIsAdmin()
                _isAdmin.value = admin
                if (admin) {
                    _totalUsersCount.value = catalogRepo.getTotalUsersCount()
                }
            }
        }
        viewModelScope.launch {
            appSettings.collect { settings ->
                (appContext.applicationContext as? PhotoSearchApp)?.appOpenAdsEnabled =
                    settings.appOpenAdsEnabled
            }
        }
        loadHomeSections()
    }

    fun loadHomeSections() {
        viewModelScope.launch {
            _homeSectionsState.value = UiState.Loading
            runCatching {
                catalogRepo.fetchHomeSections()
            }.onSuccess { sections ->
                _homeSectionsState.value = UiState.Success(sections)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _homeSectionsState.value = UiState.Error(
                    err.localizedMessage ?: "Failed to load photos. Check your internet connection."
                )
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        realtimeSearchJob?.cancel()
        if (query.trim().length >= 3) {
            realtimeSearchJob = viewModelScope.launch {
                delay(450L)
                executeSearch(query = query, saveToHistory = false)
            }
        } else if (query.isBlank()) {
            _isSearchResultsVisible.value = false
            _searchResultsState.value = UiState.Success(emptyList())
        }
    }

    fun submitSearch(query: String = _searchQuery.value) {
        val clean = query.trim()
        if (clean.isBlank()) return
        _searchQuery.value = clean
        realtimeSearchJob?.cancel()
        viewModelScope.launch {
            executeSearch(query = clean, saveToHistory = true)
        }
    }

    fun clearSearchMode() {
        realtimeSearchJob?.cancel()
        _searchQuery.value = ""
        _isSearchResultsVisible.value = false
        _searchResultsState.value = UiState.Success(emptyList())
    }

    private suspend fun executeSearch(query: String, saveToHistory: Boolean) {
        _isSearchResultsVisible.value = true
        _searchPage.value = 1
        _searchResultsState.value = UiState.Loading
        if (saveToHistory) {
            prefsManager.addSearchHistory(query)
        }
        runCatching {
            val matchingAdmin = adminPhotos.value.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.category.contains(query, ignoreCase = true)
            }
            val apiPhotos = catalogRepo.searchPhotos(query, page = 1)
            (matchingAdmin + apiPhotos).distinctBy { it.photoUrl }
        }.onSuccess { photos ->
            _searchResultsState.value = UiState.Success(photos)
        }.onFailure { err ->
            if (err is CancellationException) throw err
            _searchResultsState.value = UiState.Error(
                err.localizedMessage ?: "Search failed. Please try again."
            )
        }
    }

    fun loadMoreSearchResults() {
        val query = _searchQuery.value.trim()
        if (query.isBlank() || _isLoadingMoreSearch.value) return
        val current = (_searchResultsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _isLoadingMoreSearch.value = true
            val nextPage = _searchPage.value + 1
            runCatching {
                catalogRepo.searchPhotos(query, page = nextPage)
            }.onSuccess { more ->
                _searchPage.value = nextPage
                _searchResultsState.value = UiState.Success((current + more).distinctBy { it.photoUrl })
            }
            _isLoadingMoreSearch.value = false
        }
    }

    fun openCategory(category: CategoryItem) {
        _selectedCategory.value = category
        viewModelScope.launch {
            _categoryPhotosState.value = UiState.Loading
            runCatching {
                val matchingAdmin = adminPhotos.value.filter {
                    it.category.equals(category.name, ignoreCase = true)
                }
                val apiPhotos = catalogRepo.searchPhotos(category.slug.ifBlank { category.name }, page = 1)
                (matchingAdmin + apiPhotos).distinctBy { it.photoUrl }
            }.onSuccess { photos ->
                _categoryPhotosState.value = UiState.Success(photos)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _categoryPhotosState.value = UiState.Error(
                    err.localizedMessage ?: "Unable to load ${category.name} photos."
                )
            }
        }
    }

    fun closeCategory() {
        _selectedCategory.value = null
    }

    fun openPhotoViewer(photo: PhotoItem) {
        _downloadProgress.value = DownloadProgressState.Idle
        _viewerPhoto.value = photo
    }

    fun closePhotoViewer() {
        _viewerPhoto.value = null
        _downloadProgress.value = DownloadProgressState.Idle
    }

    fun toggleFavourite(photo: PhotoItem) {
        viewModelScope.launch {
            val isCurrentlyFav = favouritePhotoIds.value.contains(photo.id)
            if (currentUserId != null) {
                val result = if (isCurrentlyFav) {
                    userRepo.removeFavourite(photo.id)
                } else {
                    userRepo.addFavourite(photo)
                }
                result.onSuccess {
                    _statusBannerMessage.value =
                        if (isCurrentlyFav) "Removed from Favourites" else "Saved to Favourites"
                }.onFailure { err ->
                    _statusBannerMessage.value = err.localizedMessage ?: "Could not update favourite"
                }
            } else {
                if (isCurrentlyFav) {
                    prefsManager.removeGuestFavourite(photo.id)
                    _statusBannerMessage.value = "Removed from Favourites"
                } else {
                    prefsManager.addGuestFavourite(photo)
                    _statusBannerMessage.value = "Saved to Favourites"
                }
            }
        }
    }

    fun downloadPhoto(photo: PhotoItem) {
        viewModelScope.launch {
            downloadManager.downloadToGallery(photo).collect { state ->
                _downloadProgress.value = state
                if (state is DownloadProgressState.Success) {
                    if (currentUserId != null) {
                        userRepo.recordDownload(photo, state.localUri, state.localPath)
                    } else {
                        prefsManager.addGuestDownload(photo, state.localUri, state.localPath)
                    }
                    _statusBannerMessage.value = "Saved to ${state.localPath}"
                } else if (state is DownloadProgressState.Error) {
                    _statusBannerMessage.value = state.message
                }
            }
        }
    }

    fun isLocalAvailable(localUri: String?): Boolean =
        downloadManager.isLocalUriAvailable(localUri)

    fun sharePhoto(photo: PhotoItem) {
        viewModelScope.launch {
            downloadManager.sharePhoto(photo)
        }
    }

    fun deleteDownloadRecord(downloadId: String) {
        viewModelScope.launch {
            if (currentUserId != null) {
                userRepo.deleteDownloadRecord(downloadId).onSuccess {
                    _statusBannerMessage.value = "Removed from download history"
                }
            } else {
                prefsManager.removeGuestDownload(downloadId)
                _statusBannerMessage.value = "Removed from download history"
            }
        }
    }

    fun clearDownloadHistory() {
        viewModelScope.launch {
            if (currentUserId != null) {
                userRepo.clearDownloadHistory().onSuccess {
                    _statusBannerMessage.value = "Download history cleared"
                }
            } else {
                prefsManager.clearGuestDownloads()
                _statusBannerMessage.value = "Download history cleared"
            }
        }
    }

    fun removeSearchHistoryItem(query: String) {
        viewModelScope.launch {
            prefsManager.removeSearchHistoryItem(query)
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            prefsManager.clearSearchHistory()
            _statusBannerMessage.value = "Search history cleared"
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            prefsManager.setThemeMode(mode)
        }
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun clearImageCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val loader = appContext.imageLoader
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
            }
            _statusBannerMessage.value = "Image cache cleared"
        }
    }

    // --- ADMIN ACTIONS (Require signed-in admin) ---
    fun refreshAdminStats() {
        if (currentUserId == null) return
        viewModelScope.launch {
            val admin = catalogRepo.checkIsAdmin()
            _isAdmin.value = admin
            if (admin) {
                _totalUsersCount.value = catalogRepo.getTotalUsersCount()
            }
        }
    }

    fun adminSavePhoto(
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
        isFeatured: Boolean,
        onComplete: (Boolean, String) -> Unit
    ) {
        if (currentUserId == null) {
            onComplete(false, "Please sign in as an administrator first")
            return
        }
        viewModelScope.launch {
            catalogRepo.uploadOrUpdatePhoto(
                existingId = existingId,
                title = title,
                photoUrl = photoUrl,
                thumbnailUrl = thumbnailUrl,
                downloadUrl = downloadUrl,
                category = category,
                sourceName = sourceName,
                photographerName = photographerName,
                licenseInfo = licenseInfo,
                isTrending = isTrending,
                isPopular = isPopular,
                isFeatured = isFeatured
            ).onSuccess {
                onComplete(true, if (existingId == null) "Photo published" else "Photo updated")
            }.onFailure { err ->
                onComplete(false, err.localizedMessage ?: "Failed to save photo")
            }
        }
    }

    fun adminDeletePhoto(photoId: String) {
        if (currentUserId == null) return
        viewModelScope.launch {
            catalogRepo.deletePhoto(photoId).onSuccess {
                _statusBannerMessage.value = "Photo deleted"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Failed to delete photo"
            }
        }
    }

    fun adminAddCategory(name: String, coverUrl: String, onComplete: (Boolean, String) -> Unit) {
        if (currentUserId == null) {
            onComplete(false, "Please sign in as an administrator first")
            return
        }
        viewModelScope.launch {
            val nextOrder = (categories.value.maxOfOrNull { it.sortOrder } ?: 18) + 1
            catalogRepo.addCategory(name, coverUrl, nextOrder).onSuccess {
                onComplete(true, "Category '$name' added")
            }.onFailure { err ->
                onComplete(false, err.localizedMessage ?: "Failed to add category")
            }
        }
    }

    fun adminDeleteCategory(categoryId: String) {
        if (currentUserId == null) return
        viewModelScope.launch {
            catalogRepo.deleteCategory(categoryId).onSuccess {
                _statusBannerMessage.value = "Category deleted"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Failed to delete category"
            }
        }
    }

    fun adminUpdateSettings(settings: AppSettingsDoc, onComplete: (Boolean, String) -> Unit) {
        if (currentUserId == null) {
            onComplete(false, "Please sign in as an administrator first")
            return
        }
        viewModelScope.launch {
            catalogRepo.updateAppSettings(settings).onSuccess {
                onComplete(true, "App settings updated")
            }.onFailure { err ->
                onComplete(false, err.localizedMessage ?: "Failed to update settings")
            }
        }
    }

    fun clearStatusBanner() {
        _statusBannerMessage.value = null
    }

    companion object {
        fun factory(
            context: Context,
            databaseId: String,
            currentUserId: String?
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val appCtx = context.applicationContext
                val db = FirebaseFirestore.getInstance(databaseId)
                return PhotoSearchViewModel(
                    catalogRepo = PhotoCatalogRepository(db),
                    userRepo = UserDataRepository(db),
                    prefsManager = PreferencesManager(appCtx),
                    downloadManager = PhotoDownloadManager(appCtx),
                    currentUserId = currentUserId,
                    appContext = appCtx
                ) as T
            }
        }
    }
}
