package com.chocay.lumigallery

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import com.chocay.lumigallery.diag.CrashLog
import com.chocay.lumigallery.location.MapCore
import com.chocay.lumigallery.media.ImageLoader
import com.chocay.lumigallery.ui.screens.AppScreen
import com.chocay.lumigallery.ui.theme.AppTheme

class MainActivity : ComponentActivity() {

    private val hasReadAccess = mutableStateOf(false)
    private val hasFullFileAccess = mutableStateOf(false)

    private val readPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshPermissions()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 尽早装：后面任何一步崩了都要留证据，包括 setContent 里的首帧
        CrashLog.install(this)
        // 缩略图磁盘缓存目录（cacheDir/thumbs）：一万张照片来回滚时，
        // 内存缓存必然装不下，没有磁盘这一级就得反复解原图
        ImageLoader.init(this)
        // 沉浸式：状态栏 / 导航栏都透明，内容一直画到栏后面。
        // 图标明暗必须显式指定：透明 scrim 交给 auto 会被判成「深色背景」，
        // 浅色主题下就成了白底白字。
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val clear = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = if (night) SystemBarStyle.dark(clear)
            else SystemBarStyle.light(clear, clear),
            navigationBarStyle = if (night) SystemBarStyle.dark(clear)
            else SystemBarStyle.light(clear, clear)
        )
        // 再补一遍「真透明」：enableEdgeToEdge 在部分 ROM（HyperOS / MIUI 上见过）
        // 会被主题里的 windowBackground 或系统对比度增强覆盖回去，底部就留下一条白条。
        // 这三行是幂等的，重复设置没有副作用。
        forceTransparentBars()
        refreshPermissions()
        setContent {
            AppTheme {
                // 兜一层背景：任何页面万一没铺满，露出来的也是 app 背景色，
                // 而不是窗口默认的近白色（深色模式下那条就是明显的白边）
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    AppScreen(
                        hasAccess = hasReadAccess.value,
                        hasFullFileAccess = hasFullFileAccess.value,
                        onRequestAccess = { requestReadAccess() },
                        onRequestFullAccess = { requestFullAccess() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 从系统设置或权限弹窗返回后立刻刷新权限状态
        refreshPermissions()
    }

    private fun refreshPermissions() {
        val full = Environment.isExternalStorageManager()
        hasFullFileAccess.value = full
        hasReadAccess.value = full || hasMediaReadPermission()
    }

    private fun hasMediaReadPermission(): Boolean {
        fun granted(perm: String): Boolean =
            ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            granted(Manifest.permission.READ_MEDIA_IMAGES) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED))
        } else {
            granted(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun requestReadAccess() {
        if (hasMediaReadPermission()) {
            refreshPermissions()
            return
        }
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.ACCESS_MEDIA_LOCATION
            )
        } else {
            arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.ACCESS_MEDIA_LOCATION
            )
        }
        readPermissionsLauncher.launch(perms)
    }

    /**
     * 把系统栏再钉成透明一次。
     *
     * `enableEdgeToEdge()` 已经做过这件事，但它的结果会被两样东西覆盖：
     * 一是主题里的 `windowBackground`（我们的浅色主题是近白色，深色模式下就是一条白边），
     * 二是部分 ROM 的「导航栏对比度增强」——它会给透明导航栏垫一层半透明底。
     * 这里直接对 Window 再设一遍，并显式关掉对比度增强。
     *
     * `statusBarColor` / `navigationBarColor` 在 API 35 已废弃（强制 edge-to-edge），
     * 但在 30~34 上仍然有效，所以保留并局部抑制警告。
     */
    @Suppress("DEPRECATION")
    private fun forceTransparentBars() {
        val clear = android.graphics.Color.TRANSPARENT
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = clear
        window.navigationBarColor = clear
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
    }

    override fun onDestroy() {
        // 退出应用：只把那个单例 MapView 停下并摘下，**不销毁**。
        // 销毁会走 SDK 的原生 destroySurface 路径，在 Android 16 上会 SIGABRT
        // （见 MapCore 类注释里的墓碑）。进程结束时系统会把内存一起收走。
        if (isFinishing) MapCore.sleep()
        super.onDestroy()
    }

    private fun requestFullAccess() {
        val pkgUri = Uri.parse("package:$packageName")
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkgUri))
            return
        } catch (_: Exception) {
            // 部分 ROM 不认带 package 的入口，退化到全局页面
        }
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}
