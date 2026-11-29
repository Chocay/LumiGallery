package com.alpher.phototime.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.media.rememberImage
import com.alpher.phototime.model.AlbumEntry
import com.alpher.phototime.ui.components.AppButton
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppRadius
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum

/**
 * 相册列表：一个文件夹一个格子，跟小米相册的「相册」页一个意思。
 *
 * 这里只显示目录名、张数和一张封面，**不读任何 EXIF**，
 * 所以一万张照片也能一两秒就列出全部相册。
 *
 * [state] 由外面持有：进相册后这个列表会离开组合，state 建在这里的话返回时又回到顶部。
 */
@Composable
fun AlbumList(
    albums: List<AlbumEntry>,
    state: LazyGridState,
    onOpen: (AlbumEntry) -> Unit,
    onLongPress: ((AlbumEntry) -> Unit)? = null,
    modifier: Modifier = Modifier,
    /** 手势条高度：列表要画到屏幕最底下，只靠内容留白躲开那条小白条 */
    bottomInset: Dp = 0.dp
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = state,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = AppSize.pageMargin,
            end = AppSize.pageMargin,
            top = 8.dp,
            bottom = 16.dp + bottomInset
        ),
        horizontalArrangement = Arrangement.spacedBy(AppSize.cardGap),
        verticalArrangement = Arrangement.spacedBy(AppSize.cardGap)
    ) {
        items(albums, key = { it.key }) { album ->
            AlbumCard(
                album = album,
                onClick = { onOpen(album) },
                onLongClick = if (!album.isAll && onLongPress != null) {
                    { onLongPress(album) }
                } else null
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumCard(
    album: AlbumEntry,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val colors = AppColor.colors
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(AppRadius.card))
            .then(
                if (onLongClick != null) Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                else Modifier.clickable(onClick = onClick)
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(AppRadius.card))
                .background(colors.surfaceCard)
        ) {
            val cover = album.coverPath
            if (cover != null) {
                val bmp = rememberImage(cover, ImageLoader.COVER_PX)
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = album.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            strokeWidth = 1.5.dp,
                            modifier = Modifier.size(16.dp),
                            color = colors.text4
                        )
                    }
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (album.isAll) "全部" else "空相册",
                        fontSize = if (album.isAll) AppText.Title else AppText.Primary,
                        lineHeight = if (album.isAll) AppText.TitleLine else AppText.PrimaryLine,
                        fontWeight = FontWeight.Medium,
                        color = colors.text3
                    )
                }
            }

            // 底部渐变 + 名称 / 张数
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
                    .padding(start = 10.dp, end = 10.dp, top = 22.dp, bottom = 8.dp)
            ) {
                Column {
                    Text(
                        album.name,
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${album.photoCount} 项",
                        style = AppTnum.micro,
                        color = Color.White.copy(alpha = 0.80f)
                    )
                }
            }
        }

        // 同名目录（DCIM/WeChat 与 Pictures/WeChat）靠这行区分
        Spacer(Modifier.height(4.dp))
        if (album.subPath != album.name) {
            Text(
                album.subPath,
                fontSize = AppText.Micro,
                lineHeight = AppText.MicroLine,
                color = colors.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        } else {
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** 相册列表为空时 */
@Composable
fun AlbumEmptyState(title: String, detail: String, action: String?, onAction: () -> Unit) {
    val colors = AppColor.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            title,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = colors.text1
        )
        Spacer(Modifier.height(8.dp))
        Text(
            detail,
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            color = colors.text3
        )
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            AppButton(action, onClick = onAction)
        }
    }
}

@Composable
fun LoadingPane() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            strokeWidth = 2.5.dp,
            color = AppColor.colors.primary,
            modifier = Modifier.size(28.dp)
        )
    }
}
