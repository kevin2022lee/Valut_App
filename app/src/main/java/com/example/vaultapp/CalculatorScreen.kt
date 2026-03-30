package com.example.vaultapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.rememberAsyncImagePainter
import com.example.vaultapp.data.VaultFileInfo
import com.example.vaultapp.data.VaultFolder
import com.example.vaultapp.data.VaultFileManager
import com.example.vaultapp.utils.EncryptionUtil
import com.example.vaultapp.utils.SecurityManager
import java.io.File
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen() {
    var displayText by remember { mutableStateOf("0") }
    var calculationExpression by remember { mutableStateOf("") }
    var lastResult by remember { mutableStateOf("0") }
    var isInCalculatorMode by remember { mutableStateOf(true) }
    var enteredPassword by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf(false) } // 密码错误提示
    var hasSetup by remember { mutableStateOf(false) } // 默认未设置密码
    var isInitialized by remember { mutableStateOf(false) } // 初始化状态
    var isSelectingFile by remember { mutableStateOf(false) } // 是否正在选择文件
    var isFullscreenPlaying by remember { mutableStateOf(false) } // 是否正在全屏播放视频

    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val securityManager = remember { SecurityManager(context) }
    val vaultFileManager = remember { VaultFileManager(context) }

    // 使用 LifecycleObserver 监听生命周期变化
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    // 从后台返回时，切换到计算器模式需要重新验证
                    // 但如果正在选择文件或全屏播放视频，则不切换
                    if (!isInCalculatorMode && !isSelectingFile && !isFullscreenPlaying) {
                        isInCalculatorMode = true
                        enteredPassword = ""
                        displayText = "0"
                        calculationExpression = ""
                        passwordError = false
                    }
                    // 重置选择文件标志
                    isSelectingFile = false
                    // 重置全屏播放标志
                    isFullscreenPlaying = false
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // 导出加密数据
    var showExportDialog by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf("") }
    var exportSuccess by remember { mutableStateOf(false) }

    val exportDataHandler: () -> Unit = {
        showExportDialog = true
    }

    // 检查是否已设置密码
    LaunchedEffect(Unit) {
        try {
            hasSetup = securityManager.hasSetup()
            isInitialized = true
        } catch (e: Exception) {
            hasSetup = false
            isInitialized = true
        }
    }

    // 如果未初始化，先显示加载或直接进入设置模式
    if (!isInitialized) {
        // 显示加载界面
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "加载中...",
                color = Color.White
            )
        }
        return
    }

    // 根据是否设置密码决定当前模式
    val currentMode = if (!hasSetup) "setup" else if (isInCalculatorMode) "calculator" else "vault"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(16.dp),
        verticalArrangement = Arrangement.Bottom
    ) {
        // 根据当前模式显示不同界面
        when (currentMode) {
            "setup" -> {
                // 首次使用，需要设置密码
                SetupPasswordScreen(
                    onSetupComplete = {
                        hasSetup = true  // 更新密码状态
                        isInCalculatorMode = true
                        displayText = "0"
                        enteredPassword = ""
                    },
                    context = context
                )
            }

            "vault" -> {
                // 隐藏功能界面 - 文件列表
                HiddenFilesScreen(
                    onBackClick = {
                        isInCalculatorMode = true
                        enteredPassword = ""
                        displayText = "0"
                        calculationExpression = ""
                        passwordError = false
                    },
                    context = context,
                    securityManager = securityManager,
                    onExportData = exportDataHandler,
                    onFileSelectionStart = { isSelectingFile = true },
                    onFullscreenStart = { isFullscreenPlaying = true }
                )
            }

            "calculator" -> {
                // 显示区域
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // 密码错误提示
                    if (passwordError) {
                        Text(
                            text = "密码错误",
                            color = Color.Red,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            textAlign = TextAlign.End
                        )
                    }

                    Text(
                        text = displayText,
                        color = Color.White,
                        fontSize = 64.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 24.dp)
                    )
                }

                // 计算器按钮网格
                CalculatorButtons(
                    onButtonClick = { input ->
                        handleCalculatorInput(
                            input,
                            displayText,
                            calculationExpression,
                            lastResult,
                            securityManager,
                            hasSetup,  // 传入是否已设置密码
                            enteredPassword,
                            { newDisplay -> displayText = newDisplay },
                            { newExpression -> calculationExpression = newExpression },
                            { newResult -> lastResult = newResult },
                            { password ->
                                enteredPassword = password
                                passwordError = false // 输入新密码时清除错误
                            },
                            {
                                // 密码正确，进入隐藏模式
                                isInCalculatorMode = false
                                passwordError = false
                            },
                            {
                                // 密码错误
                                passwordError = true
                                enteredPassword = ""
                                displayText = "0"
                            }
                        )
                    }
                )
            }
        }

        // 导出数据对话框
        if (showExportDialog) {
            AlertDialog(
                onDismissRequest = { showExportDialog = false },
                title = { Text("导出加密数据") },
                text = {
                    Column {
                        Text("您确定要导出所有加密数据吗？")
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("导出的数据为加密格式，需要使用本应用才能解密查看。", color = Color.Gray, fontSize = 12.sp)
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            // 执行导出
                            val exportDir = File(context.getExternalFilesDir(null), "vault_export")
                            if (!exportDir.exists()) {
                                exportDir.mkdirs()
                            }

                            val allFiles = vaultFileManager.getEncryptedFiles()
                            var exportedCount = 0

                            for (fileInfo in allFiles) {
                                try {
                                    val sourceFile = File(fileInfo.filePath ?: continue)
                                    if (sourceFile.exists()) {
                                        val destFile = File(exportDir, fileInfo.encryptedFileName)
                                        sourceFile.copyTo(destFile, overwrite = true)

                                        // 复制元数据
                                        val metadataSource = File(context.getExternalFilesDir(null),
                                            "metadata/${fileInfo.encryptedFileName}.meta")
                                        if (metadataSource.exists()) {
                                            metadataSource.copyTo(
                                                File(exportDir, "${fileInfo.encryptedFileName}.meta"),
                                                overwrite = true
                                            )
                                        }
                                        exportedCount++
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }

                            exportSuccess = true
                            exportMessage = "已成功导出 $exportedCount 个文件到:\n${exportDir.absolutePath}"
                            showExportDialog = false
                        }
                    ) {
                        Text("导出")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExportDialog = false }) {
                        Text("取消")
                    }
                }
            )
        }

        // 导出结果提示
        if (exportSuccess) {
            AlertDialog(
                onDismissRequest = { exportSuccess = false },
                title = { Text("导出完成") },
                text = { Text(exportMessage) },
                confirmButton = {
                    TextButton(onClick = { exportSuccess = false }) {
                        Text("确定")
                    }
                }
            )
        }
    }
}

@Composable
fun CalculatorButtons(
    onButtonClick: (String) -> Unit
) {
        val buttons = listOf(
            "C", "±", "%", "÷",
            "7", "8", "9", "×",
            "4", "5", "6", "-",
            "1", "2", "3", "+",
            "0", ".", "="
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(buttons.size) { index ->
                val buttonLabel = buttons[index]
                CalculatorButton(
                    label = buttonLabel,
                    onClick = { onButtonClick(buttonLabel) },
                    isOperator = buttonLabel in listOf("+", "-", "×", "÷", "=", "C", "±", "%"),
                    isZero = buttonLabel == "0"
                )
            }
        }
    }

@Suppress("UNUSED_PARAMETER")
fun handleCalculatorInput(
    input: String,
    currentDisplay: String,
    currentExpression: String,
    lastResult: String,
    securityManager: SecurityManager,
    hasSetup: Boolean,  // 是否已设置密码
        enteredPassword: String,
        updateDisplay: (String) -> Unit,
        updateExpression: (String) -> Unit,
        updateLastResult: (String) -> Unit,
        updatePassword: (String) -> Unit,
        onEnterHiddenMode: () -> Unit,
        onPasswordError: () -> Unit
    ) {
        when (input) {
            "C" -> {
                updateDisplay("0")
                updateExpression("")
                updatePassword("")
            }

            "0", "1", "2", "3", "4", "5", "6", "7", "8", "9" -> {
                val newDisplay = if (currentDisplay == "0") input else currentDisplay + input

                // 更新输入的密码字符串
                val newPassword = enteredPassword + input

                updatePassword(newPassword)

                // 只有已设置密码的情况下才验证
                if (hasSetup && newPassword.length >= 4) {
                    // 验证密码
                    val passwordType = securityManager.verifyPassword(newPassword)
                    when (passwordType) {
                        SecurityManager.PasswordType.Main -> {
                            // 主密码 - 进入真正的隐私空间
                            onEnterHiddenMode()
                            updatePassword("")
                            return
                        }

                        SecurityManager.PasswordType.Duress -> {
                            // 应急密码 - 进入假空间
                            onEnterHiddenMode()
                            updatePassword("")
                            return
                        }

                        SecurityManager.PasswordType.Invalid -> {
                            // 密码错误
                            onPasswordError()
                            updatePassword("")
                            return
                        }
                    }
                }

                // 显示数字
                updateDisplay(newDisplay)
            }

            "." -> {
                if (!currentDisplay.contains(".")) {
                    updateDisplay(currentDisplay + ".")
                }
            }

            "+", "-", "×", "÷" -> {
                val newExpression = if (currentExpression.isEmpty()) {
                    "$currentDisplay $input "
                } else {
                    "$currentExpression$currentDisplay $input "
                }
                updateExpression(newExpression)
                updateDisplay("0")
            }

            "=" -> {
                if (currentExpression.isNotEmpty()) {
                    val fullExpression = "$currentExpression$currentDisplay"
                    val result = evaluateExpression(fullExpression)
                    updateLastResult(result.toString())
                    updateDisplay(result.toString())
                    updateExpression("")
                }
            }

            "%" -> {
                val result = currentDisplay.toDoubleOrNull()?.div(100)
                if (result != null) {
                    updateDisplay(result.toString())
                }
            }

            "±" -> {
                val currentValue = currentDisplay.toDoubleOrNull()
                if (currentValue != null) {
                    updateDisplay((-currentValue).toString())
                }
            }

            else -> {
                // 其他情况，比如退格等
            }
        }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupPasswordScreen(
    onSetupComplete: () -> Unit,
    context: Context
) {
    var mainPassword by remember { mutableStateOf("") }
    var duressPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isSetupSuccess by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val securityManager = remember { SecurityManager(context) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF000000))
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "设置密码",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            OutlinedTextField(
                value = mainPassword,
                onValueChange = { mainPassword = it },
                label = { Text("主密码") },
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = duressPassword,
                onValueChange = { duressPassword = it },
                label = { Text("应急密码") },
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = { Text("确认主密码") },
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMessage.isNotEmpty()) {
                Text(
                    text = errorMessage,
                    color = Color.Red,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    if (mainPassword != confirmPassword) {
                        errorMessage = "两次输入的主密码不一致"
                        return@Button
                    }

                    if (mainPassword == duressPassword) {
                        errorMessage = "主密码和应急密码不能相同"
                        return@Button
                    }

                    if (mainPassword.length < 4 || duressPassword.length < 4) {
                        errorMessage = "密码长度至少为4位"
                        return@Button
                    }

                    val success = securityManager.setPasswords(mainPassword, duressPassword)
                    if (success) {
                        isSetupSuccess = true
                        // 延迟一下再跳转
                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                            onSetupComplete()
                        }, 1000)
                    } else {
                        errorMessage = "密码设置失败，请重试"
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("完成设置")
            }

            if (isSetupSuccess) {
                Text(
                    text = "设置成功！",
                    color = Color.Green,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun HiddenFilesScreen(
        onBackClick: () -> Unit,
        context: Context,
        securityManager: SecurityManager,
        onExportData: (() -> Unit)? = null,
        onFileSelectionStart: () -> Unit = {},
        onFullscreenStart: () -> Unit = {}
    ) {
        var isAccessing by remember { mutableStateOf(true) }
        var isFakeVault by remember { mutableStateOf(false) }

        // 验证访问密码
        if (isAccessing) {
            PasswordInputDialog(
                onConfirm = { password ->
                    val passwordType = securityManager.verifyPassword(password)
                    when (passwordType) {
                        SecurityManager.PasswordType.Main -> {
                            isFakeVault = false
                            isAccessing = false
                        }

                        SecurityManager.PasswordType.Duress -> {
                            isFakeVault = true
                            isAccessing = false
                        }

                        SecurityManager.PasswordType.Invalid -> {
                            // 无效密码，提示错误
                        }
                    }
                },
                onDismiss = onBackClick,
                title = "请输入访问密码"
            )
        } else {
            MainVaultScreen(
                onBackClick = onBackClick,
                context = context,
                isFakeVault = isFakeVault,
                securityManager = securityManager,
                onExportData = onExportData,
                onFileSelectionStart = onFileSelectionStart,
                onFullscreenStart = onFullscreenStart
            )
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun MainVaultScreen(
        onBackClick: () -> Unit,
        context: Context,
        isFakeVault: Boolean,
        securityManager: SecurityManager,
        onExportData: (() -> Unit)? = null,
        onFileSelectionStart: () -> Unit = {},
        onFullscreenStart: () -> Unit = {}
    ) {
        val vaultFileManager = remember { VaultFileManager(context) }

        // 对话框状态
        var showAddDialog by remember { mutableStateOf(false) }
        var showMoreMenu by remember { mutableStateOf(false) }
        var showAboutDialog by remember { mutableStateOf(false) }

        // Tab选项：0=图片, 1=视频
        var selectedTab by remember { mutableStateOf(0) }

        // 当前类型的文件夹列表
        var folders by remember { mutableStateOf<List<VaultFolder>>(emptyList()) }
        var currentFiles by remember { mutableStateOf<List<VaultFileInfo>>(emptyList()) }

        // 当前所在文件夹路径（空字符串表示根目录）
        var currentFolderPath by remember { mutableStateOf("") }

        // 选择模式状态
        var isSelectionMode by remember { mutableStateOf(false) }
        var selectedFiles by remember { mutableStateOf<Set<String>>(emptySet()) }

        // 刷新触发器
        var refreshKey by remember { mutableStateOf(0) }

        // 获取当前类型前缀
        val typePrefix = if (selectedTab == 0) "images" else "videos"

        // 实际显示的文件夹路径
        val displayFolderPath = if (currentFolderPath.isEmpty()) typePrefix else currentFolderPath

        // 加载文件夹和文件列表
        LaunchedEffect(Unit, refreshKey, selectedTab, currentFolderPath) {
            if (!isFakeVault) {
                val allFolders = vaultFileManager.getFolders()
                // 获取当前目录的子文件夹
                if (currentFolderPath.isEmpty()) {
                    // 根目录：显示一级子文件夹（排除 isDefault 的根目录）
                    folders = allFolders.filter {
                        (it.path == typePrefix || it.path.startsWith("$typePrefix/")) && !it.isDefault
                    }
                } else {
                    // 子目录：显示下一级文件夹（以 currentFolderPath/ 开头的第二级目录）
                    val prefix = "$currentFolderPath/"
                    folders = allFolders.filter { folder ->
                        folder.path.startsWith(prefix) &&
                        folder.path.removePrefix(prefix).split("/").size == 1 &&
                        !folder.isDefault
                    }
                }
                // 加载当前目录的文件
                currentFiles = vaultFileManager.getFilesInFolder(displayFolderPath)
            }
        }

        var showDeleteConfirm by remember { mutableStateOf<String?>(null) }
        var showDeleteFolderConfirm by remember { mutableStateOf<String?>(null) }
        var showRenameFolderDialog by remember { mutableStateOf<String?>(null) }
        var folderContextMenuPath by remember { mutableStateOf<String?>(null) }
        var showMoveDialog by remember { mutableStateOf(false) }
        var showFileOperationMenu by remember { mutableStateOf(false) }
        var showRenameFileDialog by remember { mutableStateOf(false) }

        // 底部菜单状态（点击单个文件时弹出）
        var showFileBottomSheet by remember { mutableStateOf(false) }
        var selectedFileForBottomSheet by remember { mutableStateOf<VaultFileInfo?>(null) }

        // 底部菜单内对话框状态
        var showRenameDialogInBottomSheet by remember { mutableStateOf(false) }
        var showDeleteDialogInBottomSheet by remember { mutableStateOf(false) }

        // 预览状态（从底部菜单触发）
        var isPreviewing by remember { mutableStateOf(false) }
        var previewFile by remember { mutableStateOf<File?>(null) }
        var previewFileName by remember { mutableStateOf("") }
        var previewMimeType by remember { mutableStateOf("") }

        // 滑动切换预览相关状态
        var previewFileList by remember { mutableStateOf<List<VaultFileInfo>>(emptyList()) }
        var previewCurrentIndex by remember { mutableStateOf(0) }
        var isSwiping by remember { mutableStateOf(false) }

        // 图片缩放状态（双指缩放）
        var imageScale by remember { mutableStateOf(1f) }
        var imageOffsetX by remember { mutableStateOf(0f) }
        var imageOffsetY by remember { mutableStateOf(0f) }

        // 拖拽状态
        var draggingFile by remember { mutableStateOf<String?>(null) }
        var dragOverFolder by remember { mutableStateOf<String?>(null) }
        var showCreateFolderDialog by remember { mutableStateOf(false) }

        // 图片选择器
        val imageLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            result.data?.data?.let { uri ->
                val mainPassword = securityManager.getMainPassword()
                // 添加到当前目录
                vaultFileManager.addFileToVault(context, uri, mainPassword, displayFolderPath)
                currentFiles = vaultFileManager.getFilesInFolder(displayFolderPath)
            }
        }

        // 视频选择器
        val videoLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            result.data?.data?.let { uri ->
                val mainPassword = securityManager.getMainPassword()
                // 添加到当前目录
                vaultFileManager.addFileToVault(context, uri, mainPassword, displayFolderPath)
                currentFiles = vaultFileManager.getFilesInFolder(displayFolderPath)
            }
        }

        // 批量图片选择器
        val multipleImageLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenMultipleDocuments()
        ) { uris ->
            if (uris.isNotEmpty()) {
                val mainPassword = securityManager.getMainPassword()
                uris.forEach { uri ->
                    vaultFileManager.addFileToVault(context, uri, mainPassword, displayFolderPath)
                }
                currentFiles = vaultFileManager.getFilesInFolder(displayFolderPath)
            }
        }

        // 批量视频选择器
        val multipleVideoLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenMultipleDocuments()
        ) { uris ->
            if (uris.isNotEmpty()) {
                val mainPassword = securityManager.getMainPassword()
                uris.forEach { uri ->
                    vaultFileManager.addFileToVault(context, uri, mainPassword, displayFolderPath)
                }
                currentFiles = vaultFileManager.getFilesInFolder(displayFolderPath)
            }
        }

        // 混合媒体选择器（图片和视频）
        val multipleMediaLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenMultipleDocuments()
        ) { uris ->
            if (uris.isNotEmpty()) {
                val mainPassword = securityManager.getMainPassword()
                uris.forEach { uri ->
                    vaultFileManager.addFileToVault(context, uri, mainPassword, displayFolderPath)
                }
                currentFiles = vaultFileManager.getFilesInFolder(displayFolderPath)
            }
        }

        // 根据 Tab 选择设置背景颜色（始终根据selectedTab，不是currentFolderPath）
        val contentBackgroundColor = when {
            selectedTab == 0 -> Color(0xFF1B5E20)  // 图片-深绿色
            selectedTab == 1 -> Color(0xFF0D47A1)  // 视频-深蓝色
            else -> Color(0xFF000000)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(contentBackgroundColor)
                .padding(16.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = "返回计算器",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = if (isFakeVault) "假保险库" else "隐私空间",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (!isFakeVault) {
                        // 添加文件按钮 - 弹出选择对话框
                        IconButton(onClick = { showAddDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "添加文件",
                                tint = Color.White
                            )
                        }

                        // 更多选项按钮
                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "更多选项",
                                    tint = Color.White
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("导出加密数据") },
                                onClick = {
                                    showMoreMenu = false
                                    onExportData?.invoke()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Share, contentDescription = null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("关于") },
                                onClick = {
                                    showMoreMenu = false
                                    showAboutDialog = true
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Info, contentDescription = null)
                                }
                            )
                        }
                    }

                    // 关于对话框
                    if (showAboutDialog) {
                        AlertDialog(
                            onDismissRequest = { showAboutDialog = false },
                            title = { Text("关于计算器保险箱") },
                            text = {
                                Column {
                                    Text("计算器保险箱 v3.0")
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("一款伪装成计算器的隐私加密应用，可以安全地隐藏您的私人照片和视频。")
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("功能特点：", fontWeight = FontWeight.Bold)
                                    Text("- 伪装计算器界面")
                                    Text("- AES-256 高强度加密")
                                    Text("- 假密码模式")
                                    Text("- 安全导出/导入")
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { showAboutDialog = false }) {
                                    Text("确定")
                                }
                            }
                        )
                    }

                    if (showAddDialog) {
                        // 根据当前Tab决定显示的选项
                        // selectedTab: 0=图片, 1=视频
                        AlertDialog(
                            onDismissRequest = { showAddDialog = false },
                            title = { Text("添加文件") },
                            text = {
                                Column {
                                    Text(
                                        text = "可选择一个或多个文件（长按可选多个）",
                                        color = Color.Gray,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(bottom = 16.dp)
                                    )

                                    if (selectedTab == 0) {
                                        // 图片Tab：只显示添加图片按钮
                                        TextButton(
                                            onClick = {
                                                showAddDialog = false
                                                onFileSelectionStart()
                                                multipleImageLauncher.launch(arrayOf("image/*"))
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("🖼️ 添加图片")
                                        }
                                    } else {
                                        // 视频Tab：只显示添加视频按钮
                                        TextButton(
                                            onClick = {
                                                showAddDialog = false
                                                onFileSelectionStart()
                                                multipleVideoLauncher.launch(arrayOf("video/*"))
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("🎬 添加视频")
                                        }
                                    }
                                }
                            },
                            confirmButton = {},
                            dismissButton = {
                                TextButton(onClick = { showAddDialog = false }) {
                                    Text("取消")
                                }
                            }
                        )
                    }
                }
            }

            // 选择模式：显示头部操作栏
            if (isSelectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = {
                        // 取消选择
                        isSelectionMode = false
                        selectedFiles = emptySet()
                    }) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = "取消",
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("取消", color = Color.White)
                    }
                    Text(
                        text = "已选择 ${selectedFiles.size} 个",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    // 空白占位
                    TextButton(onClick = {}) {
                        Text("")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Tab选项卡：图片/视频
            if (!isFakeVault) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TabButton(
                        text = "图片",
                        selected = selectedTab == 0,
                        onClick = {
                            if (selectedTab != 0) {
                                currentFolderPath = "" // 切换tab时重置到根目录
                                selectedTab = 0
                            }
                        },
                        modifier = Modifier.weight(1f),
                        selectedColor = Color(0xFF4CAF50),  // 绿色
                        unselectedColor = Color(0xFF1B5E20)
                    )
                    TabButton(
                        text = "视频",
                        selected = selectedTab == 1,
                        onClick = {
                            if (selectedTab != 1) {
                                currentFolderPath = "" // 切换tab时重置到根目录
                                selectedTab = 1
                            }
                        },
                        modifier = Modifier.weight(1f),
                        selectedColor = Color(0xFF2196F3),  // 蓝色
                        unselectedColor = Color(0xFF0D47A1)
                    )
                }

                // 返回上一级和新建文件夹按钮（横向排列）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (currentFolderPath.isNotEmpty()) {
                        // 子目录下只显示返回上一级按钮
                        OutlinedButton(
                            onClick = { currentFolderPath = currentFolderPath.substringBeforeLast("/", "") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("返回上一级", color = Color.White)
                        }
                    } else {
                        // 根目录下显示新建文件夹按钮
                        OutlinedButton(
                            onClick = { showCreateFolderDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("新建文件夹", color = Color.White)
                        }
                    }
                }

                // 文件夹列表（可作为拖拽目标）
                if (folders.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        items(folders) { folder ->
                            FolderListItem(
                                folder = folder,
                                isDragOver = dragOverFolder == folder.path,
                                draggingFile = draggingFile,
                                onDragExit = { dragOverFolder = null },
                                onDrop = { fileName ->
                                    val success = vaultFileManager.moveFile(fileName, folder.path)
                                    if (success) {
                                        // 刷新文件列表
                                        currentFiles = vaultFileManager.getFilesInFolder(displayFolderPath)
                                    }
                                    dragOverFolder = null
                                    draggingFile = null
                                },
                                onClick = {
                                    // 点击进入文件夹
                                    currentFolderPath = folder.path
                                },
                                onLongClick = {
                                    // 长按显示操作菜单
                                    if (!folder.isDefault) {
                                        folderContextMenuPath = folder.path
                                    }
                                }
                            )
                        }
                    }
                }

            }

            // 新建文件夹对话框
            if (showCreateFolderDialog) {
                var newFolderName by remember { mutableStateOf("") }
                val folderType = if (selectedTab == 0) "image" else "video"
                val folderTypeName = if (selectedTab == 0) "图片" else "视频"

                AlertDialog(
                    onDismissRequest = { showCreateFolderDialog = false },
                    title = { Text("新建${folderTypeName}文件夹") },
                    text = {
                        Column {
                            Text("在${folderTypeName}分类下创建新文件夹", color = Color.Gray, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = newFolderName,
                                onValueChange = { newFolderName = it },
                                label = { Text("文件夹名称") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                if (newFolderName.isNotBlank()) {
                                    // 在当前目录下创建文件夹
                                    vaultFileManager.createFolder(newFolderName, folderType, currentFolderPath)
                                    val allFolders = vaultFileManager.getFolders()
                                    // 刷新文件夹列表
                                    if (currentFolderPath.isEmpty()) {
                                        folders = allFolders.filter {
                                            (it.path == typePrefix || it.path.startsWith("$typePrefix/")) && !it.isDefault
                                        }
                                    } else {
                                        val prefix = "$currentFolderPath/"
                                        folders = allFolders.filter { folder ->
                                            folder.path.startsWith(prefix) &&
                                            folder.path.removePrefix(prefix).split("/").size == 1 &&
                                            !folder.isDefault
                                        }
                                    }
                                }
                                showCreateFolderDialog = false
                            }
                        ) {
                            Text("创建")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCreateFolderDialog = false }) {
                            Text("取消")
                        }
                    }
                )
            }

            if (currentFiles.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isFakeVault) "假保险库为空" else "暂无加密文件",
                        color = Color.Gray,
                        fontSize = 16.sp
                    )
                }
            } else {
                // 文件列表（列表形式）
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(currentFiles) { fileInfo ->
                        FileListItem(
                            fileInfo = fileInfo,
                            isSelected = selectedFiles.contains(fileInfo.encryptedFileName),
                            isSelectionMode = isSelectionMode,
                            context = context,
                            masterPassword = securityManager.getMainPassword(),
                            onClick = {
                                if (isSelectionMode) {
                                    // 选择模式：切换选中状态
                                    selectedFiles = if (selectedFiles.contains(fileInfo.encryptedFileName)) {
                                        selectedFiles - fileInfo.encryptedFileName
                                    } else {
                                        selectedFiles + fileInfo.encryptedFileName
                                    }
                                    // 如果没有选中任何文件，退出选择模式
                                    if (selectedFiles.isEmpty()) {
                                        isSelectionMode = false
                                    }
                                }
                            },
                            onLongClick = {
                                if (!isFakeVault) {
                                    // 长按弹出文件操作菜单
                                    selectedFileForBottomSheet = fileInfo
                                    showFileBottomSheet = true
                                }
                            },
                            onFileClick = {
                                // 点击单个文件，弹出底部菜单
                                selectedFileForBottomSheet = fileInfo
                                showFileBottomSheet = true
                            }
                        )
                    }
                }
            }

            // 选择模式操作栏（底部显示所有操作按钮）
            if (isSelectionMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1C1C1E))
                        .padding(16.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "已选择 ${selectedFiles.size} 个项目",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).padding(8.dp)) {
                            TextButton(onClick = {
                                var restoredCount = 0
                                val masterPwd = securityManager.getMainPassword()
                                selectedFiles.forEach { fileName ->
                                    val fileInfo = currentFiles.find { it.encryptedFileName == fileName }
                                    if (fileInfo != null) {
                                        val uri = vaultFileManager.restoreFileToGallery(fileName, masterPwd, fileInfo.folderPath)
                                        if (uri != null) restoredCount++
                                    }
                                }
                                currentFiles = vaultFileManager.getFilesInFolder(displayFolderPath)
                                isSelectionMode = false
                                selectedFiles = emptySet()
                            }, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) {
                                Text("🔄", fontSize = 24.sp)
                            }
                            Text("恢复", color = Color.White, fontSize = 11.sp)
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).padding(8.dp)) {
                            TextButton(onClick = { showMoveDialog = true }, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) {
                                Text("📁", fontSize = 24.sp)
                            }
                            Text("移动", color = Color.White, fontSize = 11.sp)
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).padding(8.dp)) {
                            TextButton(onClick = { showDeleteConfirm = selectedFiles.firstOrNull() }, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF453A))) {
                                Text("🗑️", fontSize = 24.sp)
                            }
                            Text("删除", color = Color(0xFFFF453A), fontSize = 11.sp)
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).padding(8.dp)) {
                            TextButton(onClick = { if (selectedFiles.size == 1) showRenameFileDialog = true }, enabled = selectedFiles.size == 1, colors = ButtonDefaults.textButtonColors(contentColor = if (selectedFiles.size == 1) Color.White else Color.Gray)) {
                                Text("✏️", fontSize = 24.sp)
                            }
                            Text("重命名", color = if (selectedFiles.size == 1) Color.White else Color.Gray, fontSize = 11.sp)
                        }
                    }
                }
                }
            }

            // 删除确认对话框
            showDeleteConfirm?.let { fileName ->
                AlertDialog(
                    onDismissRequest = { showDeleteConfirm = null },
                    title = { Text("确认删除") },
                    text = {
                        val count = if (selectedFiles.isNotEmpty()) selectedFiles.size else 1
                        Text("确定要删除这 $count 个文件吗？删除后无法恢复。")
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                // 删除所有选中的文件
                                if (selectedFiles.isNotEmpty()) {
                                    selectedFiles.forEach { fileName ->
                                        vaultFileManager.removeFileFromVault(fileName)
                                    }
                                    selectedFiles = emptySet()
                                    isSelectionMode = false
                                } else {
                                    vaultFileManager.removeFileFromVault(fileName)
                                }
                                showDeleteConfirm = null
                                // 删除后立即重新加载文件列表
                                currentFiles = vaultFileManager.getFilesInFolder(displayFolderPath)
                            }
                        ) {
                            Text("删除", color = Color.Red)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteConfirm = null }) {
                            Text("取消")
                        }
                    }
                )
            }

            // 移动到文件夹对话框
            if (showMoveDialog) {
                AlertDialog(
                    onDismissRequest = { showMoveDialog = false },
                    title = { Text("移动到文件夹") },
                    text = {
                        Column {
                            Text("选择目标文件夹：", color = Color.Gray, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            folders.forEach { folder ->
                                if (!folder.isDefault) {
                                    TextButton(
                                        onClick = {
                                            // 移动所有选中的文件
                                            selectedFiles.forEach { fileName ->
                                                vaultFileManager.moveFile(fileName, folder.path)
                                            }
                                            // 刷新文件列表
                                            currentFiles = vaultFileManager.getFilesInFolder(displayFolderPath)
                                            // 清除选择状态
                                            isSelectionMode = false
                                            selectedFiles = emptySet()
                                            showMoveDialog = false
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("📁 ${folder.name}", modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { showMoveDialog = false }) {
                            Text("取消")
                        }
                    }
                )
            }

            // 文件操作菜单
            if (showFileOperationMenu) {
                val selectedCount = selectedFiles.size
                AlertDialog(
                    onDismissRequest = { showFileOperationMenu = false },
                    title = { Text("已选择 $selectedCount 个文件") },
                    text = {
                        Column {
                            TextButton(
                                onClick = {
                                    showFileOperationMenu = false
                                    showMoveDialog = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("📁 移动到文件夹", modifier = Modifier.fillMaxWidth())
                            }
                            TextButton(
                                onClick = {
                                    showFileOperationMenu = false
                                    showRenameFileDialog = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = selectedCount == 1
                            ) {
                                Text("✏️ 重命名", modifier = Modifier.fillMaxWidth())
                            }
                            TextButton(
                                onClick = {
                                    showFileOperationMenu = false
                                    showDeleteConfirm = selectedFiles.firstOrNull()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("🗑️ 删除", color = Color.Red, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { showFileOperationMenu = false }) {
                            Text("取消")
                        }
                    }
                )
            }

        // 文件重命名对话框
        if (showRenameFileDialog) {
            val fileName = selectedFiles.firstOrNull() ?: ""
            val originalName = fileName.substringBeforeLast(".enc")

            var newFileName by remember { mutableStateOf(originalName) }

            AlertDialog(
                onDismissRequest = { showRenameFileDialog = false },
                title = { Text("重命名文件") },
                text = {
                    Column {
                        Text("输入新的文件名称", color = Color.Gray, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newFileName,
                            onValueChange = { newFileName = it },
                            label = { Text("文件名称") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (newFileName.isNotBlank()) {
                                val success = vaultFileManager.renameFile(fileName, newFileName)
                                if (success) {
                                    // 刷新文件列表
                                    currentFiles = vaultFileManager.getFilesInFolder(displayFolderPath)
                                    isSelectionMode = false
                                    selectedFiles = emptySet()
                                }
                            }
                            showRenameFileDialog = false
                        }
                    ) {
                        Text("确定")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRenameFileDialog = false }) {
                        Text("取消")
                    }
                }
            )
        }

        // 文件夹操作菜单（底部弹出）
        folderContextMenuPath?.let { folderPath ->
            val folderName = folderPath.substringAfterLast("/")
            AlertDialog(
                onDismissRequest = { folderContextMenuPath = null },
                title = { Text(folderName) },
                text = {
                    Column {
                        TextButton(
                            onClick = {
                                folderContextMenuPath = null
                                showRenameFolderDialog = folderPath
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("✏️ 重命名", modifier = Modifier.fillMaxWidth())
                        }
                        TextButton(
                            onClick = {
                                folderContextMenuPath = null
                                showDeleteFolderConfirm = folderPath
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("🗑️ 删除", color = Color.Red, modifier = Modifier.fillMaxWidth())
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { folderContextMenuPath = null }) {
                        Text("取消")
                    }
                }
            )
        }

        // 文件夹删除确认对话框
        showDeleteFolderConfirm?.let { folderPath ->
            val folderName = folderPath.substringAfterLast("/")
            AlertDialog(
                onDismissRequest = { showDeleteFolderConfirm = null },
                title = { Text("确认删除文件夹") },
                text = { Text("确定要删除文件夹 \"$folderName\" 吗？文件夹内的所有文件都将被删除且无法恢复。") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            vaultFileManager.deleteFolder(folderPath)
                            showDeleteFolderConfirm = null
                            // 删除后刷新文件夹列表
                            refreshKey++
                        }
                    ) {
                        Text("删除", color = Color.Red)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteFolderConfirm = null }) {
                        Text("取消")
                    }
                }
            )
        }

        // 文件夹重命名对话框
        showRenameFolderDialog?.let { folderPath ->
            var newFolderName by remember { mutableStateOf(folderPath.substringAfterLast("/")) }

            AlertDialog(
                onDismissRequest = { showRenameFolderDialog = null },
                title = { Text("重命名文件夹") },
                text = {
                    Column {
                        Text("输入新的文件夹名称", color = Color.Gray, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            label = { Text("文件夹名称") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (newFolderName.isNotBlank()) {
                                val success = vaultFileManager.renameFolder(folderPath, newFolderName)
                                if (success) {
                                    refreshKey++
                                }
                            }
                            showRenameFolderDialog = null
                        }
                    ) {
                        Text("确定")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRenameFolderDialog = null }) {
                        Text("取消")
                    }
                }
            )
        }

        // 点击单个文件弹出的底部菜单
        if (showFileBottomSheet && selectedFileForBottomSheet != null) {
            val fileInfo = selectedFileForBottomSheet!!
            var decryptedFile by remember { mutableStateOf<File?>(null) }

            ModalBottomSheet(
                onDismissRequest = {
                    showFileBottomSheet = false
                    selectedFileForBottomSheet = null
                },
                containerColor = Color(0xFF1C1C1E),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 12.dp)
                            .width(36.dp)
                            .height(4.dp)
                            .background(Color(0xFF48484A), RoundedCornerShape(2.dp))
                    )
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 32.dp)
                ) {
                    // 文件名标题
                    Text(
                        text = fileInfo.originalFileName,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        maxLines = 1
                    )

                    Divider(color = Color.Gray, thickness = 0.5.dp)

                    // 预览按钮
                    TextButton(
                        onClick = {
                            // 解密并预览文件
                            try {
                                val masterPwd = securityManager.getMainPassword()
                                android.util.Log.d("VaultApp", "Preview: encryptedFileName=${fileInfo.encryptedFileName}, folderPath=${fileInfo.folderPath}, masterPwd=$masterPwd")
                                val tempFile = vaultFileManager.decryptFileToTemp(
                                    fileInfo.encryptedFileName,
                                    masterPwd,
                                    fileInfo.folderPath
                                )
                                android.util.Log.d("VaultApp", "Preview: tempFile=$tempFile")
                                if (tempFile != null) {
                                    previewFile = tempFile
                                    previewFileName = fileInfo.originalFileName
                                    previewMimeType = fileInfo.mimeType
                                    // 设置文件列表和当前索引，用于滑动切换
                                    previewFileList = currentFiles
                                    previewCurrentIndex = currentFiles.indexOfFirst { it.encryptedFileName == fileInfo.encryptedFileName }
                                    isPreviewing = true
                                }
                            } catch (e: Exception) {
                                android.util.Log.e("VaultApp", "Preview error", e)
                            }
                            showFileBottomSheet = false
                            selectedFileForBottomSheet = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("▶️", fontSize = 20.sp)
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("预览", color = Color.White, fontSize = 16.sp)
                        }
                    }

                    // 恢复按钮 - 解密并恢复到相册
                    var showRestoreDialog by remember { mutableStateOf(false) }

                    if (showRestoreDialog) {
                        AlertDialog(
                            onDismissRequest = { showRestoreDialog = false },
                            title = { Text("恢复文件") },
                            text = {
                                Text("确定要将 \"${fileInfo.originalFileName}\" 恢复到手机相册吗？")
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        try {
                                            val masterPwd = securityManager.getMainPassword()
                                            val uri = vaultFileManager.restoreFileToGallery(
                                                fileInfo.encryptedFileName,
                                                masterPwd,
                                                fileInfo.folderPath
                                            )
                                            if (uri != null) {
                                                // 恢复成功，刷新列表
                                                currentFiles = vaultFileManager.getFilesInFolder(displayFolderPath)
                                            }
                                        } catch (e: Exception) {
                                            e.printStackTrace()
                                        }
                                        showRestoreDialog = false
                                        showFileBottomSheet = false
                                    }
                                ) {
                                    Text("恢复", color = Color.Green)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showRestoreDialog = false }) {
                                    Text("取消")
                                }
                            }
                        )
                    }

                    TextButton(
                        onClick = {
                            showRestoreDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🔄", fontSize = 20.sp)
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("恢复到相册", color = Color.White, fontSize = 16.sp)
                        }
                    }

                    // 重命名按钮 - 直接显示对话框
                    if (showRenameDialogInBottomSheet) {
                        var newFileName by remember { mutableStateOf(fileInfo.originalFileName) }
                        AlertDialog(
                            onDismissRequest = { showRenameDialogInBottomSheet = false },
                            title = { Text("重命名文件") },
                            text = {
                                Column {
                                    Text("输入新的文件名称", color = Color.Gray, fontSize = 12.sp)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = newFileName,
                                        onValueChange = { newFileName = it },
                                        label = { Text("文件名称") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        if (newFileName.isNotBlank()) {
                                            try {
                                                val result = vaultFileManager.renameFile(fileInfo.encryptedFileName, newFileName, fileInfo.folderPath)
                                                if (result) {
                                                    currentFiles = vaultFileManager.getFilesInFolder(displayFolderPath)
                                                }
                                            } catch (e: Exception) {
                                                e.printStackTrace()
                                            }
                                        }
                                        showRenameDialogInBottomSheet = false
                                        showFileBottomSheet = false
                                    }
                                ) {
                                    Text("确定")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showRenameDialogInBottomSheet = false }) {
                                    Text("取消")
                                }
                            }
                        )
                    }

                    TextButton(
                        onClick = {
                            showRenameDialogInBottomSheet = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("✏️", fontSize = 20.sp)
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("重命名", color = Color.White, fontSize = 16.sp)
                        }
                    }

                    // 删除按钮 - 直接显示确认对话框
                    if (showDeleteDialogInBottomSheet) {
                        AlertDialog(
                            onDismissRequest = { showDeleteDialogInBottomSheet = false },
                            title = { Text("确认删除") },
                            text = {
                                Text("确定要删除 \"${fileInfo.originalFileName}\" 吗？删除后无法恢复。")
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        try {
                                            vaultFileManager.removeFileFromVault(fileInfo.encryptedFileName, fileInfo.folderPath)
                                            currentFiles = vaultFileManager.getFilesInFolder(displayFolderPath)
                                        } catch (e: Exception) {
                                            e.printStackTrace()
                                        }
                                        showDeleteDialogInBottomSheet = false
                                        showFileBottomSheet = false
                                    }
                                ) {
                                    Text("删除", color = Color.Red)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showDeleteDialogInBottomSheet = false }) {
                                    Text("取消")
                                }
                            }
                        )
                    }

                    TextButton(
                        onClick = {
                            showDeleteDialogInBottomSheet = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🗑️", fontSize = 20.sp)
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("删除", color = Color.Red, fontSize = 16.sp)
                        }
                    }
                }
            }
        }

        // 预览对话框（从底部菜单触发）- 支持滑动切换
        if (isPreviewing && previewFile != null) {
            val isImage = previewMimeType.startsWith("image") || previewMimeType.contains("image")
            val isVideo = previewMimeType.startsWith("video") || previewMimeType.contains("video")
            var isFullscreenPlaying by remember { mutableStateOf(false) }

            // 使用派生状态确保索引变化时触发重组
            val currentIndex = previewCurrentIndex
            val fileList = previewFileList
            val canSwipe = fileList.size > 1

            // 图片缩放状态 - 使用 previewCurrentIndex 作为 key 确保切换时重置
            var scale by remember { mutableStateOf(1f) }
            var offsetX by remember { mutableStateOf(0f) }
            var offsetY by remember { mutableStateOf(0f) }

            // 当 currentIndex 变化时，重置缩放状态
            LaunchedEffect(currentIndex) {
                scale = 1f
                offsetX = 0f
                offsetY = 0f
            }

            // 滑动切换函数 - 使用快照值
            val navigateToFile: (Int) -> Unit = { newIndex ->
                if (newIndex in fileList.indices) {
                    // 删除当前预览文件
                    previewFile?.delete()
                    previewFile = null

                    val newFileInfo = fileList[newIndex]

                    // 解密新文件
                    try {
                        val masterPwd = securityManager.getMainPassword()
                        val tempFile = vaultFileManager.decryptFileToTemp(
                            newFileInfo.encryptedFileName,
                            masterPwd,
                            newFileInfo.folderPath
                        )
                        if (tempFile != null) {
                            previewFile = tempFile
                            previewFileName = newFileInfo.originalFileName
                            previewMimeType = newFileInfo.mimeType
                            previewCurrentIndex = newIndex
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("VaultApp", "Preview navigate error", e)
                    }
                }
            }

            AlertDialog(
                onDismissRequest = {
                    if (!isFullscreenPlaying) {
                        isPreviewing = false
                        previewFile?.delete()
                        previewFile = null
                    }
                    isFullscreenPlaying = false
                },
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(previewFileName, maxLines = 1)
                            // 显示当前索引和总数
                            if (previewFileList.isNotEmpty()) {
                                Text(
                                    text = "${previewCurrentIndex + 1} / ${previewFileList.size}",
                                    color = Color.Gray,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        if (isVideo) {
                            // 全屏播放按钮
                            TextButton(
                                onClick = {
                                    val activity = context as? ComponentActivity
                                    if (activity != null && previewFile != null) {
                                        isFullscreenPlaying = true
                                        isPreviewing = false
                                        onFullscreenStart()
                                        val intent = FullscreenVideoActivity.createIntent(
                                            activity,
                                            previewFile!!,
                                            previewFileName
                                        )
                                        activity.startActivity(intent)
                                    }
                                }
                            ) {
                                Text("全屏 ▶", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                },
                text = {
                    Column {
                        // 滑动提示
                        if (canSwipe) {
                            Text(
                                text = "上下滑动切换文件",
                                color = Color.Gray,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                                .pointerInput(currentIndex) {
                                    if (canSwipe) {
                                        detectVerticalDragGestures(
                                            onVerticalDrag = { _, dragAmount ->
                                                if (dragAmount > 20) {
                                                    // 向下滑动 -> 上一个文件
                                                    navigateToFile(currentIndex - 1)
                                                } else if (dragAmount < -20) {
                                                    // 向上滑动 -> 下一个文件
                                                    navigateToFile(currentIndex + 1)
                                                }
                                            }
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isImage) {
                                // 双指缩放图片（仅针对图片格式）
                                // 缩放状态在外部声明，通过 LaunchedEffect 重置

                                Image(
                                    painter = rememberAsyncImagePainter(previewFile!!),
                                    contentDescription = "预览",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(
                                            scaleX = scale,
                                            scaleY = scale,
                                            translationX = offsetX,
                                            translationY = offsetY
                                        )
                                        .pointerInput(Unit) {
                                            detectTransformGestures { _, pan, zoom, _ ->
                                                // 更新缩放比例，限制在0.5到5倍之间
                                                scale = (scale * zoom).coerceIn(0.5f, 5f)
                                                // 更新偏移量
                                                offsetX += pan.x
                                                offsetY += pan.y
                                            }
                                        }
                                )
                            } else if (isVideo) {
                                // 使用key强制重新创建VideoPlayer以切换视频
                                key(previewFile?.absolutePath) {
                                    VideoPlayer(
                                        videoFile = previewFile!!,
                                        modifier = Modifier.fillMaxSize(),
                                        onFullscreenStart = onFullscreenStart
                                    )
                                }
                            }

                            // 显示左右滑动指示器
                            if (canSwipe) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomCenter)
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    // 左/上箭头 - 点击切换
                                    if (currentIndex > 0) {
                                        Text(
                                            "◀ 上一个",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            modifier = Modifier.clickable { navigateToFile(currentIndex - 1) }
                                        )
                                    } else {
                                        Text("")
                                    }
                                    // 右/下箭头 - 点击切换
                                    if (currentIndex < fileList.size - 1) {
                                        Text(
                                            "下一个 ▶",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            modifier = Modifier.clickable { navigateToFile(currentIndex + 1) }
                                        )
                                    } else {
                                        Text("")
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            isPreviewing = false
                            isFullscreenPlaying = false
                            previewFile?.delete()
                            previewFile = null
                        }
                    ) {
                        Text("关闭")
                    }
                },
                dismissButton = {}
            )
        }
    }

    // 文件夹组件（拖拽目标）
    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    fun FolderItem(
        folder: VaultFolder,
        isDragOver: Boolean,
        draggingFile: String?,
        onDragExit: () -> Unit,
        onDrop: (String) -> Unit,
        onClick: () -> Unit,
        onLongClick: () -> Unit
    ) {
        val borderColor = if (isDragOver) Color.Green else Color.Gray
        val backgroundColor = if (isDragOver) Color(0xFF1C1C1E) else Color(0xFF2C2C2E)

        Card(
            colors = CardDefaults.cardColors(containerColor = backgroundColor),
            border = androidx.compose.foundation.BorderStroke(2.dp, borderColor),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .defaultMinSize(minWidth = 80.dp, minHeight = 60.dp)
                .combinedClickable(
                    onClick = {
                        // 如果有正在拖拽的文件，放置到当前文件夹
                        if (draggingFile != null) {
                            onDrop(draggingFile)
                        } else {
                            // 否则进入文件夹
                            onClick()
                        }
                    },
                    onLongClick = {
                        onLongClick()
                    }
                )
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "📁",
                    fontSize = 24.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = folder.name,
                    color = Color.White,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }
    }
    }

    // 文件夹列表项组件（带创建时间和大小）- One UI 8.0 风格
    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    fun FolderListItem(
        folder: VaultFolder,
        isDragOver: Boolean,
        draggingFile: String?,
        onDragExit: () -> Unit,
        onDrop: (String) -> Unit,
        onClick: () -> Unit,
        onLongClick: () -> Unit
    ) {
        val borderColor = if (isDragOver) Color(0xFF0A84FF) else Color.Transparent
        val backgroundColor = if (isDragOver) Color(0xFF1C1C1E) else Color(0xFF2C2C2E)

        Card(
            colors = CardDefaults.cardColors(containerColor = backgroundColor),
            border = androidx.compose.foundation.BorderStroke(1.dp, borderColor),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .combinedClickable(
                    onClick = {
                        // 如果有正在拖拽的文件，放置到当前文件夹
                        if (draggingFile != null) {
                            onDrop(draggingFile)
                        } else {
                            // 否则进入文件夹
                            onClick()
                        }
                    },
                    onLongClick = {
                        onLongClick()
                    }
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 文件夹图标 - One UI 风格
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0xFF3A3A3C), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "📁",
                        fontSize = 24.sp
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                // 文件夹信息
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.name,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row {
                        Text(
                            text = formatFileSize(folder.size),
                            color = Color.Gray,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = formatDateTime(folder.createdTime),
                            color = Color.Gray,
                            fontSize = 12.sp
                        )
                    }
                }

                // 进入文件夹箭头
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = null,
                    tint = Color.Gray,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationY = 180f }
                )
            }
        }
    }

    // 格式化文件大小
    fun formatFileSize(size: Long): String {
        return when {
            size < 1024 -> "$size B"
            size < 1024 * 1024 -> "${size / 1024} KB"
            size < 1024 * 1024 * 1024 -> "${size / (1024 * 1024)} MB"
            else -> "${size / (1024 * 1024 * 1024)} GB"
        }
    }

    // 格式化日期时间
    fun formatDateTime(timestamp: Long): String {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
        return sdf.format(java.util.Date(timestamp))
    }

    // 文件列表项组件
    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    fun FileListItem(
        fileInfo: VaultFileInfo,
        isSelected: Boolean,
        isSelectionMode: Boolean,
        context: Context,
        masterPassword: String,
        onClick: () -> Unit,
        onLongClick: () -> Unit,
        onFileClick: () -> Unit = {}
    ) {
        val vaultFileManager = remember { VaultFileManager(context) }
        var isPreviewing by remember { mutableStateOf(false) }
        var decryptedFile by remember { mutableStateOf<File?>(null) }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {
                        if (isSelectionMode) {
                            onClick()
                        } else {
                            // 非选择模式：弹出底部菜单
                            onFileClick()
                        }
                    },
                    onLongClick = onLongClick
                ),
            colors = CardDefaults.cardColors(
                containerColor = if (isSelected) Color(0xFF0A84FF) else Color(0xFF2D2D2D)
            ),
            shape = RoundedCornerShape(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 复选框（选择模式时显示）
                if (isSelectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onClick() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = Color.Green,
                            uncheckedColor = Color.White
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }

                // 文件图标或缩略图
                if (fileInfo.thumbnailPath != null && File(fileInfo.thumbnailPath).exists()) {
                    Image(
                        painter = rememberAsyncImagePainter(File(fileInfo.thumbnailPath)),
                        contentDescription = fileInfo.originalFileName,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                } else {
                    Text(
                        text = if (fileInfo.mimeType.startsWith("video")) "🎥" else "📷",
                        fontSize = 32.sp
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // 文件信息
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fileInfo.originalFileName,
                        color = Color.White,
                        fontSize = 14.sp,
                        maxLines = 2
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${formatFileSize(fileInfo.fileSize)} • ${formatDateTime(fileInfo.createdTime)}",
                        color = Color.Gray,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // 预览对话框
        if (isPreviewing && decryptedFile != null) {
            val isImage = fileInfo.mimeType.startsWith("image") || fileInfo.mimeType.contains("image")
            val isVideo = fileInfo.mimeType.startsWith("video") || fileInfo.mimeType.contains("video")

            if (isImage) {
                // 双指缩放状态，使用 fileInfo.encryptedFileName 作为 key 切换文件时重置
                var scale by remember(fileInfo.encryptedFileName) { mutableStateOf(1f) }
                var offsetX by remember(fileInfo.encryptedFileName) { mutableStateOf(0f) }
                var offsetY by remember(fileInfo.encryptedFileName) { mutableStateOf(0f) }

                AlertDialog(
                    onDismissRequest = { isPreviewing = false },
                    title = { Text(fileInfo.originalFileName) },
                    text = {
                        Image(
                            painter = rememberAsyncImagePainter(decryptedFile),
                            contentDescription = fileInfo.originalFileName,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offsetX,
                                    translationY = offsetY
                                )
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        scale = (scale * zoom).coerceIn(0.5f, 5f)
                                        offsetX += pan.x
                                        offsetY += pan.y
                                    }
                                }
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { isPreviewing = false }) {
                            Text("关闭")
                        }
                    }
                )
            } else if (isVideo) {
                // 视频预览
                var isPlaying by remember { mutableStateOf(true) }

                AlertDialog(
                    onDismissRequest = { isPreviewing = false },
                    title = { Text(fileInfo.originalFileName) },
                    text = {
                        AndroidView(
                            factory = { ctx ->
                                android.widget.VideoView(ctx).apply {
                                    setVideoURI(android.net.Uri.fromFile(decryptedFile))
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = true
                                        start()
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { isPreviewing = false }) {
                            Text("关闭")
                        }
                    }
                )
            }
        }
    }

    @Suppress("UNUSED_PARAMETER")
    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    fun EncryptedFileItem(
        encryptedFileName: String,
        fileName: String,
        mimeType: String,
        thumbnailPath: String?,
        context: Context,
        masterPassword: String,
        isSelected: Boolean = false,
        isSelectionMode: Boolean = false,
        onClick: () -> Unit = {},
        onLongClick: () -> Unit,
        onFullscreenStart: () -> Unit = {}
    ) {
        val vaultFileManager = remember { VaultFileManager(context) }
        var isPreviewing by remember { mutableStateOf(false) }
        var isFullscreenPlaying by remember { mutableStateOf(false) }
        var decryptedFile by remember { mutableStateOf<File?>(null) }

        // 处理点击事件（用于预览）
        fun handleClick() {
            if (!isSelectionMode) {
                // 非选择模式：解密并预览文件
                decryptedFile = vaultFileManager.decryptFileToTemp(encryptedFileName, masterPassword, null)
                if (decryptedFile != null) {
                    isPreviewing = true
                }
            } else {
                // 选择模式：调用外部的 onClick
                onClick()
            }
        }

        val cardBorder = if (isSelected) {
            androidx.compose.foundation.BorderStroke(3.dp, Color.Green)
        } else null

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            border = cardBorder,
            colors = CardDefaults.cardColors(
                containerColor = if (isSelected) Color(0xFF0A84FF) else Color(0xFF1E1E1E)
            ),
            shape = RoundedCornerShape(8.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                        .combinedClickable(
                            onClick = { handleClick() },
                            onLongClick = onLongClick
                        ),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 显示缩略图或图标
                    if (thumbnailPath != null && File(thumbnailPath).exists()) {
                        Image(
                            painter = rememberAsyncImagePainter(File(thumbnailPath)),
                            contentDescription = fileName,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    } else {
                        // 根据MIME类型显示图标
                        Text(
                            text = if (mimeType.startsWith("video")) "🎥" else "📷",
                            fontSize = 32.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = fileName,
                        color = Color.White,
                        fontSize = 12.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center
                    )
                }

                // 选择模式时显示复选框
                if (isSelectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onClick() },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp),
                        colors = CheckboxDefaults.colors(
                            checkedColor = Color.Green,
                            uncheckedColor = Color.White
                        )
                    )
                }
            }
        }

        // 预览对话框
        if (isPreviewing && decryptedFile != null) {
            val isImage = mimeType.startsWith("image") || mimeType.contains("image")
            val isVideo = mimeType.startsWith("video") || mimeType.contains("video")

            AlertDialog(
                onDismissRequest = {
                    isPreviewing = false
                    // 只有在不是全屏播放时才删除临时文件
                    if (!isFullscreenPlaying) {
                        decryptedFile?.delete()
                    }
                    isFullscreenPlaying = false
                },
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(fileName, maxLines = 1, modifier = Modifier.weight(1f))
                        if (isVideo) {
                            // 全屏播放按钮
                            TextButton(
                                onClick = {
                                    val activity = context as? ComponentActivity
                                    if (activity != null && decryptedFile != null) {
                                        // 先获取文件路径用于传递
                                        val videoFile = decryptedFile!!
                                        val videoPath = videoFile.absolutePath
                                        // 标记为全屏播放状态，关闭预览但不删除临时文件
                                        isFullscreenPlaying = true
                                        isPreviewing = false
                                        onFullscreenStart()
                                        // 启动全屏播放
                                        val intent = FullscreenVideoActivity.createIntent(
                                            activity,
                                            videoFile,
                                            fileName
                                        )
                                        activity.startActivity(intent)
                                    }
                                }
                            ) {
                                Text("全屏 ▶", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                },
                text = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isImage) {
                            // 双指缩放状态，使用 encryptedFileName 作为 key 切换文件时重置
                            var scale by remember(encryptedFileName) { mutableStateOf(1f) }
                            var offsetX by remember(encryptedFileName) { mutableStateOf(0f) }
                            var offsetY by remember(encryptedFileName) { mutableStateOf(0f) }

                            Image(
                                painter = rememberAsyncImagePainter(decryptedFile!!),
                                contentDescription = "预览",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        translationX = offsetX,
                                        translationY = offsetY
                                    )
                                    .pointerInput(Unit) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            scale = (scale * zoom).coerceIn(0.5f, 5f)
                                            offsetX += pan.x
                                            offsetY += pan.y
                                        }
                                    }
                            )
                        } else if (isVideo) {
                            // 视频播放
                            VideoPlayer(
                                videoFile = decryptedFile!!,
                                modifier = Modifier.fillMaxSize(),
                                onFullscreenStart = onFullscreenStart
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            isPreviewing = false
                            isFullscreenPlaying = false
                            decryptedFile?.delete()
                        }
                    ) {
                        Text("关闭")
                    }
                },
                dismissButton = {}
            )
        }
    }

    /**
     * 视频播放器组件（带进度条和控制按钮）
     */
    @Composable
    fun VideoPlayer(
        videoFile: File,
        modifier: Modifier = Modifier,
        onFullscreenStart: () -> Unit = {}
    ) {
        var videoView: VideoView? by remember { mutableStateOf(null) }
        var isPlaying by remember { mutableStateOf(true) }
        var currentPosition by remember { mutableStateOf(0) }
        var duration by remember { mutableStateOf(0) }
        var isPrepared by remember { mutableStateOf(false) }
        var showControls by remember { mutableStateOf(true) }

        // 更新进度的Handler
        val handler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
        val updateProgress = object : Runnable {
            override fun run() {
                videoView?.let { vv ->
                    if (vv.isPlaying) {
                        currentPosition = vv.currentPosition
                        duration = vv.duration
                        handler.postDelayed(this, 500)
                    }
                }
            }
        }

        Column(modifier = modifier) {
            // 视频播放区域
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable { showControls = !showControls }
            ) {
                AndroidView(
                    factory = { context ->
                        VideoView(context).apply {
                            setVideoPath(videoFile.absolutePath)
                            setOnPreparedListener { mp ->
                                mp.isLooping = false
                                isPrepared = true
                                duration = mp.duration
                                start()
                                handler.post(updateProgress)
                            }
                            setOnCompletionListener {
                                isPlaying = false
                                seekTo(0)
                            }
                            setOnErrorListener { _, _, _ ->
                                false
                            }
                            videoView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    update = { view ->
                        videoView = view
                    }
                )

                // 加载提示
                if (!isPrepared) {
                    Text(
                        text = "正在加载视频...",
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            // 控制栏
            if (showControls && isPrepared) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(8.dp)
                ) {
                    // 进度条
                    Slider(
                        value = currentPosition.toFloat(),
                        onValueChange = { value ->
                            videoView?.seekTo(value.toInt())
                            currentPosition = value.toInt()
                        },
                        valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 播放/暂停按钮
                        TextButton(
                            onClick = {
                                videoView?.let { vv ->
                                    if (vv.isPlaying) {
                                        vv.pause()
                                        isPlaying = false
                                        handler.removeCallbacks(updateProgress)
                                    } else {
                                        vv.start()
                                        isPlaying = true
                                        handler.post(updateProgress)
                                    }
                                }
                            }
                        ) {
                            Text(
                                text = if (isPlaying) "⏸️ 暂停" else "▶️ 播放",
                                color = Color.White
                            )
                        }

                        // 时间显示
                        Text(
                            text = "${formatTime(currentPosition)} / ${formatTime(duration)}",
                            color = Color.White,
                            fontSize = 12.sp
                        )

                        // 重新开始按钮
                        TextButton(
                            onClick = {
                                videoView?.let { vv ->
                                    vv.seekTo(0)
                                    vv.start()
                                    isPlaying = true
                                    handler.post(updateProgress)
                                }
                            }
                        ) {
                            Text(
                                text = "🔄 重播",
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // 清理
        DisposableEffect(Unit) {
            onDispose {
                handler.removeCallbacks(updateProgress)
                videoView?.stopPlayback()
            }
        }
    }

    /**
     * 格式化时间
     */
    private fun formatTime(millis: Int): String {
        val seconds = millis / 1000
        val minutes = seconds / 60
        val remainingSeconds = seconds % 60
        return String.format("%02d:%02d", minutes, remainingSeconds)
    }

    @Composable
    fun PasswordInputDialog(
        onConfirm: (String) -> Unit,
        onDismiss: () -> Unit,
        title: String
    ) {
        var password by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(text = title) },
            text = {
                TextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码") },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { onConfirm(password) }
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismiss
                ) {
                    Text("取消")
                }
            }
        )
    }

@Composable
fun TabButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = MaterialTheme.colorScheme.primary,
    unselectedColor: Color = Color(0xFF333333)
) {
    Box(
        modifier = modifier
            .background(
                color = if (selected) selectedColor else unselectedColor,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) Color.White else Color.Gray,
            fontSize = 14.sp
        )
    }
}

@Composable
fun CalculatorButton(
    label: String,
    onClick: () -> Unit,
    isOperator: Boolean = false,
    isZero: Boolean = false
) {
    val backgroundColor = if (isOperator) Color(0xFFA6A6A6) else Color(0xFF333333)
    val textColor = if (isOperator) Color.Black else Color.White
    val fontSize = if (label == "0") 36.sp else 24.sp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .then(if (isZero) Modifier.fillMaxWidth() else Modifier)
            .clickable { onClick() }
            .background(backgroundColor, RoundedCornerShape(50))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold
        )
    }
}

fun evaluateExpression(expression: String): Double {
        // 简单的表达式求值，实际项目中应使用更安全的方法
        try {
            var expr = expression.replace("×", "*").replace("÷", "/")

            // 分割表达式并计算
            val tokens = expr.split(" ")
            var result = tokens[0].toDouble()

            var i = 1
            while (i < tokens.size) {
                val operator = tokens[i]
                val operand = tokens[i + 1].toDouble()

                result = when (operator) {
                    "+" -> result + operand
                    "-" -> result - operand
                    "*" -> result * operand
                    "/" -> if (operand != 0.0) result / operand else 0.0
                    else -> result
                }

                i += 2
            }

            return result
        } catch (e: Exception) {
            return 0.0
        }
    }