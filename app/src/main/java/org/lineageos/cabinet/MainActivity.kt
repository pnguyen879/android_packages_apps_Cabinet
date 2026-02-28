package org.lineageos.cabinet

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.launch
import org.lineageos.cabinet.ui.theme.CabinetTheme
import java.io.File
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

class MainActivity : ComponentActivity() {
    private val viewModel: FileViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        checkPermissions()

        setContent {
            CabinetTheme {
                CabinetApp(
                    viewModel = viewModel, 
                    onNewWindow = { startNewWindow() },
                    onAddShortcut = { path -> addLauncherShortcut(path) },
                    onOpenFile = { file -> openFile(file) },
                    onFinish = { finish() }
                )
            }
        }
    }

    private fun openFile(file: FileModel) {
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", File(file.path))
            val extension = MimeTypeMap.getFileExtensionFromUrl(uri.toString())
            val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Open with"))
        } catch (e: Exception) {
            Toast.makeText(this, "Cannot open file: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startNewWindow() {
        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        startActivity(intent)
    }

    private fun addLauncherShortcut(path: String) {
        val shortcutManager = getSystemService(ShortcutManager::class.java)
        if (shortcutManager != null && shortcutManager.isRequestPinShortcutSupported) {
            val intent = Intent(this, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = path.toUri()
            }
            val name = path.substringAfterLast("/", getString(R.string.app_name))
            val pinShortcutInfo = ShortcutInfo.Builder(this, path)
                .setShortLabel(name)
                .setIcon(android.graphics.drawable.Icon.createWithResource(this, R.mipmap.ic_launcher))
                .setIntent(intent)
                .build()
            shortcutManager.requestPinShortcut(pinShortcutInfo, null)
        }
    }

    private fun checkPermissions() {
        if (!Environment.isExternalStorageManager()) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
            intent.data = "package:$packageName".toUri()
            startActivity(intent)
        }
    }
}

@Composable
fun CabinetApp(
    viewModel: FileViewModel, 
    onNewWindow: () -> Unit, 
    onAddShortcut: (String) -> Unit,
    onOpenFile: (FileModel) -> Unit,
    onFinish: () -> Unit
) {
    val currentPath by viewModel.currentPath.collectAsState()
    val files by viewModel.files.collectAsState()
    val selectedPaths by viewModel.selectedPaths.collectAsState()
    val showHidden by viewModel.showHiddenFiles.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showColorPickerDialog by remember { mutableStateOf<String?>(null) }
    var infoDialogText by remember { mutableStateOf<String?>(null) }
    var showJunkCleaner by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        if (isSearching) {
            isSearching = false
            viewModel.setSearchQuery("")
        } else if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else if (selectedPaths.isNotEmpty()) {
            viewModel.clearSelection()
        } else if (!viewModel.navigateBack()) {
            onFinish()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.internal_app_name),
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 28.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))
                
                DrawerItem("Recent", Icons.Rounded.History) { viewModel.showRecent(); scope.launch { drawerState.close() } }
                DrawerItem("Images", Icons.Rounded.Image) { viewModel.navigateToPath(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES).absolutePath); scope.launch { drawerState.close() } }
                DrawerItem("Videos", Icons.Rounded.Videocam) { viewModel.navigateToPath(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES).absolutePath); scope.launch { drawerState.close() } }
                DrawerItem("Audio", Icons.Rounded.AudioFile) { viewModel.navigateToPath(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC).absolutePath); scope.launch { drawerState.close() } }
                DrawerItem("Documents", Icons.Rounded.Description) { viewModel.navigateToPath(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS).absolutePath); scope.launch { drawerState.close() } }
                DrawerItem("Downloads", Icons.Rounded.Download) { viewModel.navigateToPath(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath); scope.launch { drawerState.close() } }
                DrawerItem(Build.MODEL, Icons.Rounded.Storage) { viewModel.navigateToPath(Environment.getExternalStorageDirectory().absolutePath); scope.launch { drawerState.close() } }
                
                Spacer(Modifier.weight(1f))
                HorizontalDivider(modifier = Modifier.padding(horizontal = 28.dp), color = MaterialTheme.colorScheme.outlineVariant)
                DrawerItem("Clean junk", Icons.Rounded.DeleteSweep) { showJunkCleaner = true; scope.launch { drawerState.close() } }
                Spacer(Modifier.height(16.dp))
            }
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                AnimatedContent(
                    targetState = isSearching,
                    transitionSpec = {
                        (slideInVertically { -it } + fadeIn()).togetherWith(slideOutVertically { -it } + fadeOut())
                            .using(SizeTransform(clip = false))
                    },
                    label = "TopBarAnimation"
                ) { searching ->
                    if (searching) {
                        SearchBar(
                            query = searchQuery,
                            onQueryChange = { viewModel.setSearchQuery(it) },
                            onBack = { 
                                isSearching = false
                                viewModel.setSearchQuery("")
                            }
                        )
                    } else {
                        val isSingleFolderSelected = selectedPaths.size == 1 && 
                                files.find { it.path == selectedPaths.first() }?.isDirectory == true

                        FileTopAppBar(
                            currentPath = currentPath,
                            selectedCount = selectedPaths.size,
                            showHidden = showHidden,
                            viewMode = viewMode,
                            isSingleFolderSelected = isSingleFolderSelected,
                            onMenuClick = { scope.launch { drawerState.open() } },
                            onNewWindow = onNewWindow,
                            onNewFolder = { showNewFolderDialog = true },
                            onSearch = { isSearching = true },
                            onSort = { viewModel.setSortOrder(it) },
                            onSelectAll = { viewModel.selectAll() },
                            onToggleHidden = { viewModel.toggleHiddenFiles() },
                            onAddShortcut = { currentPath?.let { onAddShortcut(it) } },
                            onSetViewMode = { viewModel.setViewMode(it) },
                            onSetColor = { showColorPickerDialog = selectedPaths.first() },
                            onGetInfo = {
                                if (selectedPaths.size == 1) {
                                    val selectedPath = selectedPaths.first()
                                    val file = files.find { it.path == selectedPath }
                                    if (file != null) infoDialogText = viewModel.getFileInfo(file)
                                } else if (selectedPaths.size > 1) {
                                    val selectedFiles = files.filter { it.path in selectedPaths }
                                    val totalSize = selectedFiles.sumOf { it.size }
                                    infoDialogText = "Items selected: ${selectedFiles.size}\nTotal size: ${formatFileSize(totalSize)}"
                                }
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                AnimatedContent(
                    targetState = Triple(currentPath, viewMode, files),
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(300)) + scaleIn(initialScale = 0.95f, animationSpec = tween(300)))
                            .togetherWith(fadeOut(animationSpec = tween(200)) + scaleOut(targetScale = 0.95f, animationSpec = tween(200)))
                    },
                    label = "ContentAnimation"
                ) { (path, mode, currentFiles) ->
                    FileContent(
                        files = currentFiles,
                        selectedPaths = selectedPaths,
                        viewMode = mode,
                        onFileClick = { file ->
                            if (selectedPaths.isNotEmpty()) {
                                viewModel.toggleSelection(file.path)
                            } else if (file.isDirectory) {
                                viewModel.navigateTo(file)
                            } else {
                                onOpenFile(file)
                                viewModel.navigateTo(file)
                            }
                        },
                        onFileLongClick = { viewModel.toggleSelection(it.path) }
                    )
                }
            }

            if (showNewFolderDialog) {
                NewFolderDialog(onDismiss = { showNewFolderDialog = false }) { name ->
                    if (viewModel.createFolder(name)) showNewFolderDialog = false
                }
            }

            showColorPickerDialog?.let { path ->
                FolderColorPickerDialog(onDismiss = { showColorPickerDialog = null }) { color ->
                    viewModel.setFolderColor(path, color)
                    viewModel.clearSelection()
                    showColorPickerDialog = null
                }
            }

            if (showJunkCleaner) {
                JunkCleanerDialog(viewModel, onDismiss = { showJunkCleaner = false })
            }

            infoDialogText?.let { info ->
                InfoDialog(info = info, onDismiss = { infoDialogText = null })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchBar(query: String, onQueryChange: (String) -> Unit, onBack: () -> Unit) {
    val keyboardController = LocalSoftwareKeyboardController.current
    TopAppBar(
        title = {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(end = 16.dp),
                placeholder = { Text("Search files...") },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Clear, "Clear search")
                        }
                    }
                }
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.Close, "Back")
            }
        }
    )
}

@Composable
fun JunkCleanerDialog(viewModel: FileViewModel, onDismiss: () -> Unit) {
    var scanning by remember { mutableStateOf(true) }
    var junkFiles by remember { mutableStateOf<List<String>>(emptyList()) }
    var totalSize by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        viewModel.scanJunk { size, files ->
            totalSize = size
            junkFiles = files
            scanning = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Junk Cleaner", fontWeight = FontWeight.Bold) },
        text = {
            if (scanning) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                    CircularProgressIndicator(strokeWidth = 3.dp)
                    Spacer(Modifier.height(24.dp))
                    Text("Scanning storage...", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Text("Found ${junkFiles.size} temporary files occupying ${formatFileSize(totalSize)}. Would you like to remove them?", style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            if (!scanning && junkFiles.isNotEmpty()) {
                TextButton(onClick = {
                    viewModel.cleanJunk(junkFiles) { onDismiss() }
                }) { Text("Clean Now", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
fun DrawerItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        selected = false,
        onClick = onClick,
        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp)) },
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
        shape = RoundedCornerShape(100.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileTopAppBar(
    currentPath: String?,
    selectedCount: Int,
    showHidden: Boolean,
    viewMode: ViewMode,
    isSingleFolderSelected: Boolean,
    onMenuClick: () -> Unit,
    onNewWindow: () -> Unit,
    onNewFolder: () -> Unit,
    onSearch: () -> Unit,
    onSort: (SortOrder) -> Unit,
    onSelectAll: () -> Unit,
    onToggleHidden: () -> Unit,
    onAddShortcut: () -> Unit,
    onSetViewMode: (ViewMode) -> Unit,
    onSetColor: () -> Unit,
    onGetInfo: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showViewMenu by remember { mutableStateOf(false) }

    TopAppBar(
        title = {
            val title = when {
                selectedCount > 0 -> "$selectedCount selected"
                currentPath == null -> "Recent"
                currentPath == Environment.getExternalStorageDirectory().absolutePath -> Build.MODEL
                else -> currentPath.substringAfterLast("/")
            }
            Text(text = title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
        },
        navigationIcon = {
            IconButton(onClick = onMenuClick) {
                Icon(Icons.Rounded.Menu, contentDescription = "Menu")
            }
        },
        actions = {
            if (selectedCount == 0) {
                IconButton(onClick = onSearch) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search")
                }
            }
            IconButton(onClick = { showViewMenu = true }) {
                Icon(
                    imageVector = if (viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                    contentDescription = "View mode"
                )
            }
            DropdownMenu(expanded = showViewMenu, onDismissRequest = { showViewMenu = false }) {
                DropdownMenuItem(text = { Text("List") }, onClick = { onSetViewMode(ViewMode.LIST); showViewMenu = false }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ViewList, null) })
                DropdownMenuItem(text = { Text("Tiles") }, onClick = { onSetViewMode(ViewMode.TILES); showViewMenu = false }, leadingIcon = { Icon(Icons.Rounded.GridView, null) })
            }

            IconButton(onClick = { showMenu = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "More")
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                if (selectedCount == 0) {
                    if (currentPath != null) {
                        DropdownMenuItem(text = { Text("New folder") }, onClick = { onNewFolder(); showMenu = false }, leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) } )
                    }
                } else {
                    DropdownMenuItem(text = { Text("Get info") }, onClick = { onGetInfo(); showMenu = false }, leadingIcon = { Icon(Icons.Rounded.Info, null) } )
                    if (isSingleFolderSelected) {
                        DropdownMenuItem(text = { Text("Folder color") }, onClick = { onSetColor(); showMenu = false }, leadingIcon = { Icon(Icons.Rounded.Palette, null) } )
                    }
                }
                DropdownMenuItem(text = { Text("New window") }, onClick = { onNewWindow(); showMenu = false }, leadingIcon = { Icon(Icons.Rounded.Window, null) } )
                DropdownMenuItem(text = { Text("Select all") }, onClick = { onSelectAll(); showMenu = false }, leadingIcon = { Icon(Icons.Rounded.CheckCircle, null) } )
                DropdownMenuItem(text = { Text("Sort by...") }, onClick = { showSortMenu = true; showMenu = false }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Sort, null) } )
                DropdownMenuItem(text = { Text(if (showHidden) "Hide hidden files" else "Show hidden files") }, onClick = { onToggleHidden(); showMenu = false }, leadingIcon = { Icon(if (showHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null) } )
                if (currentPath != null) {
                    DropdownMenuItem(text = { Text("Add to Home screen") }, onClick = { onAddShortcut(); showMenu = false } )
                }
            }
            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                DropdownMenuItem(text = { Text("Name") }, onClick = { onSort(SortOrder.NAME); showSortMenu = false })
                DropdownMenuItem(text = { Text("Date modified") }, onClick = { onSort(SortOrder.DATE); showSortMenu = false })
                DropdownMenuItem(text = { Text("Size") }, onClick = { onSort(SortOrder.SIZE); showSortMenu = false })
            }
        }
    )
}

@Composable
fun FileContent(
    files: List<FileModel>,
    selectedPaths: Set<String>,
    viewMode: ViewMode,
    onFileClick: (FileModel) -> Unit,
    onFileLongClick: (FileModel) -> Unit,
    modifier: Modifier = Modifier
) {
    if (files.isEmpty()) {
        Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "No results found", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        }
    } else {
        when (viewMode) {
            ViewMode.LIST -> {
                LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(files, key = { it.path }) { file ->
                        FileListItem(
                            file = file, 
                            isSelected = selectedPaths.contains(file.path), 
                            onClick = { onFileClick(file) }, 
                            onLongClick = { onFileLongClick(file) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
            ViewMode.TILES -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp), 
                    modifier = modifier.fillMaxSize(), 
                    contentPadding = PaddingValues(16.dp), 
                    horizontalArrangement = Arrangement.spacedBy(12.dp), 
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(files, key = { it.path }) { file ->
                        FileTileItem(
                            file = file, 
                            isSelected = selectedPaths.contains(file.path), 
                            onClick = { onFileClick(file) }, 
                            onLongClick = { onFileLongClick(file) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileListItem(
    file: FileModel, 
    isSelected: Boolean, 
    onClick: () -> Unit, 
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val icon = getFileIcon(file, isSelected)
        val tint = getFileTint(file, isSelected)
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = file.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!file.isDirectory) Text(text = formatFileSize(file.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileTileItem(
    file: FileModel, 
    isSelected: Boolean, 
    onClick: () -> Unit, 
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .border(width = 1.dp, color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent, shape = RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val icon = getFileIcon(file, isSelected)
        val tint = getFileTint(file, isSelected)
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = file.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!file.isDirectory) Text(text = formatFileSize(file.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun getFileIcon(file: FileModel, isSelected: Boolean): ImageVector {
    val extension = file.name.substringAfterLast(".", "").lowercase()
    return when {
        isSelected -> Icons.Rounded.CheckCircle
        file.isDirectory -> Icons.Rounded.Folder
        extension in listOf("flac", "mp3", "wav", "ogg", "m4a") -> Icons.Rounded.AudioFile
        extension in listOf("jpg", "jpeg", "png", "webp", "bmp", "gif") -> Icons.Rounded.Image
        extension in listOf("mp4", "mkv", "avi", "mov", "webm") -> Icons.Rounded.Videocam
        else -> Icons.Rounded.Description
    }
}

@Composable
private fun getFileTint(file: FileModel, isSelected: Boolean): Color {
    return when {
        isSelected -> MaterialTheme.colorScheme.primary
        file.isDirectory -> if (file.folderColor != null) Color(file.folderColor) else Color.Gray
        else -> MaterialTheme.colorScheme.secondary
    }
}

@Composable
fun NewFolderDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New folder", fontWeight = FontWeight.Bold) },
        text = { 
            TextField(
                value = name, 
                onValueChange = { name = it }, 
                placeholder = { Text("Folder name") }, 
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                )
            ) 
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onConfirm(name) }) { Text("Create", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
fun FolderColorPickerDialog(onDismiss: () -> Unit, onColorSelected: (Long?) -> Unit) {
    val colors = listOf(null to Color.Gray, 0xFFF44336L to Color(0xFFF44336), 0xFFE91E63L to Color(0xFFE91E63), 0xFF9C27B0L to Color(0xFF9C27B0), 0xFF673AB7L to Color(0xFF673AB7), 0xFF3F51B5L to Color(0xFF3F51B5), 0xFF2196F3L to Color(0xFF2196F3), 0xFF03A9F4L to Color(0xFF03A9F4), 0xFF00BCD4L to Color(0xFF00BCD4), 0xFF009688L to Color(0xFF009688), 0xFF4CAF50L to Color(0xFF4CAF50), 0xFF8BC34AL to Color(0xFF8BC34A), 0xFFCDDC39L to Color(0xFFCDDC39), 0xFFFFEB3BL to Color(0xFFFFEB3B), 0xFFFFC107L to Color(0xFFFFC107), 0xFFFF9800L to Color(0xFFFF9800), 0xFFFF5722L to Color(0xFFFF5722), 0xFF795548L to Color(0xFF795548), 0xFF9E9E9EL to Color(0xFF9E9E9E), 0xFF607D8BL to Color(0xFF607D8B))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Folder color", fontWeight = FontWeight.Bold) },
        text = {
            LazyVerticalGrid(columns = GridCells.Fixed(5), contentPadding = PaddingValues(8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(240.dp)) {
                items(colors) { (value, color) ->
                    Box(modifier = Modifier.size(44.dp).clip(CircleShape).background(color).clickable { onColorSelected(value) }.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), CircleShape))
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDismiss() }) { Text("Cancel") } },
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
fun InfoDialog(info: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Info", fontWeight = FontWeight.Bold) },
        text = { Text(info, style = MaterialTheme.typography.bodyMedium, lineHeight = 20.sp) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", fontWeight = FontWeight.Bold) } },
        shape = RoundedCornerShape(28.dp)
    )
}

fun formatFileSize(size: Long): String {
    if (size <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (log10(size.toDouble()) / log10(1024.0)).toInt()
    return String.format(Locale.US, "%.1f %s", size / 1024.0.pow(digitGroups.toDouble()), units[digitGroups])
}
