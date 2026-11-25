package com.alpher.phototime.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
 */
enum class GpsScope(val label: String) {
    ALBUM("当前相册"),
    ALL("全部相册")
}

@Composable
private fun sliderColors(): androidx.compose.material3.SliderColors {
    val colors = AppColor.colors
    return SliderDefaults.colors(
        thumbColor = colors.primary,
        activeTrackColor = colors.primary,
        inactiveTrackColor = colors.line
    )
}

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
 * 「补全拍摄位置」的参数面板：冷灰画布 + 14dp 圆角纯白卡片分组 + 0.5dp 分割线 + 46dp 按钮。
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
    scope: GpsScope,
    albumCount: Int,
    allCount: Int,
    onScope: (GpsScope) -> Unit,
    working: Boolean,
    onApply: () -> Unit,
    onPreview: () -> Unit,
    onDots: () -> Unit,
    dotCount: Int,
    scroll: ScrollState
) {
    val colors = AppColor.colors
    val staySegments = plan.segments.count { it.isStay }
    val moveSegments = plan.segments.size - staySegments
    val writeLow = params.writeLowConfidence
    val toWrite = summary.writeable(writeLow)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .navigationBarsPadding()
            .padding(horizontal = AppSize.pageMargin, vertical = AppSize.cardGap),
        verticalArrangement = Arrangement.spacedBy(AppSize.cardGap)
    ) {
        // ---- 卡片 1：参照范围与基数 ----
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AppRadius.card))
                .background(colors.surfaceCard)
                .padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)
        ) {
            Text(
                "以带位置的照片为参考，按拍摄时间推算其余照片的位置。",
                fontSize = AppText.Secondary,
                lineHeight = AppText.SecondaryLine,
                color = colors.text2
            )
            Spacer(Modifier.height(10.dp))
            AppDivider()
            Spacer(Modifier.height(10.dp))

            Text(
                "推算参考范围",
                fontSize = AppText.Primary,
                lineHeight = AppText.PrimaryLine,
                fontWeight = FontWeight.Medium,
                color = colors.text1
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppChip(
                    selected = scope == GpsScope.ALBUM,
                    onClick = { onScope(GpsScope.ALBUM) }
                ) { Text("当前相册 $albumCount") }
                AppChip(
                    selected = scope == GpsScope.ALL,
                    onClick = { onScope(GpsScope.ALL) }
                ) { Text("全部相册 $allCount") }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (scope == GpsScope.ALL) "参考照片更多，但跨相册可能不在同一趟行程内"
                else "仅参考当前相册，避免跨相册误判",
                fontSize = AppText.Micro,
                lineHeight = AppText.MicroLine,
                color = colors.text3
            )
            Spacer(Modifier.height(4.dp))
            Text(
                buildString {
                    append("${scope.label} $photoCount 张 · $hasGpsCount 张带坐标")
                    if (videoCount > 0) append(" · $videoCount 个视频不参与")
                },
                style = AppTnum.secondary,
                color = colors.text2
            )
        }

        // ---- 卡片 2：参数滑块与低置信开关 ----
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AppRadius.card))
                .background(colors.surfaceCard)
                .padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "空档最长时间",
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    fontWeight = FontWeight.Medium,
                    color = colors.text1
                )
                Spacer(Modifier.weight(1f))
                Text(
                    GpsCluster.describeGap(params.interpMaxSeconds),
                    style = AppTnum.primary,
                    fontWeight = FontWeight.Medium,
                    color = colors.text1
                )
            }
            Slider(
                value = (params.interpMaxSeconds / 60).toFloat().coerceIn(5f, 60f),
                onValueChange = { v ->
                    val minutes = (v / 5f).roundToInt() * 5f
                    onParams(params.copy(interpMaxSeconds = minutes.toLong() * 60))
                },
                valueRange = 5f..60f,
                steps = 0,
                colors = sliderColors()
            )

            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "空档最远距离",
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    fontWeight = FontWeight.Medium,
                    color = colors.text1
                )
                Spacer(Modifier.weight(1f))
                Text(
                    String.format(Locale.US, "%.1f km", params.interpMaxMeters / 1000),
                    style = AppTnum.primary,
                    fontWeight = FontWeight.Medium,
                    color = colors.text1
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

            AppDivider(modifier = Modifier.padding(vertical = 8.dp))

            SwitchRow(
                title = "也写入低置信结果",
                subtitle = "误差超过 ${GpsCluster.describeDistance(params.lowAccuracyMeters)}、放宽范围或移动较快的结果也会写入，支持事后筛选撤回",
                checked = writeLow,
                onChange = { onParams(params.copy(writeLowConfidence = it)) }
            )
        }

        // ---- 统计网格（2×2 独立白卡） ----
        Row(horizontalArrangement = Arrangement.spacedBy(AppSize.cardGap), modifier = Modifier.fillMaxWidth()) {
            Metric(
                if (writeLow) "预计写入（含低置信）" else "预计写入",
                "$toWrite", "张", Modifier.weight(1f)
            )
            Metric("无法推算（保持为空）", "${summary.none}", "张", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(AppSize.cardGap), modifier = Modifier.fillMaxWidth()) {
            Metric("同地点共用", "${summary.stay}", "张", Modifier.weight(1f))
            Metric("步行范围推算", "${summary.interp}", "张", Modifier.weight(1f))
        }

        if (summary.edge > 0 || summary.low > 0) {
            Text(
                buildString {
                    if (summary.edge > 0) append("${summary.edge} 张仅单侧有参考")
                    if (summary.edge > 0 && summary.low > 0) append("；")
                    if (summary.low > 0) {
                        append("${summary.low} 张误差较大")
                        append(if (writeLow) "（已计入写入数）" else "（默认不写入）")
                    }
                },
                style = AppTnum.secondary,
                color = colors.text3,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }

        // ---- 卡片 3：分段与前几项预览 ----
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AppRadius.card))
                .background(colors.surfaceCard)
                .padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)
        ) {
            Text(
                "共识别 ${plan.segments.size} 个区域（$staySegments 处停留、$moveSegments 段移动）",
                style = AppTnum.primary,
                fontWeight = FontWeight.Medium,
                color = colors.text1
            )
            if (plan.segments.isEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "缺少带位置的照片，无法推算",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text3
                )
            }

            if (preview.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                AppDivider()
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "推算结果预览",
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        fontWeight = FontWeight.Medium,
                        color = colors.text1,
                        modifier = Modifier.weight(1f)
                    )
                    AppTextLink(
                        text = "逐条预览",
                        showChevron = true,
                        onClick = onPreview
                    )
                }
                Spacer(Modifier.height(6.dp))
                preview.forEachIndexed { idx, row ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                row.name,
                                fontSize = AppText.Primary,
                                lineHeight = AppText.PrimaryLine,
                                color = colors.text1,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                row.detail ?: "",
                                fontSize = AppText.Secondary,
                                lineHeight = AppText.SecondaryLine,
                                color = colors.text3,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        row.accuracyMeters?.let { acc ->
                            Text(
                                "±${GpsCluster.describeDistance(acc)}",
                                style = AppTnum.micro,
                                color = colors.text3,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                        AppBadge(
                            sourceBadge(row.source),
                            when {
                                row.source.isLow -> BadgeKind.Warn
                                row.source == GpsCluster.Source.NONE ||
                                    row.source == GpsCluster.Source.ORIGINAL -> BadgeKind.Neutral
                                else -> BadgeKind.Success
                            }
                        )
                    }
                    if (idx < preview.lastIndex) {
                        AppDivider()
                    }
                }
            }

            if (summary.none > 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    buildString {
                        append("${summary.none} 张无法推算，将保持为空")
                        if (plan.untimedCount > 0) {
                            append("（其中 ${plan.untimedCount} 张缺少拍摄时间）")
                        }
                    },
                    style = AppTnum.secondary,
                    color = colors.text3
                )
            }
        }

        // ---- 底部按钮 ----
        AppButton(
            text = if (dotCount > 0) "看落点分布（$dotCount 处）" else "没有可预览的落点",
            onClick = onDots,
            enabled = dotCount > 0 && !working,
            style = AppButtonStyle.Secondary,
            fillWidth = true
        )

        AppButton(
            text = when {
                working -> "正在写入…"
                toWrite == 0 -> "没有可补全的照片"
                else -> "写入 $toWrite 张"
            },
            onClick = onApply,
            enabled = toWrite > 0 && !working,
            style = AppButtonStyle.Primary,
            fillWidth = true
        )

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun Metric(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    val colors = AppColor.colors
    Column(
        modifier
            .clip(RoundedCornerShape(AppRadius.card))
            .background(colors.surfaceCard)
            .padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)
    ) {
        Text(
            label,
            fontSize = AppText.Micro,
            lineHeight = AppText.MicroLine,
            fontWeight = FontWeight.Medium,
            color = colors.text3,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                fontSize = AppText.Title,
                lineHeight = AppText.TitleLine,
                fontWeight = FontWeight.Medium,
                style = AppTnum.style,
                color = colors.text1
            )
            Text(
                " $unit",
                fontSize = AppText.Secondary,
                lineHeight = AppText.SecondaryLine,
                color = colors.text3,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}
