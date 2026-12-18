package com.alpher.lumigallery.ui.location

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
import androidx.compose.ui.unit.dp
import com.alpher.lumigallery.location.GpsCluster
import com.alpher.lumigallery.ui.components.AppDivider
import com.alpher.lumigallery.ui.theme.AppColor
import com.alpher.lumigallery.ui.theme.AppRadius
import com.alpher.lumigallery.ui.theme.AppSize
import com.alpher.lumigallery.ui.theme.AppText
import com.alpher.lumigallery.ui.theme.AppTnum
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 算法参数配置页：沿用极简冷灰画布 + 14dp 圆角纯白分组卡片 + 0.5dp 分割线 + 表格数字等宽排版。
 *
 * 参数按职责分为四组：
 * 1. 高置信自动写入；
 * 2. 低置信选点参考；
 * 3. 停留簇与单侧外推；
 * 4. 同处时长与异常过滤。
 */
@Composable
fun GpsConfigScreen(
    params: GpsCluster.Params,
    onParams: (GpsCluster.Params) -> Unit,
    scroll: ScrollState
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .navigationBarsPadding()
            .padding(horizontal = AppSize.pageMargin, vertical = AppSize.cardGap),
        verticalArrangement = Arrangement.spacedBy(AppSize.cardGap)
    ) {
        // ---- 分组 1：高置信自动写入 ----
        ParamGroupCard(
            title = "高置信自动写入",
            subtitle = "满足以下条件才会自动写入照片文件"
        ) {
            ParamSliderRow(
                label = "步行最长时间",
                valueText = GpsCluster.describeGap(params.interpMaxSeconds),
                value = (params.interpMaxSeconds / 60).toFloat().coerceIn(5f, 60f),
                valueRange = 5f..60f,
                onValueChange = { v ->
                    val mins = (v / 5f).roundToInt().coerceAtLeast(1) * 5L
                    onParams(params.copy(interpMaxSeconds = mins * 60))
                }
            )
            AppDivider(modifier = Modifier.padding(vertical = 4.dp))
            ParamSliderRow(
                label = "步行最远距离",
                valueText = String.format(Locale.US, "%.1f km", params.interpMaxMeters / 1000),
                value = (params.interpMaxMeters / 1000).toFloat().coerceIn(0.4f, 3f),
                valueRange = 0.4f..3f,
                onValueChange = { v ->
                    val km = (v * 10f).roundToInt() / 10.0
                    onParams(params.copy(interpMaxMeters = km * 1000))
                }
            )
            AppDivider(modifier = Modifier.padding(vertical = 4.dp))
            ParamSliderRow(
                label = "短距离慢走时长",
                hint = "前后相距 ≤ ${GpsCluster.describeDistance(params.slowWalkMaxMeters)} 时适用",
                valueText = GpsCluster.describeGap(params.slowWalkMaxSeconds),
                value = (params.slowWalkMaxSeconds / 60).toFloat().coerceIn(30f, 120f),
                valueRange = 30f..120f,
                onValueChange = { v ->
                    val mins = (v / 5f).roundToInt() * 5L
                    onParams(params.copy(slowWalkMaxSeconds = mins * 60))
                }
            )
            AppDivider(modifier = Modifier.padding(vertical = 4.dp))
            ParamSliderRow(
                label = "短距离慢走距离",
                valueText = GpsCluster.describeDistance(params.slowWalkMaxMeters),
                value = params.slowWalkMaxMeters.toFloat().coerceIn(400f, 2000f),
                valueRange = 400f..2000f,
                onValueChange = { v ->
                    val m = (v / 100f).roundToInt() * 100.0
                    onParams(params.copy(slowWalkMaxMeters = m))
                }
            )
            AppDivider(modifier = Modifier.padding(vertical = 4.dp))
            ParamSliderRow(
                label = "允许误差上限",
                hint = "插值理论最大偏差超过该值时降为低置信",
                valueText = GpsCluster.describeDistance(params.lowAccuracyMeters),
                value = params.lowAccuracyMeters.toFloat().coerceIn(100f, 800f),
                valueRange = 100f..800f,
                onValueChange = { v ->
                    val m = (v / 50f).roundToInt() * 50.0
                    onParams(params.copy(lowAccuracyMeters = m))
                }
            )
            AppDivider(modifier = Modifier.padding(vertical = 4.dp))
            ParamSliderRow(
                label = "步行速度上限",
                valueText = String.format(Locale.US, "%.1f m/s", params.maxWalkSpeedMps),
                value = params.maxWalkSpeedMps.toFloat().coerceIn(1.5f, 6.0f),
                valueRange = 1.5f..6.0f,
                onValueChange = { v ->
                    val sp = (v * 2f).roundToInt() / 2.0
                    onParams(params.copy(maxWalkSpeedMps = sp))
                }
            )
        }

        // ---- 分组 2：低置信选点参考 ----
        ParamGroupCard(
            title = "低置信选点参考",
            subtitle = "绝不自动写入，仅在补全位置和地图选点时提供建议坐标"
        ) {
            ParamSliderRow(
                label = "双侧参考最长时间",
                valueText = GpsCluster.describeGap(params.lowMaxSeconds),
                value = (params.lowMaxSeconds / 1800).toFloat().coerceIn(2f, 12f),
                valueRange = 2f..12f,
                onValueChange = { v ->
                    val halfHours = v.roundToInt().coerceAtLeast(2)
                    onParams(params.copy(lowMaxSeconds = halfHours * 1800L))
                }
            )
            AppDivider(modifier = Modifier.padding(vertical = 4.dp))
            ParamSliderRow(
                label = "双侧参考最远距离",
                valueText = String.format(Locale.US, "%.1f km", params.lowMaxMeters / 1000),
                value = (params.lowMaxMeters / 1000).toFloat().coerceIn(2f, 10f),
                valueRange = 2f..10f,
                onValueChange = { v ->
                    val km = (v * 2f).roundToInt() / 2.0
                    onParams(params.copy(lowMaxMeters = km * 1000))
                }
            )
            AppDivider(modifier = Modifier.padding(vertical = 4.dp))
            ParamSliderRow(
                label = "同地点参考时长",
                hint = "前后距离 ≤ ${GpsCluster.describeDistance(params.stayDiameter)} 时最长参考时间",
                valueText = GpsCluster.describeGap(params.certainLowMaxSeconds),
                value = (params.certainLowMaxSeconds / 3600).toFloat().coerceIn(12f, 48f),
                valueRange = 12f..48f,
                onValueChange = { v ->
                    val h = (v / 2f).roundToInt() * 2L
                    onParams(params.copy(certainLowMaxSeconds = h * 3600))
                }
            )
            AppDivider(modifier = Modifier.padding(vertical = 4.dp))
            ParamSliderRow(
                label = "单侧参考最大窗口",
                valueText = GpsCluster.describeGap(params.edgeWindowSeconds),
                value = (params.edgeWindowSeconds / 60).toFloat().coerceIn(15f, 60f),
                valueRange = 15f..60f,
                onValueChange = { v ->
                    val mins = (v / 5f).roundToInt() * 5L
                    onParams(params.copy(edgeWindowSeconds = mins * 60))
                }
            )
        }

        // ---- 分组 3：停留簇与单侧外推 ----
        ParamGroupCard(
            title = "停留簇与单侧外推",
            subtitle = "决定同一处停留合并与行程首尾/不对称回退策略"
        ) {
            ParamSliderRow(
                label = "停留判定直径",
                valueText = GpsCluster.describeDistance(params.stayDiameter),
                value = params.stayDiameter.toFloat().coerceIn(100f, 800f),
                valueRange = 100f..800f,
                onValueChange = { v ->
                    val m = (v / 50f).roundToInt() * 50.0
                    onParams(params.copy(stayDiameter = m))
                }
            )
            AppDivider(modifier = Modifier.padding(vertical = 4.dp))
            ParamSliderRow(
                label = "单点参考高置信窗口",
                valueText = GpsCluster.describeGap(params.edgeConfidentSeconds),
                value = (params.edgeConfidentSeconds / 60).toFloat().coerceIn(5f, 20f),
                valueRange = 5f..20f,
                onValueChange = { v ->
                    val mins = (v / 5f).roundToInt().coerceAtLeast(1) * 5L
                    onParams(params.copy(edgeConfidentSeconds = mins * 60))
                }
            )
            AppDivider(modifier = Modifier.padding(vertical = 4.dp))
            ParamSliderRow(
                label = "停留簇高置信窗口",
                hint = "参考照片属于多张聚集的停留簇时可适度延长",
                valueText = GpsCluster.describeGap(params.stayEdgeConfidentSeconds),
                value = (params.stayEdgeConfidentSeconds / 60).toFloat().coerceIn(10f, 30f),
                valueRange = 10f..30f,
                onValueChange = { v ->
                    val mins = (v / 5f).roundToInt() * 5L
                    onParams(params.copy(stayEdgeConfidentSeconds = mins * 60))
                }
            )
            AppDivider(modifier = Modifier.padding(vertical = 4.dp))
            ParamSliderRow(
                label = "连拍共用窗口",
                valueText = "${params.burstSeconds} 秒",
                value = params.burstSeconds.toFloat().coerceIn(30f, 180f),
                valueRange = 30f..180f,
                onValueChange = { v ->
                    val s = (v / 15f).roundToInt() * 15L
                    onParams(params.copy(burstSeconds = s))
                }
            )
        }

        // ---- 分组 4：同处时长与异常过滤 ----
        ParamGroupCard(
            title = "同处时长与异常过滤",
            subtitle = "控制长时间停留衰变、段切分与高速跳变拦截"
        ) {
            ParamSliderRow(
                label = "同地点高置信时长",
                valueText = GpsCluster.describeGap(params.certainStayMaxSeconds),
                value = (params.certainStayMaxSeconds / 3600).toFloat().coerceIn(2f, 12f),
                valueRange = 2f..12f,
                onValueChange = { v ->
                    val h = v.roundToInt().toLong().coerceAtLeast(2L)
                    onParams(params.copy(certainStayMaxSeconds = h * 3600))
                }
            )
            AppDivider(modifier = Modifier.padding(vertical = 4.dp))
            ParamSliderRow(
                label = "分段断档上限",
                valueText = GpsCluster.describeGap(params.tBreakSeconds),
                value = (params.tBreakSeconds / 3600).toFloat().coerceIn(2f, 12f),
                valueRange = 2f..12f,
                onValueChange = { v ->
                    val h = v.roundToInt().toLong().coerceAtLeast(2L)
                    onParams(params.copy(tBreakSeconds = h * 3600))
                }
            )
            AppDivider(modifier = Modifier.padding(vertical = 4.dp))
            ParamSliderRow(
                label = "合理移动速度上限",
                hint = "超出该速度视为位置跳变或高速交通并拦截",
                valueText = String.format(Locale.US, "%.0f m/s", params.maxTransitSpeedMps),
                value = params.maxTransitSpeedMps.toFloat().coerceIn(15f, 50f),
                valueRange = 15f..50f,
                onValueChange = { v ->
                    val sp = (v / 5f).roundToInt() * 5.0
                    onParams(params.copy(maxTransitSpeedMps = sp))
                }
            )
        }

        // ---- 分组 5：地图辅助参考 ----
        ParamGroupCard(
            title = "地图辅助参考",
            subtitle = "统一控制「添加位置」与「拍摄位置」地图周边展示数量"
        ) {
            ParamSliderRow(
                label = "前后邻近位置上限",
                hint = "前后总共位置数，前、后拍摄时间邻近位置各占一半（各最多 ${params.nearbyContextMaxTotal / 2} 个位置）",
                valueText = "共最多 ${params.nearbyContextMaxTotal} 个位置",
                value = params.nearbyContextMaxTotal.toFloat().coerceIn(0f, 24f),
                valueRange = 0f..24f,
                onValueChange = { v ->
                    val even = ((v / 2f).roundToInt() * 2).coerceIn(0, 24)
                    onParams(params.copy(nearbyContextMaxTotal = even))
                }
            )
        }

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun ParamGroupCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    val colors = AppColor.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadius.card))
            .background(colors.surfaceCard)
            .padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)
    ) {
        Text(
            title,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = colors.text1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            subtitle,
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            color = colors.text3
        )
        Spacer(Modifier.height(10.dp))
        AppDivider()
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun ParamSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    hint: String? = null
) {
    val colors = AppColor.colors
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                fontSize = AppText.Primary,
                lineHeight = AppText.PrimaryLine,
                fontWeight = FontWeight.Medium,
                color = colors.text1,
                modifier = Modifier.weight(1f)
            )
            Text(
                valueText,
                style = AppTnum.primary,
                fontWeight = FontWeight.Medium,
                color = colors.primary
            )
        }
        if (hint != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                hint,
                fontSize = AppText.Secondary,
                lineHeight = AppText.SecondaryLine,
                color = colors.text3
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = 0,
            colors = SliderDefaults.colors(
                thumbColor = colors.primary,
                activeTrackColor = colors.primary,
                inactiveTrackColor = colors.line
            )
        )
    }
}
