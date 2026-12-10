package com.alpher.phototime.ui.location

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.alpher.phototime.location.GpsCluster
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.media.rememberImage
import com.alpher.phototime.model.Geo
import com.alpher.phototime.model.GeoPoint
import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.ui.components.AppAlertDialog
import com.alpher.phototime.ui.components.AppBadge
import com.alpher.phototime.ui.components.AppButton
import com.alpher.phototime.ui.components.AppButtonStyle
import com.alpher.phototime.ui.components.AppDivider
import com.alpher.phototime.ui.components.AppDropdownMenu
import com.alpher.phototime.ui.components.AppDropdownMenuItem
import com.alpher.phototime.ui.components.AppSelectSurface
import com.alpher.phototime.ui.components.AppSelectablePill
import com.alpher.phototime.ui.components.AppTopBar
import com.alpher.phototime.ui.components.AppTopBarIconButton
import com.alpher.phototime.ui.components.AppTopBarTextAction
import com.alpher.phototime.ui.components.BindBackdropListScroll
import com.alpher.phototime.ui.components.FloatingGlassBar
import com.alpher.phototime.ui.components.LocalBackdropBlurState
import com.alpher.phototime.ui.components.backdropSource
import com.alpher.phototime.ui.components.rememberBackdropBlurState
import com.alpher.phototime.ui.components.BadgeKind
import com.alpher.phototime.ui.components.SelectionBadge
import com.alpher.phototime.ui.components.SortDirectionIcon
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppRadius
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * 补全位置筛选条件（组内互斥三选一，可再次点击取消；组间可自由组合）：
 * - [PreviewStatusFilter]：自动推算 / 低置信推算 / 无法推算
 * - [PreviewMethodFilter]：停留簇共享 / 移动段插值 / 单侧外推
 */
enum class PreviewStatusFilter(val label: String, val shortLabel: String) {
    AUTO("自动推算", "自动推算"),
    LOW("低置信推算", "低置信度"),
    SKIP("无法推算", "无法推算");

    fun matches(fix: GpsCluster.Fix): Boolean = when (this) {
        AUTO -> fix.willWrite()
        LOW -> fix.source.isLow
        SKIP -> fix.source == GpsCluster.Source.NONE
    }
}

enum class PreviewMethodFilter(val label: String, val shortLabel: String) {
    STAY("停留簇共享", "停留共享"),
    INTERP("移动段插值", "移动插值"),
    EDGE("单侧外推", "单侧外推");

    fun matches(fix: GpsCluster.Fix): Boolean = when (this) {
        STAY -> fix.source == GpsCluster.Source.STAY
        INTERP -> fix.source == GpsCluster.Source.INTERP || fix.source == GpsCluster.Source.INTERP_LOW
        EDGE -> fix.source == GpsCluster.Source.EDGE || fix.source == GpsCluster.Source.EDGE_LOW
    }
}

data class PreviewFilterState(
    val status: PreviewStatusFilter? = null,
    val method: PreviewMethodFilter? = null
) {
    val isActive: Boolean get() = status != null || method != null

    fun matches(fix: GpsCluster.Fix): Boolean =
        (status == null || status.matches(fix)) &&
            (method == null || method.matches(fix))

    /** 状态组三选一切换：再次点击当前项则取消；切到「无法推断」时自动清除不兼容的推断方式 */
    fun toggleStatus(s: PreviewStatusFilter): PreviewFilterState = when {
        status == s -> copy(status = null)
        s == PreviewStatusFilter.SKIP -> PreviewFilterState(status = s, method = null)
        else -> copy(status = s)
    }

    /** 方式组三选一切换：再次点击当前项则取消；若此前选了「无法推断」则自动退出该互斥状态 */
    fun toggleMethod(m: PreviewMethodFilter): PreviewFilterState = when {
        method == m -> copy(method = null)
        status == PreviewStatusFilter.SKIP -> PreviewFilterState(status = null, method = m)
        else -> copy(method = m)
    }

    fun statusCounts(fixes: List<GpsCluster.Fix>): Map<PreviewStatusFilter, Int> {
        val m = method
        val counts = IntArray(PreviewStatusFilter.entries.size)
        for (fix in fixes) {
            if (m != null && !m.matches(fix)) continue
            for ((idx, s) in PreviewStatusFilter.entries.withIndex()) {
                if (s.matches(fix)) counts[idx]++
            }
        }
        return PreviewStatusFilter.entries.indices.associate { PreviewStatusFilter.entries[it] to counts[it] }
    }

    fun methodCounts(fixes: List<GpsCluster.Fix>): Map<PreviewMethodFilter, Int> {
        val s = status
        val counts = IntArray(PreviewMethodFilter.entries.size)
        for (fix in fixes) {
            if (s != null && !s.matches(fix)) continue
            for ((idx, m) in PreviewMethodFilter.entries.withIndex()) {
                if (m.matches(fix)) counts[idx]++
            }
        }
        return PreviewMethodFilter.entries.indices.associate { PreviewMethodFilter.entries[it] to counts[it] }
    }
}

/** 逐条预览的排序维度 */
enum class PreviewSort(val label: String, val descFirst: Boolean) {
    TIME("拍摄时间", true),
    GAP_TIME("间隔时间", true),
    GAP_DISTANCE("间隔距离", true),
    ACCURACY("误差半径", true);

    fun comparator(desc: Boolean): Comparator<Pair<PhotoItem, GpsCluster.Fix>> = when (this) {
        TIME -> Comparator<Pair<PhotoItem, GpsCluster.Fix>> { (a, _), (b, _) ->
            val ta = a.exifTime
            val tb = b.exifTime
            when {
                ta == null && tb == null -> 0
                ta == null -> 1
                tb == null -> -1
                desc -> tb.compareTo(ta)
                else -> ta.compareTo(tb)
            }
        }.thenComparing { (a, _), (b, _) -> a.name.compareTo(b.name, ignoreCase = true) }

        GAP_TIME -> Comparator<Pair<PhotoItem, GpsCluster.Fix>> { (_, fa), (_, fb) ->
            val ga = fa.gapSeconds
            val gb = fb.gapSeconds
            when {
                ga == null && gb == null -> 0
                ga == null -> 1
                gb == null -> -1
                desc -> gb.compareTo(ga)
                else -> ga.compareTo(gb)
            }
        }.thenComparing(TIME.comparator(desc = true))

        GAP_DISTANCE -> Comparator<Pair<PhotoItem, GpsCluster.Fix>> { (_, fa), (_, fb) ->
            val da = fa.gapMeters
            val db = fb.gapMeters
            when {
                da == null && db == null -> 0
                da == null -> 1
                db == null -> -1
                desc -> db.compareTo(da)
                else -> da.compareTo(db)
            }
        }.thenComparing(TIME.comparator(desc = true))

        ACCURACY -> Comparator<Pair<PhotoItem, GpsCluster.Fix>> { (_, fa), (_, fb) ->
            val aa = fa.accuracyMeters
            val ab = fb.accuracyMeters
            when {
                aa == null && ab == null -> 0
                aa == null -> 1
                ab == null -> -1
                desc -> ab.compareTo(aa)
                else -> aa.compareTo(ab)
            }
        }.thenComparing(TIME.comparator(desc = true))
    }
}

/**
 * 离开「逐条预览」前往选点或详情页时的位置快照，用于返回后平滑衔接下一条而不乱跳。
 */
data class PreviewReturnAnchor(
    val entryPaths: List<String>,
    val focusPath: String,
    val topVisiblePath: String?,
    val topVisibleOffset: Int
)

/**
 * 返回「逐条预览」时定位的目标索引与偏移：
 * - 焦点照片还在列表中：仅当焦点变更为其他照片（例如在详情页里滑动换了张）且不在当前锚点处时定位过去；若原样未变则返回 null 保持原位；
 * - 焦点照片已因添加位置而移除：优先找原列表中紧跟其后的第一条仍存在条目 `B`（没有则向前找），若原本顶行仍邻近 `B` 则保留顶行偏移，否则直接把 `B` 滚到顶部。
 */
fun resolvePreviewScroll(
    anchor: PreviewReturnAnchor,
    currentPaths: List<String>
): Pair<Int, Int>? {
    if (currentPaths.isEmpty()) return null
    val focusIdx = currentPaths.indexOf(anchor.focusPath)
    if (focusIdx >= 0) return null

    val origIdx = anchor.entryPaths.indexOf(anchor.focusPath)
    val nextPath = if (origIdx >= 0) {
        val currentSet = currentPaths.toHashSet()
        anchor.entryPaths.drop(origIdx + 1).firstOrNull { it in currentSet }
            ?: anchor.entryPaths.take(origIdx).asReversed().firstOrNull { it in currentSet }
    } else null

    val targetPath = nextPath ?: return null
    val targetIdx = currentPaths.indexOf(targetPath)
    if (targetIdx < 0) return null

    val topPath = anchor.topVisiblePath
    if (topPath != null) {
        val topIdx = currentPaths.indexOf(topPath)
        if (topIdx >= 0 && topIdx <= targetIdx && (targetIdx - topIdx) <= 4) {
            return topIdx to anchor.topVisibleOffset.coerceAtLeast(0)
        }
    }
    return targetIdx to 0
}

fun previewRows(
    rows: List<Pair<PhotoItem, GpsCluster.Fix>>,
    filters: PreviewFilterState = PreviewFilterState(),
    sort: PreviewSort = PreviewSort.TIME,
    sortDesc: Boolean = true
): List<Pair<PhotoItem, GpsCluster.Fix>> =
    rows.filter { (_, fix) -> filters.matches(fix) }
        .sortedWith(sort.comparator(sortDesc))

/**
 * 从当前筛选与排序后的预览列表点开照片时，详情页左右翻页使用的同一批顺序。
 */
fun browsingItems(
    rows: List<Pair<PhotoItem, GpsCluster.Fix>>,
    filters: PreviewFilterState = PreviewFilterState(),
    sort: PreviewSort = PreviewSort.TIME,
    sortDesc: Boolean = true
): List<PhotoItem> = previewRows(rows, filters, sort, sortDesc).map { it.first }

/** 落点聚合：把一张张照片的坐标归并成地图上的「处」 */
object GpsDots {

    /** 聚合网格边长（度）。0.001° ≈ 111 米，比停留簇直径（400 米）细，看得出簇的形状 */
    const val CELL: Double = 0.001

    data class Entry(val fix: GpsCluster.Fix, val time: LocalDateTime?)

    /**
     * 地图上的一个落点。
     *
     * [count] 是落在这格里的照片数 —— 一个点代表「几张照片都在这儿」，
     * 而不是同一处画十几个互相压住的针，那样看不出密度。
     */
    data class Dot(
        val geo: GeoPoint,
        val count: Int,
        /** 其中低置信的有几张 */
        val lowCount: Int,
        /** 这一格里最大的误差半径（米） */
        val maxAccuracy: Double?,
        val firstTime: LocalDateTime?,
        val lastTime: LocalDateTime?
    )

    /**
     * 把会被写进去的落点归并出来。
     *
     * 只收 [GpsCluster.Fix.willWrite] 为真的 —— 落点预览要回答的是
     * 「这些坐标将要落到哪」，把不写的也画上去会让地图比实际脏得多。
     *
     * @param limit 上限。几千张照片全画上去既慢又糊，取照片数最多的前 N 处
     */
    fun of(
        entries: List<Entry>,
        writeLow: Boolean = false,
        cell: Double = CELL,
        limit: Int = 300
    ): List<Dot> {
        if (entries.isEmpty()) return emptyList()
        val step = if (cell <= 0.0) CELL else cell
        val buckets = HashMap<Long, MutableList<Entry>>(entries.size)
        entries.forEach { e ->
            val geo = e.fix.geo ?: return@forEach
            if (!e.fix.willWrite()) return@forEach
            // 用两个整型网格坐标拼成一个 key，避免字符串拼接的分配
            val gx = (geo.lat / step).roundToInt()
            val gy = (geo.lon / step).roundToInt()
            val key = (gx.toLong() shl 32) xor (gy.toLong() and 0xFFFF_FFFFL)
            buckets.getOrPut(key) { ArrayList(2) }.add(e)
        }
        return buckets.values
            .map { group ->
                val geo = group.first().fix.geo!!
                var low = 0
                var acc: Double? = null
                var first: LocalDateTime? = null
                var last: LocalDateTime? = null
                group.forEach { e ->
                    if (e.fix.source.isLow) low++
                    e.fix.accuracyMeters?.let { a -> acc = if (acc == null) a else maxOf(acc!!, a) }
                    e.time?.let { t ->
                        if (first == null || t.isBefore(first)) first = t
                        if (last == null || t.isAfter(last)) last = t
                    }
                }
                Dot(geo, group.size, low, acc, first, last)
            }
            .sortedByDescending { it.count }
            .take(limit)
    }
}

/** 拍摄时间：时分在前、年月日紧随其后（没有时间就退回文件名） */
private val PREVIEW_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private val PREVIEW_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/**
 * 逐条预览：把「哪张会变成什么样、凭什么」摊开，支持状态 × 方式多条件筛选与多维度排序。
 */
@Composable
fun GpsPreviewScreen(
    plan: GpsCluster.Plan,
    items: List<PhotoItem>,
    filters: PreviewFilterState,
    onFilters: (PreviewFilterState) -> Unit,
    sort: PreviewSort,
    sortDesc: Boolean,
    onSort: (PreviewSort, Boolean) -> Unit,
    isActive: Boolean,
    busy: Boolean,
    returnAnchor: PreviewReturnAnchor?,
    onCaptureAnchor: (PreviewReturnAnchor) -> Unit,
    onConsumeAnchor: () -> Unit,
    /** 滚动位置由外层持有：点开一张再返回时，要停在原来那一条 */
    listState: LazyListState,
    onClose: () -> Unit,
    onOpen: (List<PhotoItem>, PhotoItem) -> Unit,
    onEvidence: (PhotoItem) -> Unit,
    /** 多选之后「设为相同地点」：把这几张交给地图选点页，确认后一起写 */
    onSetSameLocation: (List<PhotoItem>) -> Unit,
    /** 多选之后「设为各自对应」：按每张照片自身的推断或草稿位置分别写入 */
    onSetEachLocation: (List<PhotoItem>) -> Unit
) {
    // 只列「缺坐标」的：原图坐标不需要预览，它不会变
    val rows = remember(plan, items) {
        items.mapNotNull { item ->
            val fix = plan.byKey[item.path] ?: return@mapNotNull null
            if (fix.source == GpsCluster.Source.ORIGINAL) return@mapNotNull null
            item to fix
        }
    }
    val statusCounts = remember(rows, filters) {
        filters.statusCounts(rows.map { it.second })
    }
    val methodCounts = remember(rows, filters) {
        filters.methodCounts(rows.map { it.second })
    }
    val shown = remember(rows, filters, sort, sortDesc) {
        previewRows(rows, filters, sort, sortDesc)
    }
    val browsing = remember(shown) { shown.map { it.first } }

    LaunchedEffect(isActive, busy, shown, returnAnchor) {
        val anchor = returnAnchor ?: return@LaunchedEffect
        if (!isActive || busy) return@LaunchedEffect
        val target = resolvePreviewScroll(anchor, shown.map { it.first.path })
        if (target != null) {
            listState.scrollToItem(target.first, target.second)
        }
        onConsumeAnchor()
    }

    fun captureAnchor(focusPath: String) {
        val entryPaths = shown.map { it.first.path }
        val topIdx = listState.firstVisibleItemIndex
        val topPath = entryPaths.getOrNull(topIdx)?.takeIf { it != focusPath }
        val topOffset = if (topPath != null) listState.firstVisibleItemScrollOffset else 0
        onCaptureAnchor(
            PreviewReturnAnchor(
                entryPaths = entryPaths,
                focusPath = focusPath,
                topVisiblePath = topPath,
                topVisibleOffset = topOffset
            )
        )
    }
    // ---- 多选 ----
    // 连拍识别出来后，最常用的操作就是「这几张本来就该是同一个地方」，
    // 所以这里复用相册那套「长按进入 → 勾选 → 底部操作条」的交互。
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var eachConfirmPending by remember { mutableStateOf<Pair<List<PhotoItem>, Int>?>(null) }
    var sameConfirmPending by remember { mutableStateOf<Pair<List<PhotoItem>, SameLocationWarning>?>(null) }
    fun exitSelection() {
        selecting = false
        selected = emptySet()
    }
    androidx.activity.compose.BackHandler {
        if (selecting) exitSelection() else onClose()
    }

    val colors = AppColor.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.surfaceChrome)
            .statusBarsPadding()
    ) {
        // 统一 52dp 冷灰顶栏：18sp Medium 标题 + 15sp 蓝色操作 + 排序菜单 + 0.5dp 分割线
        AppTopBar(
            navigationIcon = {
                if (selecting) {
                    AppTopBarIconButton(onClick = { exitSelection() }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "退出多选",
                            modifier = Modifier.size(AppSize.topBarIcon)
                        )
                    }
                } else {
                    AppTopBarIconButton(onClick = onClose) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            modifier = Modifier.size(AppSize.topBarIcon)
                        )
                    }
                }
            },
            title = {
                Text(
                    if (selecting) "已选 ${selected.size} 项" else "补全位置",
                    fontSize = AppText.Title,
                    lineHeight = AppText.TitleLine,
                    fontWeight = FontWeight.Medium,
                    style = AppTnum.style,
                    color = colors.text1
                )
            },
            actions = {
                if (selecting) {
                    val allShown = shown.isNotEmpty() && shown.all { it.first.path in selected }
                    AppTopBarTextAction(
                        text = if (allShown) "取消全选" else "全选",
                        onClick = {
                            selected = if (allShown) {
                                selected - shown.map { it.first.path }.toSet()
                            } else {
                                selected + shown.map { it.first.path }
                            }
                        }
                    )
                } else {
                    AppTopBarTextAction(
                        text = "选择",
                        onClick = { selecting = true }
                    )
                    Box {
                        AppTopBarIconButton(onClick = { sortMenuOpen = true }) {
                            SortDirectionIcon(
                                desc = sortDesc,
                                tint = colors.text1,
                                contentDescription = "排序方式：${sort.label}"
                            )
                        }
                        AppDropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false }
                        ) {
                            PreviewSort.entries.forEach { s ->
                                val active = s == sort
                                AppDropdownMenuItem(
                                    text = s.label,
                                    leading = {
                                        Box(Modifier.width(20.dp)) {
                                            if (active) {
                                                SortDirectionIcon(
                                                    desc = sortDesc,
                                                    tint = colors.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        sortMenuOpen = false
                                        if (active) onSort(s, !sortDesc) else onSort(s, s.descFirst)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        )

        // 顶部状态 × 方式筛选标签卡片：复用全应用统一的高质感可选按钮体系
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSize.pageMargin, vertical = 8.dp)
                .clip(RoundedCornerShape(AppRadius.card))
                .background(colors.surfaceCard)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "状态",
                    fontSize = AppText.Micro,
                    lineHeight = AppText.MicroLine,
                    color = colors.text3,
                    modifier = Modifier.width(34.dp)
                )
                PreviewSegmentTrack(
                    items = PreviewStatusFilter.entries,
                    selected = filters.status,
                    labelOf = { it.shortLabel },
                    countOf = { statusCounts[it] ?: 0 },
                    onSelect = { onFilters(filters.toggleStatus(it)) },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "方式",
                    fontSize = AppText.Micro,
                    lineHeight = AppText.MicroLine,
                    color = colors.text3,
                    modifier = Modifier.width(34.dp)
                )
                PreviewSegmentTrack(
                    items = PreviewMethodFilter.entries,
                    selected = filters.method,
                    labelOf = { it.shortLabel },
                    countOf = { methodCounts[it] ?: 0 },
                    onSelect = { onFilters(filters.toggleMethod(it)) },
                    modifier = Modifier.weight(1f)
                )
            }
            if (filters.isActive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "命中 ${shown.size} / ${rows.size} 条",
                        style = AppTnum.secondary,
                        color = colors.text3,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "清空筛选",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        fontWeight = FontWeight.Normal,
                        color = colors.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onFilters(PreviewFilterState()) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        val showGpsBar = selecting && selected.isNotEmpty()
        val listBackdropBlur = rememberBackdropBlurState(enabled = showGpsBar)
        BindBackdropListScroll(listBackdropBlur, listState)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            CompositionLocalProvider(LocalBackdropBlurState provides listBackdropBlur) {
                Box(Modifier.fillMaxSize()) {
                    if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (filters.isActive) "当前筛选条件下暂无内容" else "暂无可预览的条目",
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        color = colors.text3
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .backdropSource(listBackdropBlur)
                        .background(colors.surfaceChrome)
                ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = AppSize.pageMargin),
                    contentPadding = PaddingValues(bottom = if (selecting) 132.dp else 24.dp)
                ) {
                    itemsIndexed(shown, key = { _, it -> it.first.path }) { idx, (item, fix) ->
                        val itemShape: Shape = when {
                            shown.size == 1 -> RoundedCornerShape(AppRadius.card)
                            idx == 0 -> RoundedCornerShape(topStart = AppRadius.card, topEnd = AppRadius.card)
                            idx == shown.lastIndex -> RoundedCornerShape(bottomStart = AppRadius.card, bottomEnd = AppRadius.card)
                            else -> RectangleShape
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(itemShape)
                                .background(colors.surfaceCard)
                        ) {
                            PreviewRow(
                                item = item,
                                fix = fix,
                                selecting = selecting,
                                selected = item.path in selected,
                                onOpen = { picked ->
                                    captureAnchor(picked.path)
                                    onOpen(browsing, picked)
                                },
                                onEvidence = { picked ->
                                    captureAnchor(picked.path)
                                    onEvidence(picked)
                                },
                                onToggle = {
                                    selected = if (item.path in selected) selected - item.path
                                    else selected + item.path
                                },
                                onEnterSelection = {
                                    selecting = true
                                    selected = selected + item.path
                                }
                            )
                            if (idx < shown.lastIndex) {
                                AppDivider(startIndent = 12.dp, endIndent = 12.dp)
                            }
                        }
                    }
                }
                }
            }

            // 底部操作条：只有真的选中了才出现，统一复用 FloatingGlassBar
            if (showGpsBar) {
                val chosenRows = rows.filter { it.first.path in selected }
                val chosen = chosenRows.map { it.first }
                val ownCount = chosenRows.count { (item, fix) ->
                    !item.isVideo && fix.source.isInferred && fix.geo?.isValid == true
                }
                FloatingGlassBar {
                    Column(
                        Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "已选 ${chosen.size} 项",
                                fontSize = AppText.Primary,
                                lineHeight = AppText.PrimaryLine,
                                fontWeight = FontWeight.Medium,
                                style = AppTnum.style,
                                color = colors.text1
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                when {
                                    ownCount == chosen.size -> "可写入相同位置或各照片推算的对应位置"
                                    ownCount > 0 -> "其中 $ownCount 项有各自推算位置"
                                    else -> "所选项暂无各自推算位置"
                                },
                                fontSize = AppText.Secondary,
                                lineHeight = AppText.SecondaryLine,
                                color = colors.text3,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AppButton(
                                text = "设为相同地点",
                                style = AppButtonStyle.Secondary,
                                enabled = chosen.isNotEmpty(),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val warning = assessSameLocationFixes(
                                        chosenRows.filter { !it.first.isVideo }.map { it.second }
                                    )
                                    if (warning != null) {
                                        sameConfirmPending = chosen to warning
                                    } else {
                                        exitSelection()
                                        onSetSameLocation(chosen)
                                    }
                                }
                            )
                            AppButton(
                                text = "设为各自对应",
                                style = AppButtonStyle.Primary,
                                enabled = ownCount > 0,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    eachConfirmPending = chosen to ownCount
                                }
                            )
                        }
                    }
                }
            }
                }
            }
        }
    }

    eachConfirmPending?.let { (pendingItems, pendingOwnCount) ->
        val skipCount = pendingItems.size - pendingOwnCount
        AppAlertDialog(
            onDismissRequest = { eachConfirmPending = null },
            title = { Text("确认设为各自对应") },
            text = {
                Text(
                    if (skipCount > 0) {
                        "将为已选 ${pendingItems.size} 项中有推算位置的 $pendingOwnCount 张照片分别写入各自对应坐标（其余 $skipCount 张暂无对应位置将跳过），是否继续？"
                    } else {
                        "将为已选的 $pendingOwnCount 张照片分别写入各自对应的推算位置，是否继续？"
                    },
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text2
                )
            },
            confirmButton = {
                AppButton(
                    text = "确认写入",
                    onClick = {
                        eachConfirmPending = null
                        exitSelection()
                        onSetEachLocation(pendingItems)
                    },
                    style = AppButtonStyle.Primary,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { eachConfirmPending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    sameConfirmPending?.let { (pendingItems, warning) ->
        AppAlertDialog(
            onDismissRequest = { sameConfirmPending = null },
            title = { Text("可能并非同一拍摄地点") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    warning.maxSpreadMeters?.let { spread ->
                        Text(
                            "· 所选照片的推算位置之间最大相距 ${GpsCluster.describeDistance(spread)}，相差较大，可能不在同一位置。",
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            color = colors.text2
                        )
                    }
                    if (warning.inferredCount > 0 && warning.missingCount > 0) {
                        Text(
                            "· 所选项中同时包含 ${warning.inferredCount} 张有推算位置的照片和 ${warning.missingCount} 张无法推算位置的照片。",
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            color = colors.text2
                        )
                    }
                    Text(
                        "是否仍要为这 ${pendingItems.size} 项设为相同地点？",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = colors.text3
                    )
                }
            },
            confirmButton = {
                AppButton(
                    text = "继续选点",
                    onClick = {
                        sameConfirmPending = null
                        exitSelection()
                        onSetSameLocation(pendingItems)
                    },
                    style = AppButtonStyle.Primary,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { sameConfirmPending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }
}

internal const val SAME_LOCATION_WARN_SPREAD_METERS = 400.0

internal data class SameLocationWarning(
    val inferredCount: Int,
    val missingCount: Int,
    val maxSpreadMeters: Double?
)

internal fun assessSameLocationFixes(
    fixes: List<GpsCluster.Fix>,
    maxSpreadMetersLimit: Double = SAME_LOCATION_WARN_SPREAD_METERS
): SameLocationWarning? {
    val inferredPoints = fixes.mapNotNull { fix ->
        if (fix.source.isInferred) fix.geo?.takeIf { it.isValid } else null
    }
    val missingCount = fixes.size - inferredPoints.size
    var maxSpread = 0.0
    for (i in 0 until inferredPoints.size) {
        for (j in i + 1 until inferredPoints.size) {
            val d = Geo.distanceMeters(inferredPoints[i], inferredPoints[j])
            if (d > maxSpread) maxSpread = d
        }
    }
    val largeSpread = inferredPoints.size >= 2 && maxSpread > maxSpreadMetersLimit
    val mixedMissing = inferredPoints.isNotEmpty() && missingCount > 0
    if (!largeSpread && !mixedMissing) return null
    return SameLocationWarning(
        inferredCount = inferredPoints.size,
        missingCount = missingCount,
        maxSpreadMeters = if (largeSpread) maxSpread else null
    )
}

private val CompactEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

@Composable
private fun <T> PreviewSegmentTrack(
    items: List<T>,
    selected: T?,
    labelOf: (T) -> String,
    countOf: (T) -> Int,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { entry ->
            val isSelected = selected == entry
            AppSelectablePill(
                selected = isSelected,
                onClick = { onSelect(entry) },
                modifier = Modifier.weight(1f),
                height = AppSize.chip,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 6.dp),
                surface = AppSelectSurface.OnCard,
                textStyle = AppTnum.micro
            ) {
                val baseColor = androidx.compose.material3.LocalContentColor.current
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = labelOf(entry),
                        style = AppTnum.micro,
                        color = baseColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = countOf(entry).toString(),
                        style = AppTnum.micro,
                        color = baseColor.copy(alpha = if (isSelected) 0.78f else 0.58f),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PreviewRow(
    item: PhotoItem,
    fix: GpsCluster.Fix,
    selecting: Boolean,
    selected: Boolean,
    onOpen: (PhotoItem) -> Unit,
    onEvidence: (PhotoItem) -> Unit,
    onToggle: () -> Unit,
    onEnterSelection: () -> Unit
) {
    val (pillText, pillKind) = when {
        fix.source == GpsCluster.Source.NONE -> "无法推算" to BadgeKind.Neutral
        fix.source.isLow -> fix.source.methodLabel to BadgeKind.Warn
        else -> fix.source.label to BadgeKind.Success
    }
    val colors = AppColor.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val thumb = rememberImage(item.path, ImageLoader.THUMB_PX)
    val coord = fix.geo?.takeIf { it.isValid }?.let { Geo.formatHemi(it) }
    val chkSlotWidth by animateDpAsState(
        targetValue = if (selecting) 28.dp else 0.dp,
        animationSpec = tween(durationMillis = 200, easing = CompactEase),
        label = "previewChkSlot"
    )

    val rowBg = when {
        selecting && selected -> colors.primarySoftBg
        pressed -> colors.surfacePressed
        else -> colors.surfaceCard
    }

    Row(
        Modifier
            .fillMaxWidth()
            .background(rowBg)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = { if (selecting) onToggle() else onOpen(item) },
                onLongClick = { if (selecting) onToggle() else onEnterSelection() }
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (chkSlotWidth > 0.dp) {
            Box(
                modifier = Modifier
                    .width(chkSlotWidth)
                    .padding(top = 10.dp),
                contentAlignment = Alignment.TopStart
            ) {
                SelectionBadge(selected)
            }
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(AppRadius.icon))
                        .background(colors.surfacePressed),
                    contentAlignment = Alignment.Center
                ) {
                    if (thumb != null) {
                        Image(
                            bitmap = thumb,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    val clock = item.exifTime?.format(PREVIEW_TIME)
                    val dateStr = item.exifTime?.format(PREVIEW_DATE)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (clock != null && dateStr != null) {
                            // 时刻放前用正常主色，年月日放后用浅一级副色，均加粗并保证完整显示
                            Text(
                                clock,
                                fontSize = AppText.Primary,
                                lineHeight = AppText.PrimaryLine,
                                fontWeight = FontWeight.Medium,
                                style = AppTnum.style,
                                maxLines = 1,
                                softWrap = false,
                                color = colors.text1
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                dateStr,
                                fontSize = AppText.Primary,
                                lineHeight = AppText.PrimaryLine,
                                fontWeight = FontWeight.Medium,
                                style = AppTnum.style,
                                color = colors.text2,
                                maxLines = 1,
                                softWrap = false
                            )
                        } else {
                            Text(
                                item.name,
                                fontSize = AppText.Primary,
                                lineHeight = AppText.PrimaryLine,
                                fontWeight = FontWeight.Medium,
                                style = AppTnum.style,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = colors.text1,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Spacer(Modifier.width(6.dp))
                        AppBadge(pillText, pillKind)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (coord != null) {
                            val acc = fix.accuracyMeters
                            if (acc != null) "$coord · ±${GpsCluster.describeDistance(acc)}" else coord
                        } else {
                            "无可用参考位置"
                        },
                        style = AppTnum.coord,
                        color = if (coord != null) colors.text2 else colors.text3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 下半区（第三行解释说明文本）：统一用 Secondary + 6dp 间距，避免三行显散乱；多选时保留占位防跳动
            val detail = fix.detail
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    detail.orEmpty(),
                    style = AppTnum.secondary,
                    color = colors.text3,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .graphicsLayer { alpha = if (selecting) 0f else 1f }
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(
                            enabled = !selecting,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onEvidence(item) }
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "添加位置",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        fontWeight = FontWeight.Normal,
                        color = colors.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(Modifier.width(1.dp))
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
