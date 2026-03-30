package com.example.vaultapp.data

/**
 * 加密文件信息
 */
data class VaultFileInfo(
    val encryptedFileName: String,
    val originalFileName: String,
    val mimeType: String,
    val thumbnailPath: String? = null,
    val filePath: String? = null,
    val folderPath: String? = null,
    val originalPath: String? = null,
    val fileSize: Long = 0L,
    val createdTime: Long = 0L
)

/**
 * 文件夹信息
 */
data class VaultFolder(
    val path: String,
    val name: String,
    val isDefault: Boolean = false,
    val createdTime: Long = 0L,
    val size: Long = 0L
)
