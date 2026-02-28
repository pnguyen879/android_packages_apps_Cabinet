package org.lineageos.cabinet

import java.io.File

data class FileModel(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val folderColor: Long? = null
)

fun File.toFileModel(color: Long? = null): FileModel {
    return FileModel(
        name = name,
        path = absolutePath,
        isDirectory = isDirectory,
        size = if (isDirectory) 0 else length(),
        lastModified = lastModified(),
        folderColor = color
    )
}
