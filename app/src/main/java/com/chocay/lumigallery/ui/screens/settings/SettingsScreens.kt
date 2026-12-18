package com.chocay.lumigallery.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.RoundedCorner
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import com.chocay.lumigallery.BuildConfig
import com.chocay.lumigallery.R
import com.chocay.lumigallery.backup.BackupRestore
import com.chocay.lumigallery.diag.CrashLog
import com.chocay.lumigallery.diag.Diagnose
import com.chocay.lumigallery.file.AlbumStore
import com.chocay.lumigallery.file.MediaRenamer
import com.chocay.lumigallery.file.MediaTransfer
import com.chocay.lumigallery.file.TrashBin
import com.chocay.lumigallery.location.GpsCluster
import com.chocay.lumigallery.location.GpsEvidence
import com.chocay.lumigallery.location.GpsFixer
import com.chocay.lumigallery.location.LocationSampleExport
import com.chocay.lumigallery.location.MapConfig
import com.chocay.lumigallery.location.MapCore
import com.chocay.lumigallery.location.TrackPoint
import com.chocay.lumigallery.location.TrailExport
import com.chocay.lumigallery.location.TrailFile
import com.chocay.lumigallery.location.TrailTrack
import com.chocay.lumigallery.media.ImageLoader
import com.chocay.lumigallery.media.MediaRefresh
import com.chocay.lumigallery.media.PhotoCache
import com.chocay.lumigallery.media.PhotoScanner
import com.chocay.lumigallery.media.VisualFingerprint
import com.chocay.lumigallery.media.rememberImage
import com.chocay.lumigallery.model.AlbumEntry
import com.chocay.lumigallery.model.GeoPoint
import com.chocay.lumigallery.model.GroupMode
import com.chocay.lumigallery.model.Keyword
import com.chocay.lumigallery.model.OrderedSelection
import com.chocay.lumigallery.model.ParamsFormat
import com.chocay.lumigallery.model.PhotoFilter
import com.chocay.lumigallery.model.PhotoFilterGroup
import com.chocay.lumigallery.model.PhotoItem
import com.chocay.lumigallery.model.RenameTemplate
import com.chocay.lumigallery.model.SortKey
import com.chocay.lumigallery.model.TargetTimes
import com.chocay.lumigallery.model.TimePlan
import com.chocay.lumigallery.model.TimeSource
import com.chocay.lumigallery.model.VisualSimilarity
import com.chocay.lumigallery.model.groupModeOf
import com.chocay.lumigallery.time.Applier
import com.chocay.lumigallery.time.PhotoSync
import com.chocay.lumigallery.time.TimeResolver
import com.chocay.lumigallery.time.WriteDecider
import com.chocay.lumigallery.update.AppUpdater
import com.chocay.lumigallery.ui.components.AppAlertDialog
import com.chocay.lumigallery.ui.components.AppButton
import com.chocay.lumigallery.ui.components.AppButtonStyle
import com.chocay.lumigallery.ui.components.AppChip
import com.chocay.lumigallery.ui.components.AppDivider
import com.chocay.lumigallery.ui.components.AppDropdownDivider
import com.chocay.lumigallery.ui.components.AppDropdownMenu
import com.chocay.lumigallery.ui.components.AppDropdownMenuItem
import com.chocay.lumigallery.ui.components.AppPullToRefreshBox
import com.chocay.lumigallery.ui.components.AppTextField
import com.chocay.lumigallery.ui.components.AppTextLink
import com.chocay.lumigallery.ui.components.AppToastData
import com.chocay.lumigallery.ui.components.AppToastHost
import com.chocay.lumigallery.ui.components.AppTopBar
import com.chocay.lumigallery.ui.components.AppTopBarIconButton
import com.chocay.lumigallery.ui.components.AppTopBarTextAction
import com.chocay.lumigallery.ui.components.FAST_SCROLL_DATE_FMT
import com.chocay.lumigallery.ui.components.FastScrollBubbleInfo
import com.chocay.lumigallery.ui.components.GalleryFastScroller
import com.chocay.lumigallery.ui.components.ProgressDialog
import com.chocay.lumigallery.ui.components.RenameDialog
import com.chocay.lumigallery.ui.components.RenameSample
import com.chocay.lumigallery.ui.components.SectionCard
import com.chocay.lumigallery.ui.components.SelectionBadge
import com.chocay.lumigallery.ui.components.SortDirectionIcon
import com.chocay.lumigallery.ui.components.TOP_BAR_HEIGHT
import com.chocay.lumigallery.ui.components.TimeEditorDialog
import com.chocay.lumigallery.ui.components.TimePart
import com.chocay.lumigallery.ui.components.buildFastScrollYearAnchors
import com.chocay.lumigallery.ui.components.rememberPhotoFastScrollBubbleProvider
import com.chocay.lumigallery.ui.location.GpsConfigScreen
import com.chocay.lumigallery.ui.location.GpsDots
import com.chocay.lumigallery.ui.location.GpsPreviewScreen
import com.chocay.lumigallery.ui.location.GpsScope
import com.chocay.lumigallery.ui.location.GpsSheet
import com.chocay.lumigallery.ui.location.GpsSummary
import com.chocay.lumigallery.ui.location.MapCameraMemo
import com.chocay.lumigallery.ui.location.MapDot
import com.chocay.lumigallery.ui.location.MapPin
import com.chocay.lumigallery.ui.location.MapStage
import com.chocay.lumigallery.ui.location.PickState
import com.chocay.lumigallery.ui.location.PreviewFilterState
import com.chocay.lumigallery.ui.location.PreviewReturnAnchor
import com.chocay.lumigallery.ui.location.PreviewSort
import com.chocay.lumigallery.ui.location.PreviewStatusFilter
import com.chocay.lumigallery.ui.nav.AppRoute
import com.chocay.lumigallery.ui.theme.AppColor
import com.chocay.lumigallery.ui.theme.AppRadius
import com.chocay.lumigallery.ui.theme.AppSize
import com.chocay.lumigallery.ui.theme.AppText
import com.chocay.lumigallery.ui.theme.AppTnum
import com.chocay.lumigallery.ui.viewer.PhotoViewer
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext


@Composable
internal fun PanelScaffold(
    title: String,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AppColor.colors
    androidx.activity.compose.BackHandler(onBack = onBack)
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.surfaceChrome)
            .statusBarsPadding()
    ) {
        AppTopBar(
            navigationIcon = {
                AppTopBarIconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        modifier = Modifier.size(AppSize.topBarIcon)
                    )
                }
            },
            title = {
                Column {
                    Text(
                        title,
                        fontSize = AppText.Title,
                        lineHeight = AppText.TitleLine,
                        fontWeight = FontWeight.Medium,
                        color = colors.text1
                    )
                    subtitle?.let {
                        Text(
                            it,
                            style = AppTnum.secondary,
                            color = colors.text3
                        )
                    }
                }
            },
            actions = actions
        )
        content()
    }
}

/** 「推算位置」全屏页：参考范围、参数配置、统计汇总与位置修改入口 */
@Composable
internal fun GpsPanelScreen(
    plan: GpsCluster.Plan,
    summary: GpsSummary,
    params: GpsCluster.Params,
    onConfig: () -> Unit,
    photoCount: Int,
    hasGpsCount: Int,
    videoCount: Int,
    scope: GpsScope,
    albumCount: Int,
    allCount: Int,
    onScope: (GpsScope) -> Unit,
    working: Boolean,
    onPreview: () -> Unit,
    onDots: () -> Unit,
    dotCount: Int,
    scroll: ScrollState,
    onBack: () -> Unit
) {
    PanelScaffold(
        title = "推算位置",
        subtitle = "根据带定位的照片推算",
        onBack = onBack
    ) {
        GpsSheet(
            plan = plan,
            summary = summary,
            params = params,
            onConfig = onConfig,
            photoCount = photoCount,
            hasGpsCount = hasGpsCount,
            videoCount = videoCount,
            scope = scope,
            albumCount = albumCount,
            allCount = allCount,
            onScope = onScope,
            working = working,
            onPreview = onPreview,
            onDots = onDots,
            dotCount = dotCount,
            scroll = scroll
        )
    }
}

@Composable
internal fun SettingsScreen(
    hasAccess: Boolean,
    onRequestAccess: () -> Unit,
    exportingSamples: Boolean,
    onExportSamples: () -> Unit,
    onShowCrash: () -> Unit,
    onOpenTrash: () -> Unit,
    hiddenAlbumCount: Int,
    onOpenHiddenAlbums: () -> Unit,
    onOpenAbout: () -> Unit,
    checkingUpdate: Boolean = false,
    onCheckUpdate: () -> Unit = {},
    scroll: ScrollState,
    onBack: () -> Unit
) {
    val colors = AppColor.colors
    PanelScaffold(title = "设置", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .padding(horizontal = AppSize.pageMargin, vertical = AppSize.cardGap),
            verticalArrangement = Arrangement.spacedBy(AppSize.cardGap)
        ) {
            if (!hasAccess) {
                SectionCard(title = "权限") {
                    Text(
                        "需要「所有文件访问」权限才能修改文件中的时间与位置",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = colors.text2
                    )
                    Spacer(Modifier.height(10.dp))
                    AppButton("去授权", onClick = onRequestAccess, fillWidth = true)
                }
            }

            SectionCard(title = "相册显示") {
                Text(
                    if (hiddenAlbumCount > 0) "已屏蔽 $hiddenAlbumCount 个相册，首页与全部照片中不再展示。"
                    else "可将不需要在首页展示的相册目录添加到屏蔽列表。",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text3
                )
                Spacer(Modifier.height(10.dp))
                AppButton(
                    text = "屏蔽相册",
                    onClick = onOpenHiddenAlbums,
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }

            SectionCard(title = "回收站") {
                AppButton("打开回收站", onClick = onOpenTrash, style = AppButtonStyle.Secondary, fillWidth = true)
            }

            SectionCard(title = "数据导出") {
                Text(
                    "仅导出所有带拍摄时间照片的时间、时区与位置坐标，不含照片本体与设备信息，可用于分析优化位置推算算法。",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text3
                )
                Spacer(Modifier.height(10.dp))
                AppButton(
                    text = if (exportingSamples) "正在导出…" else "导出照片元数据",
                    onClick = onExportSamples,
                    enabled = hasAccess && !exportingSamples,
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }

            SectionCard(title = "崩溃日志") {
                Text(
                    "崩溃日志仅保存在本地，可复制用于问题排查。",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text3
                )
                Spacer(Modifier.height(4.dp))
                AppTextLink(
                    text = "查看上次崩溃日志",
                    showChevron = true,
                    onClick = onShowCrash
                )
            }

            Surface(
                onClick = onOpenAbout,
                shape = RoundedCornerShape(AppRadius.card),
                color = colors.surfaceCard,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "关于应用",
                        fontWeight = FontWeight.Medium,
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        color = colors.text1,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "v${BuildConfig.VERSION_NAME}",
                        style = AppTnum.secondary,
                        color = colors.text3
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "›",
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        color = colors.text3
                    )
                }
            }
        }
    }
}

@Composable
internal fun HiddenAlbumsScreen(
    albums: List<AlbumEntry>,
    hiddenAlbums: Set<String>,
    onToggleHidden: (albumPath: String, hide: Boolean) -> Unit,
    onRestoreAll: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = AppColor.colors
    val sortedAlbums = remember(albums) {
        albums.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }
    val hiddenCount = remember(albums, hiddenAlbums) {
        albums.count { it.path in hiddenAlbums }
    }
    PanelScaffold(
        title = "屏蔽相册",
        subtitle = if (hiddenCount > 0) "已屏蔽 $hiddenCount 个" else "开启后不在首页展示",
        actions = {
            if (hiddenCount > 0) {
                AppTopBarTextAction(text = "全部恢复", onClick = onRestoreAll)
            }
        },
        onBack = onBack
    ) {
        if (albums.isEmpty()) {
            AlbumEmptyState(
                title = "暂无已扫描的相册",
                detail = "返回首页扫描完成后可在此管理屏蔽相册",
                action = null,
                onAction = {}
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = AppSize.pageMargin,
                    end = AppSize.pageMargin,
                    top = 12.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sortedAlbums, key = { it.path }) { album ->
                    val blocked = album.path in hiddenAlbums
                    Surface(
                        shape = RoundedCornerShape(AppRadius.card),
                        color = colors.surfaceCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(AppRadius.card))
                            .clickable { onToggleHidden(album.path, !blocked) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(AppRadius.icon))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                val cover = album.coverPath
                                val bmp = if (cover != null) rememberImage(cover, ImageLoader.THUMB_PX) else null
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = album.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(
                                        album.name.take(1),
                                        fontSize = AppText.Primary,
                                        color = colors.text3
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = album.name,
                                        fontSize = AppText.Primary,
                                        lineHeight = AppText.PrimaryLine,
                                        fontWeight = FontWeight.Medium,
                                        color = if (blocked) colors.text3 else colors.text1,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Text(
                                        text = "${album.photoCount} 项目",
                                        style = AppTnum.secondary,
                                        color = colors.text3,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = album.subPath.ifBlank { album.path },
                                    fontSize = AppText.Secondary,
                                    lineHeight = AppText.SecondaryLine,
                                    color = colors.text3,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(24.dp)
                                    .clip(CircleShape)
                                    .background(if (blocked) colors.primary else colors.line)
                                    .padding(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .align(if (blocked) Alignment.CenterEnd else Alignment.CenterStart)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AboutScreen(
    scroll: ScrollState,
    checkingUpdate: Boolean = false,
    onCheckUpdate: () -> Unit = {},
    onBack: () -> Unit
) {
    val colors = AppColor.colors
    val ctx = LocalContext.current
    val appName = stringResource(R.string.app_name)
    val repoSlug = "${AppUpdater.GITHUB_OWNER}/${AppUpdater.GITHUB_REPO}"
    val repoUrl = "https://github.com/$repoSlug"
    val cachedLatestTag = remember(checkingUpdate) { AppUpdater.getCachedLatestTag(ctx) }
    var confirmOpenRepo by remember { mutableStateOf(false) }

    PanelScaffold(title = "关于应用", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .padding(horizontal = AppSize.pageMargin, vertical = AppSize.cardGap),
            verticalArrangement = Arrangement.spacedBy(AppSize.cardGap)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_background),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = appName,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        appName,
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.text1
                    )
                    Surface(
                        onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(
                                ClipData.newPlainText("版本信息", "$appName v${BuildConfig.VERSION_NAME}")
                            )
                            Toast.makeText(ctx, "已复制版本信息", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = colors.surfaceCard
                    ) {
                        Text(
                            "v${BuildConfig.VERSION_NAME}",
                            style = AppTnum.secondary,
                            color = colors.text2,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            SectionCard(title = "应用简介") {
                Text(
                    "本地相册整理、拍摄时间修复与地图足迹",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text2
                )
            }

            SectionCard(title = "应用与开源") {
                AboutActionRow(
                    title = "检查更新",
                    value = when {
                        checkingUpdate -> "检查中…"
                        !cachedLatestTag.isNullOrBlank() -> cachedLatestTag
                        else -> "Release"
                    },
                    valueColor = colors.primary,
                    showChevron = false,
                    enabled = !checkingUpdate,
                    onClick = onCheckUpdate
                )
                AppDivider(modifier = Modifier.padding(vertical = 2.dp))
                AboutActionRow(
                    title = "开源仓库",
                    value = repoSlug,
                    valueColor = colors.text3,
                    showChevron = true,
                    onClick = { confirmOpenRepo = true }
                )
            }

            SectionCard(title = "联网与隐私") {
                Text(
                    "照片、视频及其元数据均在本机处理，应用不会收集或上传任何媒体内容，不含统计、广告或账号体系。",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text2
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "仅在以下场景按需联网：加载内置地图与解析地名时访问高德地图 SDK，检查应用更新时访问 GitHub。",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text3
                )
            }
        }
    }

    if (confirmOpenRepo) {
        AppAlertDialog(
            onDismissRequest = { confirmOpenRepo = false },
            title = { Text("前往开源仓库") },
            text = {
                Text("将使用系统浏览器打开 GitHub 仓库页面：\n$repoUrl")
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    style = AppButtonStyle.Secondary,
                    onClick = { confirmOpenRepo = false }
                )
            },
            confirmButton = {
                AppButton(
                    text = "打开",
                    style = AppButtonStyle.Primary,
                    onClick = {
                        confirmOpenRepo = false
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            ctx.startActivity(intent)
                        }.onFailure {
                            Toast.makeText(ctx, "未找到可用浏览器", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        )
    }
}

@Composable
private fun AboutActionRow(
    title: String,
    value: String,
    valueColor: Color,
    showChevron: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = AppColor.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadius.icon))
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            color = colors.text1,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            fontWeight = FontWeight.Medium,
            color = valueColor
        )
        if (showChevron) {
            Spacer(Modifier.width(6.dp))
            Text(
                "›",
                fontSize = AppText.Primary,
                lineHeight = AppText.PrimaryLine,
                color = colors.text3
            )
        }
    }
}


@Composable
internal fun ClearPickRow(
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit
) {
    val colors = AppColor.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(AppRadius.icon))
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(34.dp), contentAlignment = Alignment.CenterStart) {
            SelectionBadge(selected = checked && enabled)
        }
        Text(
            title,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            color = if (enabled) colors.text1 else colors.text4,
            modifier = Modifier.weight(1f)
        )
        Text(
            detail,
            style = AppTnum.secondary,
            color = if (enabled) colors.text3 else colors.text4
        )
    }
}
