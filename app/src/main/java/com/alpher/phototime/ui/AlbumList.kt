package com.alpher.phototime.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.alpher.phototime.AlbumEntry
import com.alpher.phototime.ImageLoader
import com.alpher.phototime.rememberImage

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
    modifier: Modifier = Modifier,
    /** 手势条高度：列表要画到屏幕最底下，只靠内容留白躲开那条小白条 */
    bottomInset: Dp = 0.dp
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = state,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 16.dp + bottomInset),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(albums, key = { it.key }) { album ->
            AlbumCard(album, onClick = { onOpen(album) })
        }
    }
}

@Composable
private fun AlbumCard(album: AlbumEntry, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            val cover = album.coverPath
            if (cover != null) {
                // 封面格子一格约 555px，必须按 640 档取 —— 用网格那个 320 档会放大 1.7 倍，
                // 一眼就是糊的（封面是相册页的脸面，这里不省）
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }
                }
            } else {
                // 「全部照片」这类虚拟相册没有封面
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "全部",
                        fontSize = AppText.Title,
                        fontWeight = FontWeight.Light,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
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
                    .padding(start = 9.dp, end = 9.dp, top = 22.dp, bottom = 7.dp)
            ) {
                Column {
                    Text(
                        album.name,
                        fontSize = AppText.Label,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${album.photoCount} 项",
                        fontSize = AppText.Caption,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
            }
        }

        // 同名目录（DCIM/WeChat 与 Pictures/WeChat）靠这行区分
        Spacer(Modifier.height(3.dp))
        if (album.subPath != album.name) {
            Text(
                album.subPath,
                fontSize = AppText.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        } else {
            Spacer(Modifier.height(11.dp))
        }
    }
}

/** 相册列表为空时 */
@Composable
fun AlbumEmptyState(title: String, detail: String, action: String?, onAction: () -> Unit) {    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, fontSize = AppText.Emphasis, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            detail,
            fontSize = AppText.Label,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            androidx.compose.material3.Button(onClick = onAction) { Text(action) }
        }
    }
}

/**
 * 加载中的占位：只有一个转圈，**不摆任何文案**。
 *
 * 「正在读取…」「正在建立索引…」这类提示只会让人盯着等文字，
 * 而现在扫描是流式的 —— 读到几张就先显示几张，空白处自然会很快被填上。
 */
@Composable
fun LoadingPane() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            strokeWidth = 2.5.dp,
            modifier = Modifier.size(28.dp)
        )
    }
}
