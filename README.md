# 光影相册 · LumiGallery

一款专注**本地相册浏览、拍摄时间修复、位置补全与地图足迹**的 Android 相册应用，使用 Kotlin 与 Jetpack Compose 构建，所有扫描与编辑均在手机本地完成。

- **应用名称**：光影相册（`LumiGallery`）
- **包名**：`com.chocay.lumigallery`
- **系统要求**：Android 11+（`minSdk = 30`，`targetSdk = 35`）

---

## ✨ 核心功能

### 1. 流畅相册浏览与媒体支持
- **万级照片秒级加载**：基于 Coil 构建双档缩略图内存/磁盘缓存（`RGB_565` + 200MB 磁盘缓存 + `MediaStore.loadThumbnail`），快速滑动期间自动切换纯内存命中。
- **双指捏合切换列数**：支持多档网格密度平滑切换，搭配右侧快滑滚动条与时间/地名悬浮定位。
- **动图与实况支持**：支持 GIF / WebP 动图播放与角标识别、实况照片查看、详情页高倍率缩放与完整 EXIF 参数展示。

### 2. 时间修复与相册整理
- **精准修改拍摄时间与文件修改时间**：支持单张/批量设置拍摄时间与修改时间，支持「使用推算时间」「跟随拍摄时间」「按序递进」及智能日期粘贴解析。
- **按拍摄时间批量重命名**：内置常用模板与实时预览，同时间照片支持拖拽调整序号。
- **移动、复制与回收站**：支持跨相册无损移动/复制（保留原照片修改时间），误删照片进入回收站并保留原路径与删除时间，支持一键还原。
- **相似照片清理**：本地视觉指纹聚类识别连拍与相似照片，辅助释放存储空间。

### 3. 补全位置与足迹地图
- **智能推算并补全 GPS**：结合时间相近的已定位照片，为缺失位置的照片一键推算或地图选点补全经纬度，支持还原原生备份位置。
- **沉浸式足迹地图**（高德 3D 地图）：
  - 四种视图模式：**智能弧线**、**贴合道路**、**地图点亮**、**仅看照片**；
  - 支持**年份 / 月份 / 日期**与**城市 / 区县 / 景区**交集联动筛选；
  - 支持**轨迹动态回放**与 **GPX 轨迹导入/导出**（导出至系统 `Download/光影相册/`）；
  - 点击地图聚合气泡或点亮光斑弹出停留点卡片，上拖展开为 5 列网格抽屉，并按**城市 → 区县 → 街道**自动分组、搭配右侧地名滑轨定位。

### 4. 克制的隐私与两级权限设计
- **100% 本地处理**：不上传原图与相册元数据。
- **先读后写、按需授权**：首次打开仅申请系统媒体读取权限即可浏览全部相册与足迹地图；仅在触发修改时间、补全位置、重命名、移动/删除等写操作时，按需引导开启「允许管理所有文件」。

---

## 🛠️ 技术栈

- **语言与 UI**：Kotlin、Jetpack Compose（`compose-bom:2024.12.01`）、Material 3
- **图片与媒体**：Coil (`coil-compose` / `coil-video` 2.7.0)、`androidx.exifinterface:1.4.0`
- **地图与逆地理**：高德地图 3D SDK (`com.amap.api:3dmap:9.8.3`)、高德搜索 (`com.amap.api:search:9.7.1`)
- **测试**：JUnit 4（核心时间算法、位置聚合、重命名、去重与手势逻辑均配有单元测试）

---

## 📁 目录结构

```text
app/src/main/java/com/chocay/lumigallery/
├── MainActivity.kt        # 入口 Activity、Edge-to-Edge 与两级权限检查
├── backup/                # 相册配置与元数据备份恢复
├── diag/                  # 崩溃日志与照片诊断报告
├── file/                  # 文件传输、重命名、修改时间保持、SAF 选目录与回收站
├── location/              # 经纬度、高德逆地理缓存、路线贴合、GPX 导入导出与足迹聚合
├── media/                 # 相册扫描、缩略图缓存、动图解码与视觉指纹
├── model/                 # 相册/照片数据模型、筛选、排序与去重规则
├── time/                  # EXIF 时间读写、推算引擎与批量计划生成
└── ui/
    ├── components/        # 通用抽屉、液态玻璃悬浮栏、快滑滚动条、日期选择器等
    ├── location/          # 足迹地图、选点与补全位置界面
    ├── screens/           # 首页相册、网格、设置、回收站与相似清理界面
    ├── theme/             # 浅/深色主题、字号与间距 Token
    └── viewer/            # 全屏详情看图与参数面板
```

---

## 🚀 本地构建与运行

### 1. 环境准备
- **JDK**：JDK 21
- **Android Studio**：Ladybug 或更高版本（Gradle 8.13）

### 2. 配置高德地图 Key（可选）
在项目根目录创建或编辑 `local.properties`（已加入 `.gitignore`，不会提交到仓库）：

```properties
sdk.dir=/path/to/Android/sdk
amap.key=你的高德_Android_Key
```

> **注意**：高德开放平台 Key 需绑定包名 `com.chocay.lumigallery` 与对应签名证书的 SHA1。如果暂不配置 `amap.key`，工程仍可正常编译运行，仅内置地图页会提示未配置 Key。

### 3. 配置 Release 签名（可选）
如需构建 Release 包，在根目录创建 `keystore.properties`（同样已在 `.gitignore` 中忽略）：

```properties
storeFile=your-release.jks
storePassword=your-store-password
keyAlias=your-alias
keyPassword=your-key-password
```

未配置 `keystore.properties` 时，`assembleRelease` 会自动回退使用 Debug 签名。

### 4. 常用命令

```bash
# 运行全部单元测试
./gradlew testDebugUnitTest

# 构建 Debug APK
./gradlew assembleDebug

# 构建 Release APK
./gradlew assembleRelease
```
