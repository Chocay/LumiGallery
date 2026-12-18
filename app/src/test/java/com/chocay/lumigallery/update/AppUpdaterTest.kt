package com.chocay.lumigallery.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun versionComparisonUsesNumericSegmentsInsteadOfLexicographicalOrder() {
        assertTrue(AppUpdater.isNewerVersion("v1.2.375", "1.2.374"))
        assertTrue(AppUpdater.isNewerVersion("V1.3.0", "1.2.374"))
        assertTrue(AppUpdater.isNewerVersion("1.2.400", "1.2.90"))
        assertFalse(AppUpdater.isNewerVersion("v1.2.9", "1.2.374"))
        assertFalse(AppUpdater.isNewerVersion("v1.2.374", "1.2.374"))
        assertFalse(AppUpdater.isNewerVersion("v1.2.373", "1.2.374"))
        assertFalse(AppUpdater.isNewerVersion("release-notes", "1.2.374"))
    }

    @Test
    fun parseLatestReleaseSelectsMatchingAbiApkAndSkipsPrerelease() {
        val json = """
            {
              "tag_name": "v1.2.375",
              "name": "光影相册 v1.2.375",
              "body": "1. 优化地图足迹\n2. 新增应用更新",
              "html_url": "https://github.com/Chocay/LumiGallery/releases/tag/v1.2.375",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "LumiGallery-v1.2.375-armeabi-v7a.apk",
                  "browser_download_url": "https://example.com/arm32.apk",
                  "size": 20000000
                },
                {
                  "name": "LumiGallery-v1.2.375-arm64.apk",
                  "browser_download_url": "https://example.com/arm64.apk",
                  "size": 24540000
                }
              ]
            }
        """.trimIndent()

        val parsed = AppUpdater.parseLatestRelease(
            jsonText = json,
            currentVersion = "1.2.374",
            supportedAbis = arrayOf("arm64-v8a", "armeabi-v7a")
        )
        assertNotNull(parsed)
        assertEquals("v1.2.375", parsed!!.tagName)
        assertEquals("https://example.com/arm64.apk", parsed.apkUrl)
        assertEquals("LumiGallery-v1.2.375-arm64.apk", parsed.apkName)
        assertEquals(24540000L, parsed.apkSizeBytes)
        assertEquals("1. 优化地图足迹\n2. 新增应用更新", parsed.body)

        // 若已是最新版则返回 null
        assertNull(AppUpdater.parseLatestRelease(json, "1.2.375", arrayOf("arm64-v8a")))

        // prerelease 默认跳过
        val pre = json.replace("\"prerelease\": false", "\"prerelease\": true")
        assertNull(AppUpdater.parseLatestRelease(pre, "1.2.374", arrayOf("arm64-v8a")))
    }

    @Test
    fun parseWebFallbackReleaseExtractsApkUrlForNewerTag() {
        val html = """
            <ul>
              <li>
                <a href="/Chocay/LumiGallery/releases/download/v1.2.376/app-release.apk" rel="nofollow" data-turbo="false" class="wb-break-all">
                  <span class="text-bold">app-release.apk</span>
                </a>
              </li>
              <li>
                <a href="/Chocay/LumiGallery/archive/refs/tags/v1.2.376.zip">Source code (zip)</a>
              </li>
            </ul>
        """.trimIndent()

        val pageHtml = """
            <html>
              <head>
                <title>Release 增加更新弹窗 · Chocay/LumiGallery · GitHub</title>
              </head>
              <body>
                <div class="markdown-body tmp-my-3"><p>通过检查 GitHub 开源版本以更新应用</p></div>
              </body>
            </html>
        """.trimIndent()

        val parsed = AppUpdater.parseWebFallbackRelease(
            tagName = "v1.2.376",
            assetsHtml = html,
            currentVersion = "1.2.375",
            supportedAbis = arrayOf("arm64-v8a"),
            pageHtml = pageHtml
        )
        assertNotNull(parsed)
        assertEquals("v1.2.376", parsed!!.tagName)
        assertEquals("1.2.376", parsed.versionName)
        assertEquals("增加更新弹窗", parsed.releaseTitle)
        assertEquals("通过检查 GitHub 开源版本以更新应用", parsed.body)
        assertEquals(
            "https://github.com/Chocay/LumiGallery/releases/download/v1.2.376/app-release.apk",
            parsed.apkUrl
        )
        assertEquals("app-release.apk", parsed.apkName)
        assertEquals("https://github.com/Chocay/LumiGallery/releases/tag/v1.2.376", parsed.htmlUrl)

        assertEquals(
            "更新日志\n• 修复已知问题\n• 优化地图足迹",
            AppUpdater.formatReleaseNotes("### 更新日志\n- **修复已知问题**\n* `优化地图足迹`")
        )

        assertNull(
            AppUpdater.parseWebFallbackRelease(
                tagName = "v1.2.376",
                assetsHtml = html,
                currentVersion = "1.2.376",
                supportedAbis = arrayOf("arm64-v8a")
            )
        )
    }
}
