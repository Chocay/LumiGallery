package com.alpher.phototime.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.alpher.phototime.Geo
import com.alpher.phototime.GeoPoint
import com.alpher.phototime.GpsCluster
import com.alpher.phototime.ImageLoader
import com.alpher.phototime.PhotoItem
import com.alpher.phototime.rememberImage
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * 逐条预览里的分组。
 *
 * 「会被写进文件」和「推出来了但不会写」必须能分开看 —— 后者是用户判断
 * 「要不要打开低置信开关」的唯一依据。
 */
enum class PreviewSection(val label: String) {
    ALL("全部"),
    WRITE("自动推断"),
    LOW("低置信推断"),
    SKIP("无法推断");

    /**
     * 这一条属于哪几组。
     *
     * 一条记录可能同时属于「全部 / 低置信 / 会写入」—— 打开低置信开关之后，
     * 低置信的就既在「低置信」里也在「会写入」里，这是对的，不是重复计数。
     */
    fun matches(fix: GpsCluster.Fix, writeLow: Boolean): Boolean {
        val willWrite = fix.willWrite(writeLow)
        return when (this) {
            ALL -> true
            WRITE -> willWrite
            LOW -> fix.source.isLow
            SKIP -> !willWrite
        }
    }
}

/**
 * 从某个分组点开照片时，详情页该浏览的那一批。
 *
 * 必须是**当前分组**里看得见的那些，不能是整本相册 —— 从「会写入」点进去、
 * 左右滑却翻到「不写」的那些，等于把用户刚筛掉的东西又塞回来。
 * 这条规则容易写错，而且错了在界面上一眼看不出来，所以抽成纯函数单独测。
 *
 * @param rows 逐条预览的全部行（已排除原图坐标），顺序即时间轴顺序
 */
fun browsingItems(
    rows: List<Pair<PhotoItem, GpsCluster.Fix>>,
    section: PreviewSection,
    writeLow: Boolean
): List<PhotoItem> = rows.filter { (_, fix) -> section.matches(fix, writeLow) }
    .map { it.first }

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
        writeLow: Boolean,
        cell: Double = CELL,
        limit: Int = 300
    ): List<Dot> {
        if (entries.isEmpty()) return emptyList()
        val step = if (cell <= 0.0) CELL else cell
        val buckets = HashMap<Long, MutableList<Entry>>(entries.size)
        entries.forEach { e ->
            val geo = e.fix.geo ?: return@forEach
            if (!e.fix.willWrite(writeLow)) return@forEach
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

/** 第一行：拍摄的**年月日**（没有时间就退回文件名） */
private val PREVIEW_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

/** 第二行：只留**时分**，经纬度不上这一页 */
private val PREVIEW_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/**
 * 逐条预览：把「哪张会变成什么样、凭什么」摊开。
 *
 * 参数面板里只放 6 条摘要就够决定「要不要动手」，但一旦结果和预想不符，
 * 就得能查到底是哪一张、依据是什么、偏了多少。这个页面就是那个出口。
 *
 * @param items 参与推断的那些（缺坐标的），顺序即时间轴顺序
 * @param section 当前分组。**由外部持有**：点开一张照片会把这一页关掉，
 *                返回时若还停在「全部」，用户刚挑的那批就白筛了。
 * @param onOpen 点一行：把**当前分组里看得见的这一批**一起回传。
 *               左右滑动只在这一批里翻，而不是悄悄换成整个相册。
 * @param onEvidence 点「位置选点」：打开这一张的依据图，可点地图 / 拖针调整后写入
 */
@Composable
fun GpsPreviewScreen(
    plan: GpsCluster.Plan,
    items: List<PhotoItem>,
    writeLow: Boolean,
    section: PreviewSection,
    onSection: (PreviewSection) -> Unit,
    /** 滚动位置由外层持有：点开一张再返回时，要停在原来那一条 */
    listState: LazyListState,
    onClose: () -> Unit,
    onOpen: (List<PhotoItem>, PhotoItem) -> Unit,
    onEvidence: (PhotoItem) -> Unit,
    /** 多选之后「设为同一地点」：把这几张交给地图选点页，确认后一起写 */
    onSetSameLocation: (List<PhotoItem>) -> Unit
) {
    // 只列「缺坐标」的：原图坐标不需要预览，它不会变
    val rows = remember(plan, items, writeLow) {
        items.mapNotNull { item ->
            val fix = plan.byKey[item.path] ?: return@mapNotNull null
            if (fix.source == GpsCluster.Source.ORIGINAL) return@mapNotNull null
            item to fix
        }
    }
    val shown = remember(rows, section, writeLow) {
        rows.filter { (_, fix) -> section.matches(fix, writeLow) }
    }
    // 浏览集合在点开的那一刻定下来：这一批就是当前分组里看得见的那些，
    // 不再是整个相册。左右滑动只在这一批里翻。
    val browsing = remember(rows, section, writeLow) {
        browsingItems(rows, section, writeLow)
    }
    // ---- 多选 ----
    // 连拍识别出来后，最常用的操作就是「这几张本来就该是同一个地方」，
    // 所以这里复用相册那套「长按进入 → 勾选 → 底部操作条」的交互。
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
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
        // 统一 52dp 冷灰顶栏：18sp Medium 标题 + 15sp 蓝色操作 + 0.5dp 分割线
        AppTopBar(
            navigationIcon = {
                if (selecting) {
                    AppTopBarIconButton(onClick = { exitSelection() }) {
                        Icon(Icons.Filled.Close, contentDescription = "退出多选")
                    }
                } else {
                    AppTopBarIconButton(onClick = onClose) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                }
            },
            title = {
                Text(
                    if (selecting) "已选 ${selected.size} 项" else "逐条预览",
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
                }
            }
        )

        // 横向筛选标签：32dp 高、8dp 圆角、13sp tnum
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = AppSize.pageMargin, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PreviewSection.entries.forEach { s ->
                val n = rows.count { (_, f) -> s.matches(f, writeLow) }
                AppChip(
                    selected = section == s,
                    onClick = { onSection(s) }
                ) {
                    Text(
                        "${s.label} $n",
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "当前分组暂无内容",
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        color = colors.text3
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = AppSize.pageMargin),
                    contentPadding = PaddingValues(bottom = if (selecting) 96.dp else 20.dp)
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
                                writeLow = writeLow,
                                selecting = selecting,
                                selected = item.path in selected,
                                onOpen = { picked -> onOpen(browsing, picked) },
                                onEvidence = onEvidence,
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

            // 底部操作条：只有真的选中了才出现
            if (selecting && selected.isNotEmpty()) {
                val chosen = rows.filter { it.first.path in selected }.map { it.first }
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = AppSize.pageMargin, vertical = 10.dp),
                    shape = RoundedCornerShape(AppRadius.card),
                    color = colors.surfaceCard,
                    border = BorderStroke(0.5.dp, colors.line),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        Modifier.padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "已选 ${chosen.size} 项",
                                fontSize = AppText.Primary,
                                lineHeight = AppText.PrimaryLine,
                                fontWeight = FontWeight.Medium,
                                style = AppTnum.style,
                                color = colors.text1
                            )
                            Text(
                                "确认后将为所选照片写入同一位置",
                                fontSize = AppText.Secondary,
                                lineHeight = AppText.SecondaryLine,
                                color = colors.text3
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        AppButton(
                            text = "设为同一地点",
                            onClick = {
                                exitSelection()
                                onSetSameLocation(chosen)
                            },
                            enabled = chosen.isNotEmpty()
                        )
                    }
                }
            }
        }
    }
}

private val CompactEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PreviewRow(
    item: PhotoItem,
    fix: GpsCluster.Fix,
    writeLow: Boolean,
    selecting: Boolean,
    selected: Boolean,
    onOpen: (PhotoItem) -> Unit,
    onEvidence: (PhotoItem) -> Unit,
    onToggle: () -> Unit,
    onEnterSelection: () -> Unit
) {
    val willWrite = fix.willWrite(writeLow)
    val (pillText, pillKind) = when {
        !willWrite && fix.source == GpsCluster.Source.NONE -> "无法推断" to BadgeKind.Neutral
        !willWrite -> "低置信 · 不写" to BadgeKind.Warn
        fix.source.isLow -> fix.source.label to BadgeKind.Warn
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
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    val dateStr = item.exifTime?.format(PREVIEW_DATE)
                    val clock = item.exifTime?.format(PREVIEW_TIME).orEmpty()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (dateStr != null) {
                            // 年月日固定完整显示，绝不因右侧徽章或进入多选而被省略号截断
                            Text(
                                dateStr,
                                fontSize = AppText.Primary,
                                lineHeight = AppText.PrimaryLine,
                                fontWeight = FontWeight.SemiBold,
                                style = AppTnum.style,
                                maxLines = 1,
                                softWrap = false,
                                color = if (willWrite) colors.text1 else colors.text4
                            )
                        } else {
                            Text(
                                item.name,
                                fontSize = AppText.Primary,
                                lineHeight = AppText.PrimaryLine,
                                fontWeight = FontWeight.SemiBold,
                                style = AppTnum.style,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (willWrite) colors.text1 else colors.text4,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        if (clock.isNotEmpty()) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                clock,
                                fontSize = AppText.Primary,
                                lineHeight = AppText.PrimaryLine,
                                fontWeight = FontWeight.SemiBold,
                                style = AppTnum.style,
                                color = if (willWrite) colors.text3 else colors.text4,
                                maxLines = 1,
                                softWrap = false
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
                            "无可用位置参考"
                        },
                        style = AppTnum.coord,
                        color = if (coord != null) colors.text2 else colors.text4,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 下半区：始终保持同一行高与布局占位；多选时仅隐藏「位置选点」而不撤掉占位，避免条目高度跳动
            val detail = fix.detail
            Spacer(Modifier.height(5.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    detail.orEmpty(),
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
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
                        text = "位置选点",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        fontWeight = FontWeight.Medium,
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
