package com.alpher.phototime.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alpher.phototime.GpsCluster
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.roundToInt

/** 预览里的一行：这张会被补成什么、凭什么、误差多大 */
data class GpsPreviewRow(
    val name: String,
    val time: LocalDateTime?,
    val source: GpsCluster.Source,
    val detail: String?,
    val accuracyMeters: Double? = null
)

/**
 * 当前**列表里**各档各有多少张。
 *
 * 和 [GpsCluster.Plan] 上的计数不是一回事：那个数的是整个相册，这个是筛选之后看得见的。
 * 分开是为了让「按钮上写 45 张、实际就改 45 张」——
 * 聚类必须用整个相册当参照（锚点越多越准），但动手只能动用户看得见的那些。
 */
data class GpsSummary(
    /** 停留簇共享 */
    val stay: Int = 0,
    /** 可信插值 */
    val interp: Int = 0,
    /** 可信外推 */
    val edge: Int = 0,
    /** 插值但误差超阈值 */
    val lowInterp: Int = 0,
    /** 外推但隔得太久 */
    val lowEdge: Int = 0,
    /** 推不出来（拒绝） */
    val none: Int = 0
) {
    /** 不看开关也会写的张数 */
    val confident: Int get() = stay + interp + edge

    /** 低置信张数 */
    val low: Int get() = lowInterp + lowEdge

    /** 打开/关闭「也写入低置信结果」后实际会写的张数 */
    fun writeable(writeLow: Boolean): Int = confident + if (writeLow) low else 0

    companion object {
        fun of(fixes: List<GpsCluster.Fix>): GpsSummary {
            var stay = 0
            var interp = 0
            var edge = 0
            var lowInterp = 0
            var lowEdge = 0
            var none = 0
            for (f in fixes) {
                when (f.source) {
                    GpsCluster.Source.STAY -> stay++
                    GpsCluster.Source.INTERP -> interp++
                    GpsCluster.Source.EDGE -> edge++
                    GpsCluster.Source.INTERP_LOW -> lowInterp++
                    GpsCluster.Source.EDGE_LOW -> lowEdge++
                    GpsCluster.Source.NONE -> none++
                    GpsCluster.Source.ORIGINAL -> Unit
                }
            }
            return GpsSummary(stay, interp, edge, lowInterp, lowEdge, none)
        }
    }
}

/**
 * 推断时拿哪些照片当参照。
 *
 * 锚点越多，时间轴上「两头都有坐标」的空档就越少，能推出来的张数也越多 ——
 * 所以给了「全部相册」这一档。默认仍是当前相册：不同相册的照片可能根本不在同一趟行程里，
 * 混进来会把相隔千里的两张插成一条直线。
 */
enum class GpsScope(val label: String) {
    ALBUM("当前相册"),
    ALL("全部相册")
}

/** 两个滑块用同一套配色：轨道低调、已选段和滑块用主题色，和卡片里其它控件一致 */
@Composable
private fun sliderColors() = SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.primary,
    activeTrackColor = MaterialTheme.colorScheme.primary,
    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
)

/** 来源 → 一个短标签，颜色不区分（表格里靠文字已经够了） */
private fun sourceBadge(s: GpsCluster.Source): String = when (s) {
    GpsCluster.Source.STAY -> "共享"
    GpsCluster.Source.INTERP -> "插值"
    GpsCluster.Source.INTERP_LOW -> "插值?"
    GpsCluster.Source.EDGE -> "外推"
    GpsCluster.Source.EDGE_LOW -> "外推?"
    GpsCluster.Source.ORIGINAL -> "原图"
    GpsCluster.Source.NONE -> "跳过"
}

/**
 * 「补全拍摄位置」的参数面板（v2.15 起；v2.17 起装在整页里，不再是底部抽屉）。
 *
 * 口径已经收敛：**只补步行范围**。以前这里有个速度滑块和三档行程预设
 * （城市漫步 / 自驾 / 长途），按闭合速度给不同档位开不同的上限，甚至城际不限 ——
 * 实际数据里只有短距离、短时间才插得准，那些假设既不准也无法从照片里验证。
 *
 * 现在只剩两个滑块：空档最长隔多久、两端最远相距多少。两个都满足才插，
 * 任一超出就留空。数字改完立即重算，预览和写入共用同一份 Plan。
 */
@Composable
fun GpsSheet(
    plan: GpsCluster.Plan,
    summary: GpsSummary,
    params: GpsCluster.Params,
    onParams: (GpsCluster.Params) -> Unit,
    preview: List<GpsPreviewRow>,
    photoCount: Int,
    hasGpsCount: Int,
    videoCount: Int,
    /** 推断时参照哪些照片 */
    scope: GpsScope,
    /** 当前相册里能当锚点的照片数（不含视频） */
    albumCount: Int,
    /** 已加载的全部相册里能当锚点的照片数（不含视频） */
    allCount: Int,
    onScope: (GpsScope) -> Unit,
    working: Boolean,
    onApply: () -> Unit,
    /** 打开全量逐条预览 */
    onPreview: () -> Unit,
    /** 打开地图落点预览 */
    onDots: () -> Unit,
    /** 落点预览里会画出多少处（0 表示没有可画的） */
    dotCount: Int,
    /** 滚动位置由外层持有：从逐条预览返回时不停留在顶部 */
    scroll: ScrollState
) {
    val staySegments = plan.segments.count { it.isStay }
    val moveSegments = plan.segments.size - staySegments
    val writeLow = params.writeLowConfidence
    val toWrite = summary.writeable(writeLow)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp)
    ) {
        Text(
            "以带经纬度的照片当锚点，根据拍摄时间推断出其余照片的位置。",
            fontSize = AppText.Label,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(12.dp))
        Text("推断时参照哪些照片", fontSize = AppText.Body, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = scope == GpsScope.ALBUM,
                onClick = { onScope(GpsScope.ALBUM) },
                label = { Text("当前相册 $albumCount", fontSize = AppText.Label) }
            )
            FilterChip(
                selected = scope == GpsScope.ALL,
                onClick = { onScope(GpsScope.ALL) },
                // 不按「一样多」禁用：还没加载过别的相册时点它，
                // 上层会先把相册读进来再重算，数字随后自己变大
                label = { Text("全部相册 $allCount", fontSize = AppText.Label) }
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            if (scope == GpsScope.ALL) "锚点更多，但跨相册的两张可能不在同一趟行程里"
            else "跨相册不会互相干扰，但是空档可能更多",
            fontSize = AppText.Caption,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(10.dp))
        Text(
            buildString {
                append("${scope.label} $photoCount 张 · $hasGpsCount 张带坐标")
                if (videoCount > 0) append(" · $videoCount 个视频不参与")
            },
            fontSize = AppText.Label,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(16.dp))

        // ---------------------------------------------------------------- 步行门槛 1：时间
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("空档最长时间", fontSize = AppText.Body, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            Text(
                GpsCluster.describeGap(params.interpMaxSeconds),
                fontSize = AppText.Body,
                fontFamily = FontFamily.Monospace
            )
        }
        Slider(
            value = (params.interpMaxSeconds / 60).toFloat().coerceIn(5f, 60f),
            onValueChange = { v ->
                // 刻度靠取整实现（5 分钟一档），不用 steps：
                // steps 会在轨道上画一排小圆点，27 档时几乎连成一条麻花，看着很脏
                val minutes = (v / 5f).roundToInt() * 5f
                onParams(params.copy(interpMaxSeconds = minutes.toLong() * 60))
            },
            valueRange = 5f..60f,
            steps = 0,
            colors = sliderColors()
        )

        // ---------------------------------------------------------------- 步行门槛 2：距离
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("空档最远距离", fontSize = AppText.Body, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            Text(
                String.format(Locale.US, "%.1f km", params.interpMaxMeters / 1000),
                fontSize = AppText.Body,
                fontFamily = FontFamily.Monospace
            )
        }
        Slider(
            value = (params.interpMaxMeters / 1000).toFloat().coerceIn(0.2f, 3f),
            onValueChange = { v ->
                val km = (v * 10f).roundToInt() / 10f
                onParams(params.copy(interpMaxMeters = km.toDouble() * 1000))
            },
            valueRange = 0.2f..3f,
            steps = 0,
            colors = sliderColors()
        )

        Spacer(Modifier.height(8.dp))
        HorizontalDivider()
        Spacer(Modifier.height(4.dp))

        // ---------------------------------------------------------------- 低置信开关
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("也写入低置信结果", fontSize = AppText.Body)
                Text(
                    "误差超过 ${GpsCluster.describeDistance(params.lowAccuracyMeters)} 的也写，标灰、可筛出来撤回",
                    fontSize = AppText.Label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = writeLow,
                onCheckedChange = { onParams(params.copy(writeLowConfidence = it)) }
            )
        }

        Spacer(Modifier.height(10.dp))

        // ---------------------------------------------------------------- 统计
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Metric(
                if (writeLow) "会写入（含低置信）" else "会写入",
                "$toWrite", "张", Modifier.weight(1f)
            )
            Metric("拒绝，保持空着", "${summary.none}", "张", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Metric("停留簇共享", "${summary.stay}", "张", Modifier.weight(1f))
            Metric("步行范围插值", "${summary.interp}", "张", Modifier.weight(1f))
        }
        if (summary.edge > 0 || summary.low > 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                buildString {
                    if (summary.edge > 0) append("${summary.edge} 张只有一侧参照")
                    if (summary.edge > 0 && summary.low > 0) append("；")
                    if (summary.low > 0) {
                        append("${summary.low} 张误差偏大")
                        append(if (writeLow) "（已含在上面）" else "（默认不写）")
                    }
                },
                fontSize = AppText.Label,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))

        // ---------------------------------------------------------------- 分段
        Text(
            "识别出 ${plan.segments.size} 个地点（$staySegments 个停留、$moveSegments 段有移动）",
            fontSize = AppText.Body,
            fontWeight = FontWeight.Medium
        )
        if (plan.segments.isEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                "缺少带坐标的照片，无法推断",
                fontSize = AppText.Label,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // ---------------------------------------------------------------- 预览
        if (preview.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("前几项会变成这样", fontSize = AppText.Body, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onPreview,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) { Text("逐条预览 ›", fontSize = AppText.Label) }
            }
            preview.forEach { row ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            row.name,
                            fontSize = AppText.Label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            row.detail ?: "",
                            fontSize = AppText.Caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    row.accuracyMeters?.let { acc ->
                        Text(
                            "±${GpsCluster.describeDistance(acc)}",
                            fontSize = AppText.Caption,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                    Text(
                        sourceBadge(row.source),
                        fontSize = AppText.Caption,
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        if (summary.none > 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                buildString {
                    append("${summary.none} 张推不出来，保持为空")
                    if (plan.untimedCount > 0) {
                        append("（其中 ${plan.untimedCount} 张没有拍摄时间）")
                    }
                },
                fontSize = AppText.Label,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))

        // ---------------------------------------------------------------- 落点分布
        // 「逐条预览 · 逐张核对」那个整宽按钮去掉了：上面「前几项会变成这样」右边的
        // 「逐条预览 ›」就是同一个入口，再摆一个大按钮只是把真正要按的「写入」往下推
        OutlinedButton(
            onClick = onDots,
            enabled = dotCount > 0 && !working,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (dotCount > 0) "看落点分布（$dotCount 处）" else "没有可预览的落点",
                fontSize = AppText.Body
            )
        }

        Spacer(Modifier.height(16.dp))

        // ---------------------------------------------------------------- 执行
        Button(
            onClick = onApply,
            enabled = toWrite > 0 && !working,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                when {
                    working -> "正在写入…"
                    toWrite == 0 -> "没有可补全的照片"
                    else -> "写入 $toWrite 张"
                },
                fontSize = AppText.Emphasis
            )
        }
    }
}

@Composable
private fun Metric(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(
                MaterialTheme.colorScheme.surfaceVariant,
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            label,
            fontSize = AppText.Label,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, fontSize = AppText.Title, fontWeight = FontWeight.Medium)
            Text(
                " $unit",
                fontSize = AppText.Label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
    }
}
