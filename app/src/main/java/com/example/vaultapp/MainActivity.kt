package com.example.vaultapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.vaultapp.ui.theme.VaultAppTheme

class MainActivity : ComponentActivity() {
    companion object {
        private const val REQUEST_PERMISSIONS = 100
        private const val REQUEST_MANAGE_STORAGE = 101
    }

    // 权限请求Launcher
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        // 权限结果回调
        for ((permission, granted) in permissions) {
            android.util.Log.d("MainActivity", "$permission: $granted")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 请求必要的权限
        requestPermissions()

        enableEdgeToEdge()
        setContent {
            VaultAppTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CalculatorScreen()
                }
            }
        }
    }

    private fun requestPermissions() {
        val permissions = mutableMapOf<String, Boolean>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+
            permissions[Manifest.permission.READ_MEDIA_IMAGES] = false
            permissions[Manifest.permission.READ_MEDIA_VIDEO] = false
        } else {
            // Android 12 及以下
            permissions[Manifest.permission.READ_EXTERNAL_STORAGE] = false
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                permissions[Manifest.permission.WRITE_EXTERNAL_STORAGE] = false
            }
        }

        // 过滤出需要请求的权限
        val permissionsToRequest = permissions.filter { (permission, _) ->
            ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED
        }

        if (permissionsToRequest.isNotEmpty()) {
            permissionLauncher.launch(permissionsToRequest.keys.toTypedArray())
        }

        // 请求管理外部存储权限（用于删除原文件）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                try {
                    val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                    intent.data = Uri.parse("package:$packageName")
                    startActivityForResult(intent, REQUEST_MANAGE_STORAGE)
                } catch (e: Exception) {
                    try {
                        val intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                        startActivityForResult(intent, REQUEST_MANAGE_STORAGE)
                    } catch (e2: Exception) {
                        // 忽略错误
                    }
                }
            }
        }
    }
}