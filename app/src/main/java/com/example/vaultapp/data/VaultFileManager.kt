package com.example.vaultapp.data

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.example.vaultapp.utils.EncryptionUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * 隐私空间文件管理类
 */
class VaultFileManager(private val context: Context) {

    companion object {
        private const val ENCRYPTED_FILES_DIR = "encrypted_files"
        private const val IMAGES_DIR = "images"
        private const val VIDEOS_DIR = "videos"
        private const val METADATA_DIR = "metadata"
        private const val THUMBNAILS_DIR = "thumbnails"
        private const val FOLDERS_FILE = "folders.json"
    }

    // 图片加密文件目录
    private val encryptedImagesDir: File by lazy {
        val dir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/$IMAGES_DIR")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        dir
    }

    // 视频加密文件目录
    private val encryptedVideosDir: File by lazy {
        val dir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/$VIDEOS_DIR")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        dir
    }

    // 获取所有文件夹列表
    fun getFolders(): List<VaultFolder> {
        val folders = mutableListOf<VaultFolder>()
        folders.add(VaultFolder("images", "图片", true))
        folders.add(VaultFolder("videos", "视频", true))

        // 扫描图片目录下的子文件夹
        encryptedImagesDir.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
            val folderSize = calculateFolderSize(dir)
            folders.add(VaultFolder("images/${dir.name}", dir.name, false, dir.lastModified(), folderSize))
        }

        // 扫描视频目录下的子文件夹
        encryptedVideosDir.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
            val folderSize = calculateFolderSize(dir)
            folders.add(VaultFolder("videos/${dir.name}", dir.name, false, dir.lastModified(), folderSize))
        }

        return folders
    }

    // 计算文件夹大小
    private fun calculateFolderSize(dir: File): Long {
        var size = 0L
        dir.listFiles()?.forEach { file ->
            size += if (file.isDirectory) {
                calculateFolderSize(file)
            } else {
                file.length()
            }
        }
        return size
    }

    // 创建新文件夹
    fun createFolder(name: String, type: String, parentPath: String = ""): Boolean {
        return try {
            val parentDir = if (type == "image") encryptedImagesDir else encryptedVideosDir
            // 如果有父路径，则在其下创建文件夹（移除可能存在的 typePrefix 前缀）
            val targetDir = if (parentPath.isNotEmpty()) {
                val relativePath = if (parentPath.contains("/")) {
                    parentPath.substringAfter("/")
                } else {
                    ""
                }
                if (relativePath.isNotEmpty()) {
                    File(parentDir, relativePath)
                } else {
                    parentDir
                }
            } else {
                parentDir
            }
            val newDir = File(targetDir, name)
            if (!newDir.exists()) {
                return newDir.mkdirs()
            } else {
                false
            }
        } catch (e: Exception) {
            Log.e("VaultFileManager", "Error creating folder: ${e.message}")
            false
        }
    }

    // 删除文件夹
    fun deleteFolder(folderPath: String): Boolean {
        return try {
            val folder = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/$folderPath")
            if (folder.exists() && folder.isDirectory) {
                folder.deleteRecursively()
            } else {
                false
            }
        } catch (e: Exception) {
            Log.e("VaultFileManager", "Error deleting folder: ${e.message}")
            false
        }
    }

    // 重命名文件夹
    fun renameFolder(oldPath: String, newName: String): Boolean {
        return try {
            val oldFolder = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/$oldPath")
            if (!oldFolder.exists() || !oldFolder.isDirectory) {
                return false
            }

            // 计算新路径
            val parentPath = oldPath.substringBeforeLast("/", "")
            val newPath = if (parentPath.isEmpty()) newName else "$parentPath/$newName"
            val newFolder = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/$newPath")

            // 如果新文件夹已存在，返回失败
            if (newFolder.exists()) {
                return false
            }

            // 重命名文件夹
            val success = oldFolder.renameTo(newFolder)
            success
        } catch (e: Exception) {
            Log.e("VaultFileManager", "Error renaming folder: ${e.message}")
            false
        }
    }

    // 重命名文件
    fun renameFile(oldFileName: String, newFileName: String, folderPath: String? = null): Boolean {
        return try {
            // 确定搜索的根目录
            val rootDir: File
            val searchName: String

            if (folderPath != null && folderPath.isNotEmpty()) {
                // 如果有文件夹路径，在该文件夹下搜索
                rootDir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/$folderPath")
                searchName = oldFileName
            } else if (oldFileName.startsWith("videos/") || oldFileName.startsWith("videos\\")) {
                rootDir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/videos")
                searchName = oldFileName.substringAfterLast("/").substringAfterLast("\\")
            } else if (oldFileName.startsWith("images/") || oldFileName.startsWith("images\\")) {
                rootDir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/images")
                searchName = oldFileName.substringAfterLast("/").substringAfterLast("\\")
            } else {
                // 尝试在图片目录中搜索
                rootDir = encryptedImagesDir
                searchName = oldFileName
            }

            // 递归搜索文件
            var sourceFile = searchFileRecursive(rootDir, searchName)

            // 如果没找到，尝试视频目录
            if (sourceFile == null || !sourceFile.exists()) {
                val videosDir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/videos")
                sourceFile = searchFileRecursive(videosDir, searchName)
            }

            if (sourceFile == null || !sourceFile.exists()) {
                Log.e("VaultFileManager", "Source file not found: $oldFileName in folder $folderPath")
                return false
            }

            // 获取相对文件名
            val relativeName = sourceFile.name

            // 提取新文件名的扩展名
            val extension = relativeName.substringAfterLast(".", "")
            val newEncryptedName = if (newFileName.contains(".")) {
                newFileName.substringBeforeLast(".") + "." + extension
            } else {
                "$newFileName.$extension"
            }

            // 确定目标文件
            val targetFile = File(sourceFile.parentFile, newEncryptedName)

            // 如果目标文件已存在，返回失败
            if (targetFile.exists()) {
                return false
            }

            // 重命名加密文件
            val success = sourceFile.renameTo(targetFile)
            if (success) {
                // 重命名元数据文件
                val sourceMetaFile = File(metadataDir, "${relativeName}.meta")
                if (sourceMetaFile.exists()) {
                    val targetMetaFile = File(metadataDir, "${newEncryptedName}.meta")
                    sourceMetaFile.renameTo(targetMetaFile)
                    // 更新元数据中的原始文件名
                    val lines = targetMetaFile.readLines()
                    if (lines.isNotEmpty()) {
                        targetMetaFile.writeText("$newFileName\n${lines.getOrNull(1) ?: ""}")
                    }
                }

                // 重命名缩略图文件
                val sourceThumbnail = File(thumbnailDir, "${relativeName}.jpg")
                if (sourceThumbnail.exists()) {
                    val targetThumbnail = File(thumbnailDir, "${newEncryptedName}.jpg")
                    sourceThumbnail.renameTo(targetThumbnail)
                }
            }

            success
        } catch (e: Exception) {
            Log.e("VaultFileManager", "Error renaming file: ${e.message}")
            false
        }
    }

    // 移动文件到指定文件夹
    fun moveFile(fileName: String, targetFolderPath: String): Boolean {
        return try {
            // 获取源文件
            var sourceFile = File(encryptedImagesDir, fileName)
            if (!sourceFile.exists()) {
                sourceFile = File(encryptedVideosDir, fileName)
            }
            if (!sourceFile.exists()) {
                Log.e("VaultFileManager", "Source file not found: $fileName")
                return false
            }

            // 确定目标文件夹
            val targetDir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/$targetFolderPath")
            if (!targetDir.exists()) {
                targetDir.mkdirs()
            }

            // 移动文件
            val targetFile = File(targetDir, fileName)
            val success = sourceFile.renameTo(targetFile)

            if (success) {
                // 移动元数据文件
                val sourceMetaFile = File(metadataDir, "${fileName}.meta")
                if (sourceMetaFile.exists()) {
                    val targetMetaFile = File(metadataDir, "${fileName}.meta")
                    sourceMetaFile.renameTo(targetMetaFile)
                }

                // 移动缩略图文件
                val sourceThumbnail = File(thumbnailDir, "${fileName}.jpg")
                if (sourceThumbnail.exists()) {
                    val targetThumbnail = File(thumbnailDir, "${fileName}.jpg")
                    sourceThumbnail.renameTo(targetThumbnail)
                }
            }

            success
        } catch (e: Exception) {
            Log.e("VaultFileManager", "Error moving file: ${e.message}")
            false
        }
    }

    // 获取指定文件夹中的文件
    fun getFilesInFolder(folderPath: String): List<VaultFileInfo> {
        val folder = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/$folderPath")
        if (!folder.exists() || !folder.isDirectory) {
            return emptyList()
        }

        return folder.listFiles { _, name -> name.endsWith(".enc") }?.map { file ->
            val metadataFile = File(metadataDir, "${file.name}.meta")
            val thumbnailPath = getThumbnailPath(file.name)
            if (metadataFile.exists()) {
                val lines = metadataFile.readLines()
                VaultFileInfo(
                    encryptedFileName = file.name,
                    originalFileName = lines.getOrNull(0) ?: file.name.substringBefore(".enc"),
                    mimeType = lines.getOrNull(1) ?: "image/*",
                    thumbnailPath = thumbnailPath,
                    filePath = file.absolutePath,
                    folderPath = folderPath,
                    originalPath = lines.getOrNull(2),
                    fileSize = file.length(),
                    createdTime = file.lastModified()
                )
            } else {
                VaultFileInfo(
                    encryptedFileName = file.name,
                    originalFileName = file.name.substringBefore(".enc"),
                    mimeType = "image/*",
                    thumbnailPath = thumbnailPath,
                    filePath = file.absolutePath,
                    folderPath = folderPath,
                    originalPath = null,
                    fileSize = file.length(),
                    createdTime = file.lastModified()
                )
            }
        } ?: emptyList()
    }

    // 元数据目录
    private val metadataDir: File by lazy {
        val dir = File(context.getExternalFilesDir(null), METADATA_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        dir
    }

    // 缩略图目录
    private val thumbnailDir: File by lazy {
        val dir = File(context.getExternalFilesDir(null), THUMBNAILS_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        dir
    }

    // 获取加密文件目录（根据MIME类型）
    private fun getEncryptedDir(mimeType: String): File {
        return if (mimeType.startsWith("video")) {
            encryptedVideosDir
        } else {
            encryptedImagesDir
        }
    }

    /**
     * 添加文件到隐私空间（使用主密码加密）
     * @param context 上下文
     * @param uri 文件URI
     * @param masterPassword 主密码
     * @param folderPath 文件夹路径，为空时使用默认图片/视频目录
     */
    fun addFileToVault(
        context: Context,
        uri: Uri,
        masterPassword: String,
        folderPath: String? = null
    ): Boolean {
        try {
            // 获取原始文件名和MIME类型
            val (fileName, mimeType) = getFileInfoFromUri(uri) ?: return false
            val encryptedFileName = "${generateUniqueFileName(fileName)}.enc"

            // 确定输出目录
            val outputDir = if (folderPath.isNullOrEmpty()) {
                getEncryptedDir(mimeType)
            } else {
                File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/$folderPath").also {
                    if (!it.exists()) it.mkdirs()
                }
            }
            val outputFile = File(outputDir, encryptedFileName)

            // 获取输入流
            val inputStream = context.contentResolver.openInputStream(uri) ?: return false

            // 创建临时文件进行加密
            val tempInputFile = File(context.cacheDir, "temp_input")
            val tempOutputStream = tempInputFile.outputStream()

            inputStream.copyTo(tempOutputStream)
            inputStream.close()
            tempOutputStream.close()

            // 加密文件
            val success = EncryptionUtil.encryptFile(tempInputFile, outputFile, masterPassword)

            if (success) {
                // 保存元数据（原始文件名、MIME类型、原始路径）
                saveMetadata(encryptedFileName, fileName, mimeType, uri.toString())

                // 生成缩略图
                generateThumbnail(uri, encryptedFileName, mimeType)

                // 从公开相册中删除原始文件
                hideFromPublicGallery(context, uri, fileName)
            }

            // 删除临时文件
            tempInputFile.delete()

            return success
        } catch (e: Exception) {
            Log.e("VaultFileManager", "Error adding file to vault: ${e.message}", e)
            return false
        }
    }

    /**
     * 旧版方法，保持向后兼容
     */
    fun addFileToVault(uri: Uri, masterPassword: String, folderPath: String? = null): Boolean {
        return addFileToVault(context, uri, masterPassword, folderPath)
    }

    /**
     * 从隐私空间移除文件
     */
    fun removeFileFromVault(fileName: String, folderPath: String? = null): Boolean {
        // 确定搜索的根目录
        val rootDir: File
        val searchName: String

        if (folderPath != null && folderPath.isNotEmpty()) {
            // 如果有文件夹路径，在该文件夹下搜索
            rootDir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/$folderPath")
            searchName = fileName
        } else if (fileName.startsWith("videos/") || fileName.startsWith("videos\\")) {
            rootDir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/videos")
            searchName = fileName.substringAfterLast("/").substringAfterLast("\\")
        } else if (fileName.startsWith("images/") || fileName.startsWith("images\\")) {
            rootDir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/images")
            searchName = fileName.substringAfterLast("/").substringAfterLast("\\")
        } else {
            // 尝试在图片和视频目录中搜索
            rootDir = encryptedImagesDir
            searchName = fileName
        }

        // 递归搜索文件
        var file = searchFileRecursive(rootDir, searchName)

        // 如果没找到，尝试视频目录
        if (file == null || !file.exists()) {
            val videosDir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/videos")
            file = searchFileRecursive(videosDir, searchName)
        }

        if (file == null || !file.exists()) {
            Log.e("VaultFileManager", "File not found: $fileName in folder $folderPath")
            return false
        }

        // 获取相对文件名用于删除元数据和缩略图
        val relativeName = file.name

        // 删除元数据
        val metadataFile = File(metadataDir, "${relativeName}.meta")
        metadataFile.delete()
        // 删除缩略图
        val thumbnailFile = File(thumbnailDir, "${relativeName}.jpg")
        thumbnailFile.delete()
        return file.delete()
    }

    /**
     * 获取隐私空间中的所有加密文件信息
     */
    fun getEncryptedFiles(): List<VaultFileInfo> {
        val allFiles = mutableListOf<VaultFileInfo>()
        // 获取图片
        allFiles.addAll(getFilesFromDir(encryptedImagesDir))
        // 获取视频
        allFiles.addAll(getFilesFromDir(encryptedVideosDir))
        return allFiles.sortedByDescending { it.encryptedFileName }
    }

    /**
     * 获取所有加密图片
     */
    fun getEncryptedImages(): List<VaultFileInfo> {
        return getFilesFromDir(encryptedImagesDir).sortedByDescending { it.encryptedFileName }
    }

    /**
     * 获取所有加密视频
     */
    fun getEncryptedVideos(): List<VaultFileInfo> {
        return getFilesFromDir(encryptedVideosDir).sortedByDescending { it.encryptedFileName }
    }

    /**
     * 恢复文件到相册（不删除加密文件）
     * @return 恢复后的Uri，失败返回null
     */
    fun restoreFileToGallery(fileName: String, masterPassword: String, folderPath: String? = null): Uri? {
        return try {
            // 解密文件
            val tempFile = decryptFileToTemp(fileName, masterPassword, folderPath) ?: return null

            // 获取原始文件名
            val originalName = getOriginalFileName(fileName)

            // 保存到相册
            val uri = saveToGallery(tempFile, originalName)

            // 删除临时文件
            tempFile.delete()

            uri
        } catch (e: Exception) {
            Log.e("VaultFileManager", "Error restoring file: ${e.message}", e)
            null
        }
    }

    /**
     * 保存文件到相册
     */
    private fun saveToGallery(file: File, fileName: String): Uri? {
        val mimeType = getMimeType(fileName)
        val mediaType = if (mimeType.startsWith("video")) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, if (mimeType.startsWith("video")) "Movies" else "Pictures")
            }
        }

        var uri: Uri? = null
        try {
            uri = context.contentResolver.insert(mediaType, values)
            uri?.let { insertedUri ->
                context.contentResolver.openOutputStream(insertedUri)?.use { outputStream ->
                    file.inputStream().use { inputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("VaultFileManager", "Error saving to gallery: ${e.message}", e)
            uri?.let {
                context.contentResolver.delete(it, null, null)
            }
            return null
        }

        return uri
    }

    /**
     * 获取文件的MIME类型
     */
    private fun getMimeType(fileName: String): String {
        val extension = fileName.substringAfterLast(".", "").lowercase()
        return when (extension) {
            "jpg", "jpeg", "png", "gif", "webp", "bmp" -> "image/$extension"
            "mp4", "3gp", "mkv", "webm", "avi" -> "video/$extension"
            else -> "application/octet-stream"
        }
    }

    /**
     * 从指定目录获取文件列表
     */
    private fun getFilesFromDir(dir: File): List<VaultFileInfo> {
        return dir.listFiles { _, name -> name.endsWith(".enc") }?.map { file ->
            val metadataFile = File(metadataDir, "${file.name}.meta")
            val thumbnailPath = getThumbnailPath(file.name)
            if (metadataFile.exists()) {
                val lines = metadataFile.readLines()
                VaultFileInfo(
                    encryptedFileName = file.name,
                    originalFileName = lines.getOrNull(0) ?: file.name.substringBefore(".enc"),
                    mimeType = lines.getOrNull(1) ?: "image/*",
                    thumbnailPath = thumbnailPath,
                    filePath = file.absolutePath
                )
            } else {
                VaultFileInfo(
                    encryptedFileName = file.name,
                    originalFileName = file.name.substringBefore(".enc"),
                    mimeType = "image/*",
                    thumbnailPath = thumbnailPath,
                    filePath = file.absolutePath
                )
            }
        } ?: emptyList()
    }

    /**
     * 解密文件到临时位置
     */
    fun decryptFileToTemp(fileName: String, masterPassword: String, folderPath: String? = null): File? {
        try {
            // 确定搜索的根目录
            val rootDir: File
            val searchName: String

            if (folderPath != null && folderPath.isNotEmpty()) {
                // 如果有文件夹路径，在该文件夹下搜索
                rootDir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/$folderPath")
                searchName = fileName
            } else if (fileName.startsWith("videos/") || fileName.startsWith("videos\\")) {
                rootDir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/videos")
                searchName = fileName.substringAfterLast("/").substringAfterLast("\\")
            } else if (fileName.startsWith("images/") || fileName.startsWith("images\\")) {
                rootDir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/images")
                searchName = fileName.substringAfterLast("/").substringAfterLast("\\")
            } else {
                // 尝试在图片目录中搜索
                rootDir = encryptedImagesDir
                searchName = fileName
            }

            // 递归搜索文件
            var encryptedFile = searchFileRecursive(rootDir, searchName)

            // 如果没找到，尝试视频目录
            if (encryptedFile == null || !encryptedFile.exists()) {
                val videosDir = File(context.getExternalFilesDir(null), "$ENCRYPTED_FILES_DIR/videos")
                encryptedFile = searchFileRecursive(videosDir, searchName)
            }

            if (encryptedFile == null || !encryptedFile.exists()) {
                Log.e("VaultFileManager", "File not found: $fileName in folder $folderPath")
                return null
            }

            // 获取原始文件名
            val originalName = getOriginalFileName(encryptedFile.name)

            // 创建临时文件，保留原始扩展名
            val tempFile = File(context.cacheDir, "decrypted_$originalName")

            // 如果临时文件已存在，先删除
            if (tempFile.exists()) {
                tempFile.delete()
            }

            // 解密文件
            val success = EncryptionUtil.decryptFile(encryptedFile, tempFile, masterPassword)

            return if (success) tempFile else null
        } catch (e: Exception) {
            Log.e("VaultFileManager", "Error decrypting file: ${e.message}", e)
            return null
        }
    }

    // 递归搜索文件
    private fun searchFileRecursive(dir: File, fileName: String): File? {
        val files = dir.listFiles() ?: return null
        for (file in files) {
            if (file.isDirectory) {
                val found = searchFileRecursive(file, fileName)
                if (found != null) return found
            } else if (file.name == fileName) {
                return file
            }
        }
        return null
    }

    /**
     * 从URI获取文件名和MIME类型
     */
    private fun getFileInfoFromUri(uri: Uri): Pair<String, String>? {
        return try {
            var fileName: String? = null
            var mimeType: String? = null

            // 首先尝试从MediaStore获取
            val projection = arrayOf(
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE
            )

            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    fileName = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME))
                    mimeType = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE))
                }
            }

            // 如果没获取到，尝试从URI解析
            if (fileName == null) {
                fileName = uri.lastPathSegment ?: "unknown_${System.currentTimeMillis()}"
            }
            if (mimeType == null) {
                mimeType = context.contentResolver.getType(uri) ?: "image/*"
            }

            if (fileName != null) {
                Pair(fileName!!, mimeType!!)
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e("VaultFileManager", "Error getting file info from URI: ${e.message}", e)
            null
        }
    }

    /**
     * 保存文件元数据
     */
    private fun saveMetadata(encryptedFileName: String, originalName: String, mimeType: String, originalPath: String? = null) {
        val metadataFile = File(metadataDir, "${encryptedFileName}.meta")
        metadataFile.writeText("$originalName\n$mimeType\n${originalPath ?: ""}")
    }

    /**
     * 获取原始文件名
     */
    private fun getOriginalFileName(encryptedFileName: String): String {
        val metadataFile = File(metadataDir, "${encryptedFileName}.meta")
        return if (metadataFile.exists()) {
            metadataFile.readLines().firstOrNull() ?: encryptedFileName.substringBefore(".enc")
        } else {
            encryptedFileName.substringBefore(".enc")
        }
    }

    /**
     * 从公开相册中隐藏原始文件
     * 删除 MediaStore 记录使文件从相册中消失
     * @param context 上下文
     * @param uri 文件URI
     * @param fileName 文件名
     */
    fun hideFromPublicGallery(
        context: Context,
        uri: Uri,
        fileName: String
    ) {
        try {
            Log.d("VaultFileManager", "Starting hide process for URI: $uri, fileName: $fileName")

            // 方案1：尝试通过 MediaStore 删除（标准方法）
            try {
                val deletedRows = context.contentResolver.delete(uri, null, null)
                Log.d("VaultFileManager", "Deleted from MediaStore: $deletedRows rows")
                if (deletedRows > 0) {
                    // MediaStore 删除成功，刷新媒体库
                    notifyMediaScanner(context)
                    return
                }
            } catch (e: Exception) {
                Log.w("VaultFileManager", "MediaStore delete failed: ${e.message}")
            }

            // 方案2：尝试获取实际文件路径并删除
            try {
                val filePath = getFilePathFromUri(uri)
                if (filePath != null) {
                    Log.d("VaultFileManager", "Got file path: $filePath")
                    val file = File(filePath)
                    if (file.exists()) {
                        // 尝试直接删除文件
                        val deleted = file.delete()
                        Log.d("VaultFileManager", "File deleted: $deleted, path: $filePath")
                        if (deleted) {
                            notifyMediaScanner(context)
                            return
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w("VaultFileManager", "File delete failed: ${e.message}")
            }

            // 方案3：尝试通过 DocumentsContract 删除（SAF）
            try {
                if (uri.scheme == "content") {
                    // 尝试使用 DocumentsContract 删除
                    val deleted = android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri)
                    Log.d("VaultFileManager", "DocumentsContract delete: $deleted")
                    if (deleted) {
                        return
                    }
                }
            } catch (e: Exception) {
                Log.w("VaultFileManager", "DocumentsContract delete failed: ${e.message}")
            }

            Log.d("VaultFileManager", "Hide process completed")

        } catch (e: Exception) {
            Log.e("VaultFileManager", "Error hiding file: ${e.message}", e)
        }
    }

    /**
     * 从 URI 获取文件路径
     */
    private fun getFilePathFromUri(uri: Uri): String? {
        try {
            // 从 MediaStore 查询路径
            val projection = arrayOf(MediaStore.MediaColumns.DATA)
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val path = cursor.getString(0)
                    if (!path.isNullOrEmpty()) {
                        return path
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("VaultFileManager", "Error getting path from MediaStore: ${e.message}")
        }

        // 从 URI 路径尝试解析
        uri.path?.let { path ->
            if (path.contains("/primary/")) {
                return path.substringAfter("/primary/")
            }
        }

        return null
    }

    /**
     * 检查是否有 MANAGE_MEDIA 权限（Android 11+）
     */
    fun hasMediaManagementPermission(): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            android.os.Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    /**
     * 通知媒体扫描器刷新（清理缓存）
     */
    private fun notifyMediaScanner(context: Context) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                // Android 11+ 使用 MediaStore 手动刷新
                val mediaTypes = arrayOf(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                )
                for (mediaUri in mediaTypes) {
                    // 只是查询一下触发刷新，不需要删除
                    context.contentResolver.query(mediaUri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)?.close()
                }
            } else {
                // 旧版本使用 MediaScannerConnection
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM).absolutePath,
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES).absolutePath
                    ),
                    null,
                    null
                )
            }
        } catch (e: Exception) {
            Log.w("VaultFileManager", "Error notifying scanner: ${e.message}")
        }
    }

    /**
     * 生成视频或图片的缩略图
     */
    private fun generateThumbnail(uri: Uri, encryptedFileName: String, mimeType: String) {
        try {
            val thumbnailFile = File(thumbnailDir, "${encryptedFileName}.jpg")

            if (mimeType.startsWith("image")) {
                // 图片缩略图
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
                    if (bitmap != null) {
                        val scaledBitmap = scaleBitmap(bitmap, 300, 300)
                        FileOutputStream(thumbnailFile).use { out ->
                            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
                        }
                        bitmap.recycle()
                        scaledBitmap.recycle()
                    }
                }
            } else if (mimeType.startsWith("video")) {
                // 视频缩略图
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    val bitmap = retriever.getFrameAtTime(1000000) // 1秒处的帧
                    if (bitmap != null) {
                        val scaledBitmap = scaleBitmap(bitmap, 300, 300)
                        FileOutputStream(thumbnailFile).use { out ->
                            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
                        }
                        bitmap.recycle()
                        scaledBitmap.recycle()
                    }
                } catch (e: Exception) {
                    Log.e("VaultFileManager", "Error generating video thumbnail: ${e.message}")
                } finally {
                    retriever.release()
                }
            }
        } catch (e: Exception) {
            Log.e("VaultFileManager", "Error generating thumbnail: ${e.message}")
        }
    }

    /**
     * 缩放Bitmap
     */
    private fun scaleBitmap(bitmap: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val scale = minOf(maxWidth.toFloat() / width, maxHeight.toFloat() / height)

        if (scale >= 1) return bitmap

        val matrix = android.graphics.Matrix()
        matrix.postScale(scale, scale)

        return Bitmap.createScaledBitmap(bitmap, (width * scale).toInt(), (height * scale).toInt(), true)
    }

    /**
     * 获取缩略图文件路径
     */
    fun getThumbnailPath(encryptedFileName: String): String? {
        val thumbnailFile = File(thumbnailDir, "${encryptedFileName}.jpg")
        return if (thumbnailFile.exists()) thumbnailFile.absolutePath else null
    }

    /**
     * 生成唯一的文件名
     */
    private fun generateUniqueFileName(originalName: String): String {
        val nameWithoutExt = originalName.substringBeforeLast(".")
        val extension = if (originalName.contains(".")) ".${originalName.substringAfterLast(".")}" else ""
        val timestamp = System.currentTimeMillis()
        return "${nameWithoutExt}_${timestamp}${extension}"
    }

    /**
     * 检查文件是否存在
     */
    fun fileExists(fileName: String): Boolean {
        return File(encryptedImagesDir, fileName).exists() ||
                File(encryptedVideosDir, fileName).exists()
    }
}
