package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ads.AdaptiveAdMobBanner
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutUser
import com.example.data.local.DownloadProgressState
import com.example.data.local.PreferencesManager
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.FavouritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PhotoViewerScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.PhotoSearchTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.PhotoSearchViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

enum class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    CATEGORIES("categories", "Categories", Icons.Filled.Category, Icons.Outlined.Category),
    FAVOURITES("favourites", "Favourites", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder),
    DOWNLOADS("downloads", "Downloads", Icons.Filled.DownloadDone, Icons.Outlined.DownloadDone),
    PROFILE("profile", "Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PhotoSearchRoot()
        }
    }
}

@Composable
fun PhotoSearchRoot() {
    val context = LocalContext.current
    val prefsManager = remember(context) { PreferencesManager(context.applicationContext) }
    val persistedTheme by prefsManager.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)

    var splashFinished by rememberSaveable { mutableStateOf(false) }
    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope
        )
    }

    var coldStartAdAttempted by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(splashFinished) {
        if (splashFinished && !coldStartAdAttempted) {
            coldStartAdAttempted = true
            val activity = context as? Activity
            val app = context.applicationContext as? PhotoSearchApp
            if (activity != null && app != null) {
                app.appOpenAdManager.showAdIfAvailable(
                    activity = activity,
                    enabled = app.appOpenAdsEnabled,
                    showWhenLoadedIfColdStart = true
                )
            }
        }
    }

    PhotoSearchTheme(themeMode = persistedTheme) {
        if (!splashFinished) {
            SplashScreen(onFinished = { splashFinished = true })
        } else {
            val uid = currentUser?.uid
            key(uid ?: "guest") {
                MainPhotoSearchApp(currentUserId = uid)
            }
        }
    }
}

@Composable
fun MainPhotoSearchApp(currentUserId: String?) {
    val context = LocalContext.current
    val databaseId = remember(context) { context.getString(R.string.firestore_database_id) }
    val viewModel: PhotoSearchViewModel = viewModel(
        key = currentUserId ?: "guest",
        factory = PhotoSearchViewModel.factory(context, databaseId, currentUserId)
    )

    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val triggerGoogleSignIn: () -> Unit = {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                scope.launch { snackbarHostState.showSnackbar("Signed in with Google") }
            },
            onAuthError = { errorMsg ->
                scope.launch { snackbarHostState.showSnackbar(errorMsg) }
            },
            scope = scope
        )
    }

    val homeSectionsState by viewModel.homeSectionsState.collectAsStateWithLifecycle()
    val adminPhotos by viewModel.adminPhotos.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val favouritePhotos by viewModel.favourites.collectAsStateWithLifecycle()
    val favouriteIds by viewModel.favouritePhotoIds.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isSearchResultsVisible by viewModel.isSearchResultsVisible.collectAsStateWithLifecycle()
    val searchResultsState by viewModel.searchResultsState.collectAsStateWithLifecycle()
    val isLoadingMoreSearch by viewModel.isLoadingMoreSearch.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val categoryPhotosState by viewModel.categoryPhotosState.collectAsStateWithLifecycle()
    val viewerPhoto by viewModel.viewerPhoto.collectAsStateWithLifecycle()
    val downloadProgress by viewModel.downloadProgress.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val totalUsersCount by viewModel.totalUsersCount.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBannerMessage.collectAsStateWithLifecycle()

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    var interstitialShownForCurrentDownload by remember { mutableStateOf(false) }

    val triggerDownloadWithAd: (com.example.data.model.PhotoItem) -> Unit = { photo ->
        viewModel.downloadPhoto(photo)
        val activity = context as? Activity
        val app = context.applicationContext as? PhotoSearchApp
        val shown = if (activity != null && app != null && !app.appOpenAdManager.isShowingAd) {
            app.interstitialAdManager.showAdIfAvailable(
                activity = activity,
                enabled = appSettings.bannerAdsEnabled,
                bypassCooldown = true
            )
        } else {
            false
        }
        interstitialShownForCurrentDownload = shown
    }

    LaunchedEffect(downloadProgress) {
        if (downloadProgress is DownloadProgressState.Success && !interstitialShownForCurrentDownload) {
            val activity = context as? Activity
            val app = context.applicationContext as? PhotoSearchApp
            if (activity != null && app != null && !app.appOpenAdManager.isShowingAd) {
                val shown = app.interstitialAdManager.showAdIfAvailable(
                    activity = activity,
                    enabled = appSettings.bannerAdsEnabled,
                    bypassCooldown = true
                )
                if (shown) interstitialShownForCurrentDownload = true
            }
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(BottomTab.HOME) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAdminPanel by rememberSaveable { mutableStateOf(false) }
    var photoViewCloseCount by rememberSaveable { mutableIntStateOf(0) }

    val useNavigationRail = LocalConfiguration.current.screenWidthDp >= 600

    val activeViewerPhoto = viewerPhoto
    if (activeViewerPhoto != null) {
        PhotoViewerScreen(
            photo = activeViewerPhoto,
            isFavourite = favouriteIds.contains(activeViewerPhoto.id),
            isOfflineAvailable = viewModel.isLocalAvailable(activeViewerPhoto.localUri),
            downloadProgress = downloadProgress,
            onBack = {
                viewModel.closePhotoViewer()
                photoViewCloseCount++
                if (photoViewCloseCount % 3 == 2) {
                    val activity = context as? Activity
                    val app = context.applicationContext as? PhotoSearchApp
                    if (activity != null && app != null && !app.appOpenAdManager.isShowingAd) {
                        app.interstitialAdManager.showAdIfAvailable(
                            activity = activity,
                            enabled = appSettings.bannerAdsEnabled
                        )
                    }
                }
            },
            onDownload = { triggerDownloadWithAd(activeViewerPhoto) },
            onShare = { viewModel.sharePhoto(activeViewerPhoto) },
            onToggleFavourite = { viewModel.toggleFavourite(activeViewerPhoto) }
        )
        return
    }

    if (showSettings) {
        SettingsScreen(
            themeMode = themeMode,
            appSettings = appSettings,
            onSetThemeMode = { viewModel.setThemeMode(it) },
            onClearSearchHistory = { viewModel.clearSearchHistory() },
            onClearCache = { viewModel.clearImageCache() },
            onBack = { showSettings = false }
        )
        return
    }

    if (showAdminPanel) {
        AdminPanelScreen(
            isSignedIn = viewModel.isSignedIn,
            isAdmin = isAdmin,
            adminPhotos = adminPhotos,
            categories = categories,
            totalUsersCount = totalUsersCount,
            appSettings = appSettings,
            onRefreshStats = { viewModel.refreshAdminStats() },
            onSignIn = triggerGoogleSignIn,
            onSavePhoto = { id, title, url, thumb, dlUrl, cat, src, photog, lic, tr, pop, feat, cb ->
                viewModel.adminSavePhoto(id, title, url, thumb, dlUrl, cat, src, photog, lic, tr, pop, feat, cb)
            },
            onDeletePhoto = { viewModel.adminDeletePhoto(it) },
            onAddCategory = { name, cover, cb -> viewModel.adminAddCategory(name, cover, cb) },
            onDeleteCategory = { viewModel.adminDeleteCategory(it) },
            onUpdateAppSettings = { settings, cb -> viewModel.adminUpdateSettings(settings, cb) },
            onBack = { showAdminPanel = false }
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.statusBars,
        bottomBar = {
            if (!useNavigationRail) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AdaptiveAdMobBanner(enabled = appSettings.bannerAdsEnabled)
                    NavigationBar {
                        BottomTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(if (useNavigationRail) Modifier.navigationBarsPadding() else Modifier)
        ) {
            if (useNavigationRail) {
                NavigationRail {
                    BottomTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("rail_${tab.route}")
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                when (currentTab) {
                    BottomTab.HOME -> HomeScreen(
                        homeSectionsState = homeSectionsState,
                        adminPhotos = adminPhotos,
                        categories = categories,
                        favouriteIds = favouriteIds,
                        searchQuery = searchQuery,
                        isSearchResultsVisible = isSearchResultsVisible,
                        searchResultsState = searchResultsState,
                        isLoadingMoreSearch = isLoadingMoreSearch,
                        searchHistory = searchHistory,
                        bannerAdsEnabled = appSettings.bannerAdsEnabled,
                        isAdmin = isAdmin,
                        onSearchQueryChange = { viewModel.onSearchQueryChanged(it) },
                        onSubmitSearch = { viewModel.submitSearch(it) },
                        onClearSearchMode = { viewModel.clearSearchMode() },
                        onRemoveSearchHistory = { viewModel.removeSearchHistoryItem(it) },
                        onClearSearchHistory = { viewModel.clearSearchHistory() },
                        onLoadMoreSearch = { viewModel.loadMoreSearchResults() },
                        onCategoryClick = { cat ->
                            viewModel.openCategory(cat)
                            currentTab = BottomTab.CATEGORIES
                        },
                        onSeeAllCategories = { currentTab = BottomTab.CATEGORIES },
                        onPhotoClick = { viewModel.openPhotoViewer(it) },
                        onToggleFavourite = { viewModel.toggleFavourite(it) },
                        onRetryHome = { viewModel.loadHomeSections() },
                        onOpenAdminPanel = { showAdminPanel = true }
                    )

                    BottomTab.CATEGORIES -> CategoriesScreen(
                        categories = categories,
                        selectedCategory = selectedCategory,
                        categoryPhotosState = categoryPhotosState,
                        favouriteIds = favouriteIds,
                        onSelectCategory = { viewModel.openCategory(it) },
                        onCloseCategory = { viewModel.closeCategory() },
                        onPhotoClick = { viewModel.openPhotoViewer(it) },
                        onToggleFavourite = { viewModel.toggleFavourite(it) }
                    )

                    BottomTab.FAVOURITES -> FavouritesScreen(
                        favourites = favouritePhotos,
                        onOpenPhoto = { viewModel.openPhotoViewer(it) },
                        onRemoveFavourite = { viewModel.toggleFavourite(it) },
                        onDownloadPhoto = { triggerDownloadWithAd(it) },
                        onSharePhoto = { viewModel.sharePhoto(it) },
                        onExploreClick = { currentTab = BottomTab.HOME }
                    )

                    BottomTab.DOWNLOADS -> DownloadsScreen(
                        downloads = downloads,
                        isLocalAvailable = { viewModel.isLocalAvailable(it) },
                        onOpenPhoto = { viewModel.openPhotoViewer(it) },
                        onSharePhoto = { viewModel.sharePhoto(it) },
                        onDeleteRecord = { viewModel.deleteDownloadRecord(it) },
                        onClearAllHistory = { viewModel.clearDownloadHistory() },
                        onExploreClick = { currentTab = BottomTab.HOME }
                    )

                    BottomTab.PROFILE -> ProfileScreen(
                        isSignedIn = viewModel.isSignedIn,
                        userProfile = userProfile,
                        totalDownloads = maxOf(
                            downloads.size,
                            (userProfile?.totalDownloads ?: 0L).toInt()
                        ),
                        totalFavourites = favouritePhotos.size,
                        isAdmin = isAdmin,
                        appSettings = appSettings,
                        onOpenSettings = { showSettings = true },
                        onOpenAdminPanel = { showAdminPanel = true },
                        onSignIn = triggerGoogleSignIn,
                        onSignOut = {
                            signOutUser(credentialManager, scope)
                        }
                    )
                }
                }
                if (useNavigationRail) {
                    AdaptiveAdMobBanner(enabled = appSettings.bannerAdsEnabled)
                }
            }
        }
    }
}
