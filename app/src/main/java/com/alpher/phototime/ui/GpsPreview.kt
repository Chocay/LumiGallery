package com.alpher.phototime.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // 统一顶栏：返回箭头 + 20sp 标题。原来那行「会写入 N 张」和下面四个
        // 分组 chip 上的数字是同一件事，删掉
        AppTopBar(
            navigationIcon = {
                if (selecting) {
                    IconButton(onClick = { exitSelection() }) {
                        Icon(Icons.Filled.Close, contentDescription = "退出多选")
                    }
                } else {
                    IconButton(onClick = onClose) {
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
                    fontWeight = FontWeight.SemiBold
                )
            },
            actions = {
                if (selecting) {
                    val allShown = shown.isNotEmpty() && shown.all { it.first.path in selected }
                    TextButton(onClick = {
                        selected = if (allShown) {
                            // 全选态再点一次 = 只清掉当前组，别的组保留
                            selected - shown.map { it.first.path }.toSet()
                        } else {
                            selected + shown.map { it.first.path }
                        }
                    }) {
                        Text(
                            if (allShown) "取消全选" else "全选",
                            fontSize = AppText.Body,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    TextButton(onClick = { selecting = true }) {
                        Text("选择", fontSize = AppText.Body)
                    }
                }
            }
        )

        // 和相册筛选条一致：每个 chip 按**内容宽度**排（文字完整显示、不换行、不压缩），
        // 整条可以左右滑动 —— 名字改长后（「低置信推断」「无法推断」）固定宽度会挤成两行。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PreviewSection.entries.forEach { s ->
                val n = rows.count { (_, f) -> s.matches(f, writeLow) }
                AppChip(
                    selected = section == s,
                    onClick = { onSection(s) }
                ) {
                    Text(
                        "${s.label} $n",
                        fontSize = AppText.Label,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        HorizontalDivider()

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "这一组没有内容",
                        fontSize = AppText.Body,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    // 底部操作条是浮层，给列表多留一条，免得最后一行被压住
                    contentPadding = PaddingValues(bottom = if (selecting) 84.dp else 12.dp)
                ) {
                    items(shown, key = { it.first.path }) { (item, fix) ->
                        PreviewRow(
                            item = item,
                            fix = fix,
                            writeLow = writeLow,
                            selecting = selecting,
                            selected = item.path in selected,
                            // 带上这一组的完整列表：详情页左右滑就只在这一组里翻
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
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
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
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(AppRadius.card),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        Modifier.padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "已选 ${chosen.size} 项",
                                fontSize = AppText.Body,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "确认后这几张会写成同一个位置",
                                fontSize = AppText.Label,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AppButton(
                            text = "设为同一地点",
                            onClick = {
                                // 先退多选，再跳地图：回来时列表是干净的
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
    val (pillText, pillColor) = when {
        !willWrite && fix.source == GpsCluster.Source.NONE -> "不写" to Color(0xFF6B7280)
        !willWrite -> "低置信 · 不写" to Color(0xFFB26A00)
        fix.source.isLow -> fix.source.label to Color(0xFFB26A00)
        else -> fix.source.label to Color(0xFF1B7F4B)
    }

    Column(
        Modifier
            .fillMaxWidth()
            // 多选态：点一下勾选/取消；常态：点开详情、长按进入多选
            .combinedClickable(
                onClick = { if (selecting) onToggle() else onOpen(item) },
                onLongClick = { if (selecting) onToggle() else onEnterSelection() }
            )
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        // 一行三段：
        //   [缩略图] + 右侧两行（日期/时间、经纬度/误差/位置选点）
        //   缩略图下方一整行：推断依据
        Row(verticalAlignment = Alignment.Top) {
            // 缩略图一眼认出是哪张；rememberImage 只解码列表可见的那些
            val thumb = rememberImage(item.path, ImageLoader.THUMB_PX)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(AppRadius.icon))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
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
                // ---- 第一行：年月日（加粗）+ 时分（加粗、浅一级） ----
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        // 没有拍摄时间就退回文件名，免得这一行只剩一个空日期
                        item.exifTime?.format(PREVIEW_DATE) ?: item.name,
                        fontSize = AppText.Body,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (willWrite) MaterialTheme.colorScheme.onSurface
                        else Color(0xFF8A909C)
                    )
                    val clock = item.exifTime?.format(PREVIEW_TIME).orEmpty()
                    if (clock.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            clock,
                            fontSize = AppText.Body,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            // 加粗但降一级颜色：日期是「哪天」，时分是补充
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        pillText,
                        fontSize = AppText.Label,
                        color = pillColor,
                        modifier = Modifier
                            .background(pillColor.copy(alpha = 0.10f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                    if (selecting) {
                        Spacer(Modifier.width(8.dp))
                        SelectionBadge(selected)
                    }
                }
                Spacer(Modifier.height(3.dp))
                // ---- 第二行：经纬度 + 误差 + 位置选点 ----
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // 坐标和误差单独一层：坐标按内容宽度排（最多吃满这一层），
                    // 误差紧跟其后。直接在外层用 weight 会和按钮的 Spacer 平分宽度，
                    // 坐标就会被截成「116.3…」。
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        val coord = fix.geo?.takeIf { it.isValid }?.let { Geo.format(it) }
                        Text(
                            coord ?: "无坐标",
                            // 坐标是第二行的主体但要和日期分层次：12sp 等宽 + 次级色
                            fontSize = AppText.Label,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (coord != null) MaterialTheme.colorScheme.onSurfaceVariant
                            else Color(0xFF8A909C),
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        fix.accuracyMeters?.let { acc ->
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "±${GpsCluster.describeDistance(acc)}",
                                fontSize = AppText.Label,
                                fontFamily = FontFamily.Monospace,
                                color = if (willWrite) MaterialTheme.colorScheme.onSurfaceVariant
                                else Color(0xFF8A909C)
                            )
                        }
                    }
                    // 多选时不摆它：这一行正被勾成一批，单独给一张选点会打断批量操作
                    if (!selecting) {
                        TextButton(
                            onClick = { onEvidence(item) },
                            contentPadding = PaddingValues(start = 10.dp, end = 0.dp),
                            modifier = Modifier.height(26.dp)
                        ) {
                            Text(
                                "位置选点 ›",
                                fontSize = AppText.Label,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // ---- 第三行：推断依据，铺在缩略图下方 ----
        fix.detail?.let { d ->
            Spacer(Modifier.height(5.dp))
            Text(
                d,
                fontSize = AppText.Label,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
