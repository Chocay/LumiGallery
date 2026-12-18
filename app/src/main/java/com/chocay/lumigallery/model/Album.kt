package com.chocay.lumigallery.model

import java.io.File

/**
 * 一个相册 = 一个直属包含图片的文件夹。
 *
 * 建立索引时**不读 EXIF**，只用 listFiles + lastModified：
 * 一万张照片的 EXIF 逐张解析要好几分钟，而 stat 一遍只要一两秒。
 * 所以先出相册列表，用户点进哪个文件夹，才去读那个文件夹里每张照片的 EXIF。
 *
 * @param folder      文件夹本身
 * @param root        本次扫描的根目录，用来算 [subPath]
 * @param photoCount  直属图片数量（不含子文件夹）
 * @param coverPath   封面：修改时间最新的那张（不读 EXIF，避免为了一张封面把整目录解析一遍）
 * @param newestMtime 目录里最新一张的 mtime，用来给相册排序
 * @param isAll       「全部照片」这个虚拟相册
 */
data class AlbumEntry(
    val folder: File,
    val root: File,
    val photoCount: Int,
    val coverPath: String?,
    val newestMtime: Long,
    val isAll: Boolean = false
) {
    val path: String get() = folder.absolutePath

    /** 已加载判断用的稳定 key */
    val key: String get() = if (isAll) "@all" else path

    val name: String
        get() = if (isAll) "全部照片" else folder.name.ifBlank { path }

    /** 相对扫描根的路径，用来区分 DCIM/WeChat 和 Pictures/WeChat 这种同名目录 */
    val subPath: String
        get() {
            if (isAll) return "合并所有相册"
            val base = root.absolutePath.trimEnd('/', '\\')
            if (!path.startsWith(base)) return path
            // 分隔符可能是 / 也可能是 \ （单元测试跑在桌面上），两种都剥掉
            val rel = path.removePrefix(base).trimStart('/', '\\').replace(File.separatorChar, '/')
            return rel.ifEmpty { folder.name.ifBlank { path } }
        }

    companion object {
        fun all(root: File, count: Int) = AlbumEntry(
            folder = root,
            root = root,
            photoCount = count,
            coverPath = null,
            newestMtime = Long.MAX_VALUE,
            isAll = true
        )

        /**
         * 从**已缓存的照片**派生相册摘要，供启动时立刻铺首页用。
         *
         * 背景：以前每次打开 app 都要 `scanAlbums` 全量遍历文件夹才能出相册封面，
         * 那段时间首页是「正在建立相册索引…」的空状态。但缓存里的每条照片已经带了
         * 路径和 mtime，按目录分组就能还原出「几个相册 / 各多少张 / 封面是哪张」——
         * 和 [PhotoScanner.scanAlbums] 用同一套规则（封面 = mtime 最新那张）。
         *
         * 这份只是**过渡显示**：后台 scanAlbums 跑完会用真实结果替换。所以它宁可少列
         * （缓存里没有的新相册等后台扫到再出现），也绝不列错目录/错封面。
         *
         * @param entries 条目 + 对应的文件 mtime（用 stat 值，不用 EXIF 时间）
         * @param root 扫描根目录
         */
        fun fromCache(
            entries: Collection<Pair<String, Long>>,
            root: File,
            extraEmptyDirs: Set<String> = emptySet()
        ): List<AlbumEntry> {
            val byDir = LinkedHashMap<String, MutableList<Pair<String, Long>>>()
            entries.forEach { (path, mtime) ->
                // 用 File.parent 而不是切 '/'：Windows 路径是反斜杠
                val dir = File(path).parent ?: return@forEach
                byDir.getOrPut(dir) { ArrayList() }.add(path to mtime)
            }
            val populated = byDir.map { (dir, items) ->
                val cover = items.maxByOrNull { it.second }!!
                AlbumEntry(
                    folder = File(dir),
                    root = root,
                    photoCount = items.size,
                    coverPath = cover.first,
                    newestMtime = cover.second.coerceAtLeast(0L)
                )
            }
            val extras = extraEmptyDirs.asSequence()
                .filter { it !in byDir && File(it).isDirectory }
                .map { dir ->
                    val f = File(dir)
                    AlbumEntry(
                        folder = f,
                        root = root,
                        photoCount = 0,
                        coverPath = null,
                        newestMtime = f.lastModified().coerceAtLeast(0L)
                    )
                }
            return (populated + extras).sortedByDescending { it.newestMtime }
        }
    }
}
