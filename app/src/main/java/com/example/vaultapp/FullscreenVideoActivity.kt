package com.example.vaultapp

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.vaultapp.ui.theme.VaultAppTheme
import java.io.File

class FullscreenVideoActivity : ComponentActivity() {
    companion object {
        const val EXTRA_VIDEO_PATH = "video_path"
        const val EXTRA_FILE_NAME = "file_name"

        fun createIntent(activity: ComponentActivity, videoFile: File, fileName: String): Intent {
            return Intent(activity, FullscreenVideoActivity::class.java).apply {
                putExtra(EXTRA_VIDEO_PATH, videoFile.absolutePath)
                putExtra(EXTRA_FILE_NAME, fileName)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 全屏设置
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )

        // 隐藏状态栏和导航栏
        hideSystemUI()

        setContent {
            VaultAppTheme {
                val videoPath = intent.getStringExtra(EXTRA_VIDEO_PATH) ?: ""
                val fileName = intent.getStringExtra(EXTRA_FILE_NAME) ?: "视频"

                if (videoPath.isNotEmpty()) {
                    FullscreenVideoPlayer(
                        videoPath = videoPath,
                        fileName = fileName,
                        onClose = { finish() }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("视频文件无效", color = Color.White)
                    }
                }
            }
        }
    }

    private fun hideSystemUI() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemUI()
        }
    }
}

@Composable
fun FullscreenVideoPlayer(
    videoPath: String,
    fileName: String,
    onClose: () -> Unit
) {
    var videoView: VideoView? by remember { mutableStateOf(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var currentPosition by remember { mutableStateOf(0) }
    var duration by remember { mutableStateOf(0) }
    var isPrepared by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }

    val context = LocalContext.current

    // 自动隐藏控制栏
    val handler = remember { Handler(Looper.getMainLooper()) }
    val hideControlsRunnable = remember {
        Runnable {
            if (isPlaying) {
                showControls = false
            }
        }
    }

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

    // 返回键处理
    BackHandler {
        onClose()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                showControls = !showControls
                if (showControls && isPlaying) {
                    handler.removeCallbacks(hideControlsRunnable)
                    handler.postDelayed(hideControlsRunnable, 3000)
                }
            }
    ) {
        // 视频播放区域
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoPath(videoPath)
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        isPrepared = true
                        duration = mp.duration
                        start()
                        handler.post(updateProgress)
                        // 自动隐藏控制栏
                        handler.postDelayed(hideControlsRunnable, 3000)
                    }
                    setOnCompletionListener {
                        isPlaying = false
                        seekTo(0)
                        showControls = true
                        handler.removeCallbacks(hideControlsRunnable)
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
                fontSize = 18.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // 顶部关闭按钮
        if (showControls) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(8.dp)
                    .align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "关闭",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = fileName,
                        color = Color.White,
                        fontSize = 16.sp,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp)
                    )
                }
            }
        }

        // 底部控制栏
        if (showControls && isPrepared) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(16.dp)
                    .align(Alignment.BottomCenter)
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
                    IconButton(
                        onClick = {
                            videoView?.let { vv ->
                                if (vv.isPlaying) {
                                    vv.pause()
                                    isPlaying = false
                                    handler.removeCallbacks(updateProgress)
                                    handler.removeCallbacks(hideControlsRunnable)
                                } else {
                                    vv.start()
                                    isPlaying = true
                                    handler.post(updateProgress)
                                    handler.postDelayed(hideControlsRunnable, 3000)
                                }
                            }
                        }
                    ) {
                        Text(
                            text = if (isPlaying) "⏸" else "▶",
                            color = Color.White,
                            fontSize = 32.sp
                        )
                    }

                    // 时间显示
                    Text(
                        text = "${formatTime(currentPosition)} / ${formatTime(duration)}",
                        color = Color.White,
                        fontSize = 14.sp
                    )

                    // 重新开始按钮
                    IconButton(
                        onClick = {
                            videoView?.let { vv ->
                                vv.seekTo(0)
                                vv.start()
                                isPlaying = true
                                handler.post(updateProgress)
                                handler.postDelayed(hideControlsRunnable, 3000)
                            }
                        }
                    ) {
                        Text(
                            text = "🔄",
                            fontSize = 24.sp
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
            handler.removeCallbacks(hideControlsRunnable)
            videoView?.stopPlayback()
        }
    }
}

private fun formatTime(millis: Int): String {
    val seconds = millis / 1000
    val minutes = seconds / 60
    val remainingSeconds = seconds % 60
    return String.format("%02d:%02d", minutes, remainingSeconds)
}
