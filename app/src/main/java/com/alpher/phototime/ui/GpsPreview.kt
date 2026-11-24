package com.alpher.phototime.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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

private val PREVIEW_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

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
    onEvidence: (PhotoItem) -> Unit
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
    androidx.activity.compose.BackHandler { onClose() }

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
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回"
                    )
                }
            },
            title = {
                Text("逐条预览", fontSize = AppText.Title, fontWeight = FontWeight.SemiBold)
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
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(shown, key = { it.first.path }) { (item, fix) ->
                    PreviewRow(
                        item = item,
                        fix = fix,
                        writeLow = writeLow,
                        // 带上这一组的完整列表：详情页左右滑就只在这一组里翻
                        onOpen = { picked -> onOpen(browsing, picked) },
                        onEvidence = onEvidence
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewRow(
    item: PhotoItem,
    fix: GpsCluster.Fix,
    writeLow: Boolean,
    onOpen: (PhotoItem) -> Unit,
    onEvidence: (PhotoItem) -> Unit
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
            .clickable { onOpen(item) }
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 文件名左边放这张照片的缩略图，一眼就能认出是哪张；
            // rememberImage 按 path 缓存、只解码列表可见的那些，不会一次把整组都读进来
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
            Text(
                item.name,
                // 文件名是这一行的主信息，用正文档；之前压到 12sp 太小
                fontSize = AppText.Body,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (willWrite) MaterialTheme.colorScheme.onSurface else Color(0xFF8A909C),
                modifier = Modifier.weight(1f)
            )
            Text(
                pillText,
                fontSize = AppText.Label,
                color = pillColor,
                modifier = Modifier
                    .background(pillColor.copy(alpha = 0.10f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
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
        Spacer(Modifier.height(5.dp))
        Row {
            Text(
                item.exifTime?.format(PREVIEW_FMT) ?: "无时间",
                // 时间 → 坐标是这一行真正要核对的内容，跟正文同一档
                fontSize = AppText.Body,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text("  →  ", fontSize = AppText.Body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                fix.geo?.let { Geo.format(it) } ?: "保持没有坐标",
                fontSize = AppText.Body,
                fontFamily = FontFamily.Monospace,
                color = if (willWrite) MaterialTheme.colorScheme.onSurface else Color(0xFF8A909C),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        fix.detail?.let { d ->
            Spacer(Modifier.height(3.dp))
            Text(
                d,
                fontSize = AppText.Label,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        // 逐张核对：地图只画「这一张」参考的几张照片 + 推出来的落点。
        // 整行点击仍是打开照片详情，这个按钮单独走地图，两者不混。
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = { onEvidence(item) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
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
