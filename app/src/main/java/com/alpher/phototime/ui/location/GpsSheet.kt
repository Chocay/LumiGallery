package com.alpher.phototime.ui.location

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.alpher.phototime.location.GpsCluster
import com.alpher.phototime.ui.components.AppButton
import com.alpher.phototime.ui.components.AppButtonStyle
import com.alpher.phototime.ui.components.AppSelectSurface
import com.alpher.phototime.ui.components.AppSegmentedControl
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppRadius
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum
import java.time.LocalDateTime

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

    /** 实际会自动写入的张数（低置信仅作手动选点参考，不自动写入） */
    fun writeable(): Int = confident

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

/**
 * 「推断位置」的参数与汇总面板：冷灰画布 + 14dp 圆角纯白卡片分组 + 0.5dp 分割线 + 46dp 按钮。
 */
@Composable
fun GpsSheet(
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
    scroll: ScrollState
) {
    val colors = AppColor.colors
    val staySegments = plan.segments.count { it.isStay }
    val moveSegments = plan.segments.size - staySegments
    val totalMissing = summary.confident + summary.low + summary.none

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .navigationBarsPadding()
            .padding(horizontal = AppSize.pageMargin, vertical = AppSize.cardGap),
        verticalArrangement = Arrangement.spacedBy(AppSize.cardGap)
    ) {
        // ---- 卡片 1：推算参考范围与样本基数 ----
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AppRadius.card))
                .background(colors.surfaceCard)
                .padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)
        ) {
            Text(
                "参考范围",
                fontSize = AppText.Primary,
                lineHeight = AppText.PrimaryLine,
                fontWeight = FontWeight.Medium,
                color = colors.text1
            )
            Spacer(Modifier.height(8.dp))
            AppSegmentedControl(
                items = listOf(GpsScope.ALBUM, GpsScope.ALL),
                selected = scope,
                onSelect = onScope,
                modifier = Modifier.fillMaxWidth(),
                height = AppSize.chip,
                surface = AppSelectSurface.OnCard,
                textStyle = AppTnum.secondary
            ) { s, _ ->
                val count = if (s == GpsScope.ALBUM) albumCount else allCount
                Text(
                    text = "${s.label} $count",
                    style = AppTnum.secondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                buildString {
                    append("${scope.label} $photoCount 张 · $hasGpsCount 张带坐标")
                    if (videoCount > 0) append(" · $videoCount 个视频不参与")
                },
                style = AppTnum.secondary,
                color = colors.text2
            )
        }

        // ---- 卡片 2：推算参数配置入口 ----
        val isDefaultParams = params == GpsCluster.Params()
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AppRadius.card))
                .background(colors.surfaceCard)
                .clickable(enabled = !working, onClick = onConfig)
                .padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "推算参数",
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    fontWeight = FontWeight.Medium,
                    color = colors.text1,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    if (isDefaultParams) "默认配置" else "已调整",
                    style = AppTnum.secondary,
                    color = if (isDefaultParams) colors.text3 else colors.primary
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "›",
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    color = colors.text3
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "步行 ≤ ${GpsCluster.describeGap(params.interpMaxSeconds)} / ${GpsCluster.describeDistance(params.interpMaxMeters)} · " +
                    "慢走 ≤ ${GpsCluster.describeGap(params.slowWalkMaxSeconds)} · " +
                    "低置信 ≤ ${GpsCluster.describeGap(params.lowMaxSeconds)}",
                style = AppTnum.secondary,
                color = colors.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // ---- 重组后的统计网格（2×2 独立白卡：自动推算 / 低置信建议 / 暂无参考 / 推算落点） ----
        Row(horizontalArrangement = Arrangement.spacedBy(AppSize.cardGap), modifier = Modifier.fillMaxWidth()) {
            Metric("自动推算", "${summary.confident}", "张", Modifier.weight(1f))
            Metric("低置信建议", "${summary.low}", "张", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(AppSize.cardGap), modifier = Modifier.fillMaxWidth()) {
            Metric("暂无参考", "${summary.none}", "张", Modifier.weight(1f))
            Metric("推算落点", "$dotCount", "处", Modifier.weight(1f))
        }

        // ---- 卡片 3：轨迹分段与推算构成 ----
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AppRadius.card))
                .background(colors.surfaceCard)
                .padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)
        ) {
            Text(
                "轨迹识别到 ${plan.segments.size} 个区域，其中 $staySegments 处停留，$moveSegments 段移动",
                style = AppTnum.primary,
                fontWeight = FontWeight.Medium,
                color = colors.text1
            )
            if (summary.confident > 0 || plan.untimedCount > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    buildString {
                        if (summary.confident > 0) {
                            append("自动推算包含：同地点共用 ${summary.stay} · 步行插值 ${summary.interp}")
                            if (summary.edge > 0) append(" · 单侧外推 ${summary.edge}")
                        }
                        if (plan.untimedCount > 0) {
                            if (isNotEmpty()) append("；")
                            append("${plan.untimedCount} 张缺少拍摄时间")
                        }
                    },
                    style = AppTnum.secondary,
                    color = colors.text2
                )
            }
        }

        // ---- 底部按钮 ----
        AppButton(
            text = if (totalMissing > 0) "补全位置（$totalMissing 张）" else "没有缺位置的照片",
            onClick = onPreview,
            enabled = totalMissing > 0 && !working,
            style = AppButtonStyle.Primary,
            fillWidth = true
        )

        AppButton(
            text = if (dotCount > 0) "落点分布（$dotCount 处）" else "没有可预览的落点",
            onClick = onDots,
            enabled = dotCount > 0 && !working,
            style = AppButtonStyle.Secondary,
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
