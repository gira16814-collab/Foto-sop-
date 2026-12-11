package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CategoryItem
import com.example.data.model.CuratedCatalog
import com.example.data.model.PhotoItem
import com.example.data.repository.HomePhotoSections
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PhotoCard
import com.example.ui.components.SectionHeader
import com.example.ui.viewmodel.UiState

@Composable
fun HomeScreen(
    homeSectionsState: UiState<HomePhotoSections>,
    adminPhotos: List<PhotoItem>,
    categories: List<CategoryItem>,
    favouriteIds: Set<String>,
    searchQuery: String,
    isSearchResultsVisible: Boolean,
    searchResultsState: UiState<List<PhotoItem>>,
    isLoadingMoreSearch: Boolean,
    searchHistory: List<String>,
    bannerAdsEnabled: Boolean,
    isAdmin: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onClearSearchMode: () -> Unit,
    onRemoveSearchHistory: (String) -> Unit,
    onClearSearchHistory: () -> Unit,
    onLoadMoreSearch: () -> Unit,
    onCategoryClick: (CategoryItem) -> Unit,
    onSeeAllCategories: () -> Unit,
    onPhotoClick: (PhotoItem) -> Unit,
    onToggleFavourite: (PhotoItem) -> Unit,
    onRetryHome: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var showSearchPanel by remember { mutableStateOf(false) }

    val filteredSuggestions = remember(searchQuery, categories) {
        val all = (CuratedCatalog.popularSearchSuggestions + categories.map { it.name }).distinct()
        if (searchQuery.isBlank()) all.take(10)
        else all.filter { it.contains(searchQuery.trim(), ignoreCase = true) }.take(8)
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Brand Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.img_launcher_emblem),
                            contentDescription = "PhotoSearch Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "PhotoSearch",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "HD Photos & Wallpapers",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isAdmin) {
                        FilledTonalButton(
                            onClick = onOpenAdminPanel,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("home_admin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = "Admin Panel",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Admin", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // 2. Search Bar + Search Button
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = {
                                showSearchPanel = true
                                onSearchQueryChange(it)
                            },
                            placeholder = { Text("Search any photo, app logo, game logo...") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = "Search")
                            },
                            trailingIcon = {
                                if (searchQuery.isNotBlank() || isSearchResultsVisible) {
                                    IconButton(
                                        onClick = {
                                            showSearchPanel = false
                                            onClearSearchMode()
                                            focusManager.clearFocus()
                                        },
                                        modifier = Modifier.testTag("clear_search_button")
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    showSearchPanel = false
                                    focusManager.clearFocus()
                                    onSubmitSearch(searchQuery)
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_input")
                        )

                        Button(
                            onClick = {
                                showSearchPanel = false
                                focusManager.clearFocus()
                                onSubmitSearch(searchQuery)
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("search_submit_button")
                        ) {
                            Text("Search")
                        }
                    }

                    // Search Suggestions & Search History Drawer
                    if (showSearchPanel || !isSearchResultsVisible) {
                        Spacer(modifier = Modifier.height(10.dp))
                        if (searchHistory.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Recent Searches",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = onClearSearchHistory,
                                    modifier = Modifier.testTag("clear_search_history_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteSweep,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Clear History", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(searchHistory, key = { "hist_$it" }) { item ->
                                    InputChip(
                                        selected = false,
                                        onClick = {
                                            showSearchPanel = false
                                            focusManager.clearFocus()
                                            onSubmitSearch(item)
                                        },
                                        label = { Text(item, maxLines = 1) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.History,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Remove $item",
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clickable { onRemoveSearchHistory(item) }
                                            )
                                        }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        // Popular / Filtered Suggestions
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filteredSuggestions, key = { "sug_$it" }) { suggestion ->
                                AssistChip(
                                    onClick = {
                                        showSearchPanel = false
                                        focusManager.clearFocus()
                                        onSubmitSearch(suggestion)
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.TrendingUp,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(suggestion) }
                                )
                            }
                        }
                    }
                }
            }

            // 3. SEARCH RESULTS VIEW vs HOME FEED
            if (isSearchResultsVisible) {
                item {
                    SectionHeader(
                        title = "Results for \"${searchQuery.trim()}\"",
                        subtitle = "Internet-wide search: web images, logos & HD photos",
                        actionLabel = "Back to Home",
                        onActionClick = onClearSearchMode
                    )
                }

                when (searchResultsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            EmptyStateView(
                                title = "Search Unavailable",
                                subtitle = searchResultsState.message,
                                actionText = "Retry Search",
                                onAction = { onSubmitSearch(searchQuery) }
                            )
                        }
                    }

                    is UiState.Success -> {
                        val photos = searchResultsState.data
                        if (photos.isEmpty()) {
                            item {
                                EmptyStateView(
                                    title = "No photos found",
                                    subtitle = "Try another keyword such as Nature, Space, Flowers, or Cars.",
                                    actionText = "Reset Search",
                                    onAction = onClearSearchMode
                                )
                            }
                        } else {
                            val rows = photos.chunked(2)
                            items(rows.size) { rowIdx ->
                                val rowPhotos = rows[rowIdx]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowPhotos.forEach { photo ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            PhotoCard(
                                                photo = photo,
                                                isFavourite = favouriteIds.contains(photo.id),
                                                onPhotoClick = { onPhotoClick(photo) },
                                                onToggleFavourite = { onToggleFavourite(photo) }
                                            )
                                        }
                                    }
                                    if (rowPhotos.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }

                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    FilledTonalButton(
                                        onClick = onLoadMoreSearch,
                                        enabled = !isLoadingMoreSearch,
                                        modifier = Modifier.testTag("load_more_search_button")
                                    ) {
                                        if (isLoadingMoreSearch) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        Text(if (isLoadingMoreSearch) "Loading..." else "Load More Photos")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // --- HOME FEED SECTIONS ---
                // Photo Categories Strip
                item {
                    Column {
                        SectionHeader(
                            title = "Photo Categories",
                            subtitle = "${categories.size} curated collections",
                            actionLabel = "All Categories",
                            onActionClick = onSeeAllCategories
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(categories, key = { it.id }) { cat ->
                                CategoryChipCard(
                                    category = cat,
                                    onClick = { onCategoryClick(cat) }
                                )
                            }
                        }
                    }
                }

                when (homeSectionsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator()
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        "Loading curated HD galleries...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            EmptyStateView(
                                title = "Couldn't load photo feed",
                                subtitle = homeSectionsState.message,
                                actionText = "Retry",
                                onAction = onRetryHome
                            )
                        }
                    }

                    is UiState.Success -> {
                        val sections = homeSectionsState.data
                        val trendingList = (adminPhotos.filter { it.isTrending } + sections.trending).distinctBy { it.photoUrl }
                        val featuredList = (adminPhotos.filter { it.isFeatured } + sections.featured).distinctBy { it.photoUrl }
                        val popularList = (adminPhotos.filter { it.isPopular } + sections.popular).distinctBy { it.photoUrl }
                        val latestList = (adminPhotos + sections.latest).distinctBy { it.photoUrl }

                        if (trendingList.isNotEmpty()) {
                            item {
                                HorizontalPhotoSection(
                                    title = "Trending Photos",
                                    subtitle = "Most searched right now",
                                    photos = trendingList,
                                    favouriteIds = favouriteIds,
                                    onPhotoClick = onPhotoClick,
                                    onToggleFavourite = onToggleFavourite
                                )
                            }
                        }

                        if (featuredList.isNotEmpty()) {
                            item {
                                HorizontalPhotoSection(
                                    title = "Featured Photos",
                                    subtitle = "Editor's standout picks",
                                    photos = featuredList,
                                    favouriteIds = favouriteIds,
                                    onPhotoClick = onPhotoClick,
                                    onToggleFavourite = onToggleFavourite,
                                    cardWidthDp = 220,
                                    aspectRatio = 1.25f
                                )
                            }
                        }

                        if (latestList.isNotEmpty()) {
                            item {
                                HorizontalPhotoSection(
                                    title = "Latest Photos",
                                    subtitle = "Freshly added high-resolution frames",
                                    photos = latestList,
                                    favouriteIds = favouriteIds,
                                    onPhotoClick = onPhotoClick,
                                    onToggleFavourite = onToggleFavourite
                                )
                            }
                        }

                        if (popularList.isNotEmpty()) {
                            item {
                                SectionHeader(
                                    title = "Popular Photos",
                                    subtitle = "Community favourites in HD",
                                    actionLabel = "Refresh",
                                    onActionClick = onRetryHome
                                )
                            }
                            val popularRows = popularList.chunked(2)
                            items(popularRows.size) { idx ->
                                val rowPhotos = popularRows[idx]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowPhotos.forEach { photo ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            PhotoCard(
                                                photo = photo,
                                                isFavourite = favouriteIds.contains(photo.id),
                                                onPhotoClick = { onPhotoClick(photo) },
                                                onToggleFavourite = { onToggleFavourite(photo) }
                                            )
                                        }
                                    }
                                    if (rowPhotos.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChipCard(
    category: CategoryItem,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .width(124.dp)
            .height(78.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("home_category_${category.name}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = category.coverUrl,
                contentDescription = category.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x22000000), Color(0xBB090D16))
                        )
                    )
            )
            Text(
                text = category.name,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            )
        }
    }
}

@Composable
private fun HorizontalPhotoSection(
    title: String,
    subtitle: String,
    photos: List<PhotoItem>,
    favouriteIds: Set<String>,
    onPhotoClick: (PhotoItem) -> Unit,
    onToggleFavourite: (PhotoItem) -> Unit,
    cardWidthDp: Int = 168,
    aspectRatio: Float = 0.78f
) {
    Column {
        SectionHeader(title = title, subtitle = subtitle)
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(photos, key = { "${title}_${it.id}" }) { photo ->
                PhotoCard(
                    photo = photo,
                    isFavourite = favouriteIds.contains(photo.id),
                    onPhotoClick = { onPhotoClick(photo) },
                    onToggleFavourite = { onToggleFavourite(photo) },
                    aspectRatio = aspectRatio,
                    modifier = Modifier.width(cardWidthDp.dp)
                )
            }
        }
    }
}
