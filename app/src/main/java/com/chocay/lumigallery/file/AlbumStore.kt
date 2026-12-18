package com.chocay.lumigallery.file

import android.content.Context
import com.chocay.lumigallery.model.AlbumEntry
import java.io.File

/**
 * 相册个性化元数据存储：
 *  - 自定义相册封面（`albumPath -> coverPhotoPath`）；
 *  - 用户手动创建但暂未放入照片的空相册目录集合（避免刷新索引后空相册凭空消失）。
 */
object AlbumStore {

    private const val PREF_NAME = "album_store_prefs"
    private const val KEY_COVERS = "custom_covers_json"
    private const val KEY_CREATED = "created_dirs"
    private const val KEY_SAVE_AS_ON_MODIFY = "save_as_on_modify"
    private const val KEY_SAVE_AS_ALBUMS = "save_as_on_modify_albums"
    private const val KEY_HIDDEN = "hidden_albums"
    private const val KEY_ALBUM_ORDER = "custom_album_order_json"
    private const val ALL_ALBUM_KEY = "@all"

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun loadSaveAsAlbums(ctx: Context): Set<String> =
        prefs(ctx).getStringSet(KEY_SAVE_AS_ALBUMS, emptySet())?.toHashSet() ?: emptySet()

    fun setSaveAsForAlbum(ctx: Context, albumKey: String, enabled: Boolean): Set<String> {
        val next = loadSaveAsAlbums(ctx).toMutableSet()
        if (enabled) next.add(albumKey) else next.remove(albumKey)
        prefs(ctx).edit().putStringSet(KEY_SAVE_AS_ALBUMS, next).apply()
        return next
    }

    /**
     * 判断对某张照片执行修改时是否启用「修改即另保存」：
     * - 当处于具体相册内时，按当前相册是否开启为准；
     * - 当处于「全部照片」(@all) 视图时，只要「全部照片」本身或照片所在目录开启即生效。
     */
    fun shouldSaveAsFor(
        photoDirPath: String,
        currentAlbumKey: String?,
        saveAsAlbums: Set<String>,
    ): Boolean {
        if (saveAsAlbums.isEmpty()) return false
        if (currentAlbumKey == ALL_ALBUM_KEY) {
            return ALL_ALBUM_KEY in saveAsAlbums || photoDirPath in saveAsAlbums
        }
        if (!currentAlbumKey.isNullOrEmpty() && currentAlbumKey in saveAsAlbums) return true
        return photoDirPath in saveAsAlbums
    }

    fun loadAlbumOrder(ctx: Context): List<String> {
        val raw = prefs(ctx).getString(KEY_ALBUM_ORDER, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val k = arr.optString(i)
                    if (k.isNotBlank()) add(k)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveAlbumOrder(ctx: Context, orderedKeys: List<String>) {
        val arr = org.json.JSONArray()
        orderedKeys.forEach { arr.put(it) }
        prefs(ctx).edit().putString(KEY_ALBUM_ORDER, arr.toString()).apply()
    }

    /** 按用户保存的相册排序顺序重排列表；未记录的新相册按原默认顺序追加在末尾。 */
    fun applyAlbumOrder(
        albums: List<AlbumEntry>,
        savedOrder: List<String>,
    ): List<AlbumEntry> {
        if (savedOrder.isEmpty() || albums.size <= 1) return albums
        val rank = HashMap<String, Int>(savedOrder.size * 2)
        savedOrder.forEachIndexed { idx, key -> rank.putIfAbsent(key, idx) }
        val known = ArrayList<AlbumEntry>(albums.size)
        val unknown = ArrayList<AlbumEntry>()
        for (a in albums) {
            if (a.key in rank) known.add(a) else unknown.add(a)
        }
        known.sortBy { rank.getValue(it.key) }
        return known + unknown
    }

    fun loadCovers(ctx: Context): Map<String, String> {
        val raw = prefs(ctx).getString(KEY_COVERS, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            val map = LinkedHashMap<String, String>(obj.length())
            val it = obj.keys()
            while (it.hasNext()) {
                val k = it.next()
                val v = obj.optString(k)
                if (k.isNotBlank() && v.isNotBlank()) map[k] = v
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun setCover(ctx: Context, albumPath: String, coverPath: String) {
        val next = HashMap(loadCovers(ctx))
        next[albumPath] = coverPath
        saveCovers(ctx, next)
    }

    fun clearCover(ctx: Context, albumPath: String) {
        val next = HashMap(loadCovers(ctx))
        if (next.remove(albumPath) != null) saveCovers(ctx, next)
    }

    fun clearCovers(ctx: Context, albumPaths: Collection<String>) {
        if (albumPaths.isEmpty()) return
        val next = HashMap(loadCovers(ctx))
        var changed = false
        for (p in albumPaths) {
            if (next.remove(p) != null) changed = true
        }
        if (changed) saveCovers(ctx, next)
    }

    private fun saveCovers(ctx: Context, map: Map<String, String>) {
        val obj = org.json.JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs(ctx).edit().putString(KEY_COVERS, obj.toString()).apply()
    }

    fun loadCreatedAlbums(ctx: Context): Set<String> =
        prefs(ctx).getStringSet(KEY_CREATED, emptySet())?.toHashSet() ?: emptySet()

    fun addCreatedAlbum(ctx: Context, dirPath: String) {
        val next = HashSet(loadCreatedAlbums(ctx))
        if (next.add(dirPath)) {
            prefs(ctx).edit().putStringSet(KEY_CREATED, next).apply()
        }
    }

    fun removeCreatedAlbum(ctx: Context, dirPath: String) {
        val next = HashSet(loadCreatedAlbums(ctx))
        if (next.remove(dirPath)) {
            prefs(ctx).edit().putStringSet(KEY_CREATED, next).apply()
        }
    }

    fun loadHiddenAlbums(ctx: Context): Set<String> =
        prefs(ctx).getStringSet(KEY_HIDDEN, emptySet())?.toHashSet() ?: emptySet()

    fun setHiddenAlbums(ctx: Context, albumPaths: Set<String>) {
        prefs(ctx).edit().putStringSet(KEY_HIDDEN, albumPaths.toHashSet()).apply()
    }

    fun toggleHiddenAlbum(ctx: Context, albumPath: String, hidden: Boolean): Set<String> {
        val next = loadHiddenAlbums(ctx).toMutableSet()
        if (hidden) next.add(albumPath) else next.remove(albumPath)
        setHiddenAlbums(ctx, next)
        return next
    }

    /** 过滤首页相册列表，隐藏用户在设置中屏蔽的相册目录 */
    fun filterVisibleHomeAlbums(
        albums: List<AlbumEntry>,
        hiddenPaths: Set<String>,
    ): List<AlbumEntry> {
        if (hiddenPaths.isEmpty() || albums.isEmpty()) return albums
        return albums.filter { it.isAll || it.path !in hiddenPaths }
    }

    /**
     * 将自定义封面覆盖到相册列表中；仅当自定义封面文件仍存在且确实属于该相册目录时才生效，
     * 失效项会一并返回给调用方清理。
     */
    fun applyCoverOverrides(
        albums: List<AlbumEntry>,
        overrides: Map<String, String>,
        fileExists: (String) -> Boolean = { File(it).isFile }
    ): Pair<List<AlbumEntry>, Set<String>> {
        if (overrides.isEmpty() || albums.isEmpty()) return albums to emptySet()
        val stale = HashSet<String>()
        val updated = albums.map { a ->
            if (a.isAll) return@map a
            val custom = overrides[a.path] ?: return@map a
            val belongs = File(custom).parent == a.path
            if (belongs && fileExists(custom)) {
                if (a.coverPath == custom) a else a.copy(coverPath = custom)
            } else {
                stale.add(a.path)
                a
            }
        }
        return updated to stale
    }
}
