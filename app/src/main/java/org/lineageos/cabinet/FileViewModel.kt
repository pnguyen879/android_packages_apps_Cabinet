package org.lineageos.cabinet

import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Stack
import kotlin.math.log10
import kotlin.math.pow

enum class SortOrder {
    NAME, DATE, SIZE
}

enum class ViewMode {
    LIST, TILES
}

class FileViewModel : ViewModel() {
    private val _currentPath = MutableStateFlow<String?>(Environment.getExternalStorageDirectory().absolutePath)
    val currentPath: StateFlow<String?> = _currentPath.asStateFlow()

    private val _files = MutableStateFlow<List<FileModel>>(emptyList())
    val files: StateFlow<List<FileModel>> = _files.asStateFlow()

    private val _selectedPaths = MutableStateFlow<Set<String>>(emptySet())
    val selectedPaths: StateFlow<Set<String>> = _selectedPaths.asStateFlow()

    private val _showHiddenFiles = MutableStateFlow(false)
    val showHiddenFiles: StateFlow<Boolean> = _showHiddenFiles.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.NAME)

    private val _viewMode = MutableStateFlow(ViewMode.TILES)
    val viewMode: StateFlow<ViewMode> = _viewMode.asStateFlow()

    private val _folderColors = MutableStateFlow<Map<String, Long>>(emptyMap())
    val folderColors: StateFlow<Map<String, Long>> = _folderColors.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _recentFiles = MutableStateFlow<List<FileModel>>(emptyList())
    
    private val pathHistory = Stack<String?>()

    init {
        loadFiles(_currentPath.value)
    }

    fun loadFiles(path: String? = _currentPath.value) {
        viewModelScope.launch(Dispatchers.IO) {
            if (path == null) {
                val recentWithColors = _recentFiles.value.map { it.copy(folderColor = _folderColors.value[it.path]) }
                withContext(Dispatchers.Main) {
                    _files.value = recentWithColors
                    _currentPath.value = null
                }
                return@launch
            }

            val directory = File(path)
            if (directory.exists() && directory.isDirectory) {
                val query = _searchQuery.value
                val showHidden = _showHiddenFiles.value
                
                var fileList = if (query.isEmpty()) {
                    directory.listFiles()?.map { it.toFileModel(color = _folderColors.value[it.absolutePath]) } ?: emptyList()
                } else {
                    // Deep recursive search starting from current directory
                    directory.walkTopDown()
                        .filter { it.absolutePath != directory.absolutePath }
                        .filter { file ->
                            val matchesQuery = file.name.contains(query, ignoreCase = true)
                            val isHidden = file.name.startsWith(".")
                            matchesQuery && (showHidden || !isHidden)
                        }
                        .map { it.toFileModel(color = _folderColors.value[it.absolutePath]) }
                        .toList()
                }
                
                if (query.isEmpty() && !showHidden) {
                    fileList = fileList.filter { !it.name.startsWith(".") }
                }

                val sortedList = when (_sortOrder.value) {
                    SortOrder.NAME -> fileList.sortedWith(
                        compareByDescending<FileModel> { it.isDirectory }.thenBy { it.name.lowercase() }
                    )
                    SortOrder.DATE -> fileList.sortedWith(
                        compareByDescending<FileModel> { it.isDirectory }.thenByDescending { it.lastModified }
                    )
                    SortOrder.SIZE -> fileList.sortedWith(
                        compareByDescending<FileModel> { it.isDirectory }.thenByDescending { it.size }
                    )
                }
                
                withContext(Dispatchers.Main) {
                    if (_currentPath.value != path) {
                        pathHistory.push(_currentPath.value)
                        _selectedPaths.value = emptySet()
                    }
                    _currentPath.value = path
                    _files.value = sortedList
                }
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        loadFiles()
    }

    fun setFolderColor(path: String, color: Long?) {
        val newColors = _folderColors.value.toMutableMap()
        if (color == null) {
            newColors.remove(path)
        } else {
            newColors[path] = color
        }
        _folderColors.value = newColors
        loadFiles()
    }

    fun showRecent() {
        if (_currentPath.value != null) {
            pathHistory.push(_currentPath.value)
        }
        _currentPath.value = null
        _files.value = _recentFiles.value.map { it.copy(folderColor = _folderColors.value[it.path]) }
        _selectedPaths.value = emptySet()
    }

    fun toggleHiddenFiles() {
        _showHiddenFiles.value = !_showHiddenFiles.value
        if (_currentPath.value != null) {
            loadFiles()
        }
    }

    fun setSortOrder(order: SortOrder) {
        _sortOrder.value = order
        if (_currentPath.value != null) {
            loadFiles()
        }
    }

    fun setViewMode(mode: ViewMode) {
        _viewMode.value = mode
    }

    fun navigateBack(): Boolean {
        if (_searchQuery.value.isNotEmpty()) {
            setSearchQuery("")
            return true
        }
        if (pathHistory.isNotEmpty()) {
            val previousPath = pathHistory.pop()
            loadFiles(previousPath)
            _selectedPaths.value = emptySet()
            return true
        }
        return false
    }

    fun navigateTo(file: FileModel) {
        if (file.isDirectory) {
            loadFiles(file.path)
        } else {
            addToRecent(file)
        }
    }

    private fun addToRecent(file: FileModel) {
        val currentRecent = _recentFiles.value.toMutableList()
        currentRecent.removeAll { it.path == file.path }
        currentRecent.add(0, file)
        if (currentRecent.size > 50) {
            currentRecent.removeAt(currentRecent.size - 1)
        }
        _recentFiles.value = currentRecent
        if (_currentPath.value == null) {
            _files.value = currentRecent.map { it.copy(folderColor = _folderColors.value[it.path]) }
        }
    }

    fun navigateToPath(path: String) {
        loadFiles(path)
        _selectedPaths.value = emptySet()
    }

    fun createFolder(name: String): Boolean {
        val path = _currentPath.value ?: return false
        val newFolder = File(path, name)
        return if (!newFolder.exists()) {
            val created = newFolder.mkdir()
            if (created) loadFiles()
            created
        } else {
            false
        }
    }

    fun toggleSelection(path: String) {
        _selectedPaths.value = if (_selectedPaths.value.contains(path)) {
            _selectedPaths.value - path
        } else {
            _selectedPaths.value + path
        }
    }

    fun selectAll() {
        _selectedPaths.value = _files.value.map { it.path }.toSet()
    }

    fun clearSelection() {
        _selectedPaths.value = emptySet()
    }

    fun getFileInfo(file: FileModel): String {
        val f = File(file.path)
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return """
            Name: ${file.name}
            Path: ${file.path}
            Size: ${if (file.isDirectory) "N/A" else formatFileSize(file.size)}
            Last Modified: ${sdf.format(file.lastModified)}
            Permissions: ${if (f.canRead()) "R" else ""}${if (f.canWrite()) "W" else ""}${if (f.canExecute()) "X" else ""}
        """.trimIndent()
    }

    fun scanJunk(onResult: (Long, List<String>) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val junkFiles = mutableListOf<String>()
            var totalSize = 0L
            val root = Environment.getExternalStorageDirectory()
            
            val junkPatterns = listOf(".tmp", ".log", ".temp", ".bak")
            val junkDirs = listOf("cache", "Cache", ".thumbnails", ".Trash")

            // Deeper scan for cleaner
            root.walkTopDown().maxDepth(15).forEach { file ->
                if (junkPatterns.any { file.name.endsWith(it) } || junkDirs.any { file.absolutePath.contains(it) }) {
                    junkFiles.add(file.absolutePath)
                    totalSize += file.length()
                }
            }

            withContext(Dispatchers.Main) {
                onResult(totalSize, junkFiles)
            }
        }
    }

    fun cleanJunk(files: List<String>, onDone: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            files.forEach { path ->
                val file = File(path)
                if (file.exists()) {
                    file.delete()
                }
            }
            withContext(Dispatchers.Main) {
                loadFiles()
                onDone()
            }
        }
    }

    private fun formatFileSize(size: Long): String {
        if (size <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(size.toDouble()) / log10(1024.0)).toInt()
        return String.format(Locale.US, "%.1f %s", size / 1024.0.pow(digitGroups.toDouble()), units[digitGroups])
    }
}
