package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AppSettingsDoc
import com.example.data.model.CategoryItem
import com.example.data.model.PhotoItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    isSignedIn: Boolean,
    isAdmin: Boolean,
    adminPhotos: List<PhotoItem>,
    categories: List<CategoryItem>,
    totalUsersCount: Int,
    appSettings: AppSettingsDoc,
    onRefreshStats: () -> Unit,
    onSignIn: () -> Unit,
    onSavePhoto: (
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
    ) -> Unit,
    onDeletePhoto: (String) -> Unit,
    onAddCategory: (String, String, (Boolean, String) -> Unit) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onUpdateAppSettings: (AppSettingsDoc, (Boolean, String) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    LaunchedEffect(isSignedIn) {
        if (isSignedIn) onRefreshStats()
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingPhoto by remember { mutableStateOf<PhotoItem?>(null) }
    var showPhotoDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Panel", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("admin_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            if (isAdmin && (selectedTab == 0 || selectedTab == 1)) {
                FloatingActionButton(
                    onClick = {
                        if (selectedTab == 0) {
                            editingPhoto = null
                            showPhotoDialog = true
                        } else {
                            showCategoryDialog = true
                        }
                    },
                    modifier = Modifier.testTag("admin_fab_add")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add item")
                }
            }
        }
    ) { innerPadding ->
        if (!isAdmin) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(shape = RoundedCornerShape(22.dp)) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Administrator Access Required",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isSignedIn) {
                                "Only authorized administrators in the Firebase 'admins' collection or the verified project owner can upload, edit, or manage photos and categories."
                            } else {
                                "Sign in with an authorized administrator Google account to upload, edit, or manage photos and categories."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        if (!isSignedIn) {
                            Button(
                                onClick = onSignIn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_sign_in_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Sign in with Google")
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = onBack) {
                                Text("Return to Profile")
                            }
                        } else {
                            Button(onClick = onBack) {
                                Text("Return to Profile")
                            }
                        }
                    }
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Admin Stats Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminStatChip(
                    icon = Icons.Rounded.PhotoLibrary,
                    label = "Admin Photos",
                    value = adminPhotos.size.toString(),
                    modifier = Modifier.weight(1f)
                )
                AdminStatChip(
                    icon = Icons.Rounded.Category,
                    label = "Categories",
                    value = categories.size.toString(),
                    modifier = Modifier.weight(1f)
                )
                AdminStatChip(
                    icon = Icons.Rounded.People,
                    label = "Total Users",
                    value = totalUsersCount.toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            if (!feedbackBanner.isNullOrBlank()) {
                Text(
                    text = feedbackBanner!!,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Photos") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Categories") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Config") })
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (adminPhotos.isEmpty()) {
                            item {
                                Text(
                                    text = "No admin-uploaded photos yet. Tap + to publish an HD photo URL to Trending, Popular, or Featured.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                        items(adminPhotos, key = { it.id }) { photo ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = photo.thumbnailUrl.ifBlank { photo.photoUrl },
                                        contentDescription = photo.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = photo.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${photo.category} • ${photo.sourceName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val flags = buildList {
                                            if (photo.isTrending) add("Trending")
                                            if (photo.isPopular) add("Popular")
                                            if (photo.isFeatured) add("Featured")
                                        }.joinToString(" · ")
                                        if (flags.isNotBlank()) {
                                            Text(
                                                text = flags,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    IconButton(onClick = {
                                        editingPhoto = photo
                                        showPhotoDialog = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Photo")
                                    }
                                    IconButton(onClick = { onDeletePhoto(photo.id) }) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Delete Photo",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(categories, key = { it.id }) { cat ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = cat.coverUrl,
                                        contentDescription = cat.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = if (cat.isRemote) "Firestore Category" else "Built-in Category",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (cat.isRemote) {
                                        IconButton(onClick = { onDeleteCategory(cat.id) }) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Delete Category",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    var contactEmail by remember(appSettings) { mutableStateOf(appSettings.contactEmail) }
                    var bannerEnabled by remember(appSettings) { mutableStateOf(appSettings.bannerAdsEnabled) }
                    var appOpenEnabled by remember(appSettings) { mutableStateOf(appSettings.appOpenAdsEnabled) }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Card(shape = RoundedCornerShape(18.dp)) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "AdMob & App Settings",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Home Banner Ads Enabled")
                                        Switch(checked = bannerEnabled, onCheckedChange = { bannerEnabled = it })
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("App Open Ads Enabled")
                                        Switch(checked = appOpenEnabled, onCheckedChange = { appOpenEnabled = it })
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    OutlinedTextField(
                                        value = contactEmail,
                                        onValueChange = { contactEmail = it },
                                        label = { Text("Support Contact Email") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(
                                        onClick = {
                                            onUpdateAppSettings(
                                                appSettings.copy(
                                                    contactEmail = contactEmail,
                                                    bannerAdsEnabled = bannerEnabled,
                                                    appOpenAdsEnabled = appOpenEnabled
                                                )
                                            ) { _, msg -> feedbackBanner = msg }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Save Configuration")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPhotoDialog) {
        PhotoEditorDialog(
            initial = editingPhoto,
            categories = categories.map { it.name },
            onDismiss = { showPhotoDialog = false },
            onSave = { title, url, thumb, dlUrl, cat, src, photographer, license, trending, popular, featured ->
                onSavePhoto(
                    editingPhoto?.id,
                    title,
                    url,
                    thumb,
                    dlUrl,
                    cat,
                    src,
                    photographer,
                    license,
                    trending,
                    popular,
                    featured
                ) { ok, msg ->
                    feedbackBanner = msg
                    if (ok) showPhotoDialog = false
                }
            }
        )
    }

    if (showCategoryDialog) {
        var catName by remember { mutableStateOf("") }
        var catCover by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text("Add Photo Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = catName,
                        onValueChange = { catName = it },
                        label = { Text("Category Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = catCover,
                        onValueChange = { catCover = it },
                        label = { Text("Cover HTTPS URL (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddCategory(catName, catCover) { ok, msg ->
                            feedbackBanner = msg
                            if (ok) showCategoryDialog = false
                        }
                    }
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCategoryDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AdminStatChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PhotoEditorDialog(
    initial: PhotoItem?,
    categories: List<String>,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        url: String,
        thumb: String,
        dlUrl: String,
        category: String,
        sourceName: String,
        photographer: String,
        license: String,
        isTrending: Boolean,
        isPopular: Boolean,
        isFeatured: Boolean
    ) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var url by remember { mutableStateOf(initial?.photoUrl.orEmpty()) }
    var thumb by remember { mutableStateOf(initial?.thumbnailUrl.orEmpty()) }
    var dlUrl by remember { mutableStateOf(initial?.downloadUrl.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: categories.firstOrNull() ?: "Nature") }
    var sourceName by remember { mutableStateOf(initial?.sourceName ?: "Admin Upload") }
    var photographer by remember { mutableStateOf(initial?.photographerName.orEmpty()) }
    var license by remember { mutableStateOf(initial?.licenseInfo ?: "Authorized Admin Upload") }
    var isTrending by remember { mutableStateOf(initial?.isTrending ?: true) }
    var isPopular by remember { mutableStateOf(initial?.isPopular ?: false) }
    var isFeatured by remember { mutableStateOf(initial?.isFeatured ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Upload / Add Photo" else "Edit Photo") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(380.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Photo Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Photo HTTPS URL*") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = thumb,
                        onValueChange = { thumb = it },
                        label = { Text("Thumbnail HTTPS URL (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = dlUrl,
                        onValueChange = { dlUrl = it },
                        label = { Text("HD Download URL (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = sourceName,
                        onValueChange = { sourceName = it },
                        label = { Text("Source Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = photographer,
                        onValueChange = { photographer = it },
                        label = { Text("Photographer") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isTrending,
                            onClick = { isTrending = !isTrending },
                            label = { Text("Trending") }
                        )
                        FilterChip(
                            selected = isPopular,
                            onClick = { isPopular = !isPopular },
                            label = { Text("Popular") }
                        )
                        FilterChip(
                            selected = isFeatured,
                            onClick = { isFeatured = !isFeatured },
                            label = { Text("Featured") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(title, url, thumb, dlUrl, category, sourceName, photographer, license, isTrending, isPopular, isFeatured)
                }
            ) {
                Text("Publish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
