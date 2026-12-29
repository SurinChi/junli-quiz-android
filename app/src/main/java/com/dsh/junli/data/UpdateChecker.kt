package com.dsh.junli.data

import android.content.Context
import org.json.JSONArray
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val versionName: String,
    val downloadUrl: String,
    val fileName: String,
    val notes: String,
    val sizeBytes: Long
)

sealed interface UpdateLookup {
    data class Available(val info: UpdateInfo) : UpdateLookup
    data object UpToDate : UpdateLookup
}

/**
 * 从 Gitee 仓库的「发行版（Releases）」读取新版本。
 * 仓库只存放公开的构建产物与 README，不包含源码。
 * 发布新版本时：标题 tag 用 v1.8 这样的格式，并把 APK 作为附件上传。
 */
object UpdateChecker {
    const val GITEE_OWNER = "surinchi"
    const val GITEE_REPO = "junli-quiz-releases"
    const val GITEE_REPO_URL = "https://gitee.com/$GITEE_OWNER/$GITEE_REPO"
    private const val RELEASES_API =
        "https://gitee.com/api/v5/repos/$GITEE_OWNER/$GITEE_REPO/releases?direction=desc&per_page=30"

    fun fetchLatest(currentVersionName: String): UpdateLookup {
        val body = httpGetText(RELEASES_API)
        val releases = JSONArray(body)
        if (releases.length() == 0) throw IOException("Gitee 仓库还没有发布版本")

        var bestVersion: List<Int>? = null
        var bestInfo: UpdateInfo? = null
        for (i in 0 until releases.length()) {
            val release = releases.optJSONObject(i) ?: continue
            if (release.optBoolean("prerelease", false)) continue
            val version = parseVersion(release.optString("tag_name"))
                ?: parseVersion(release.optString("name")) ?: continue
            val assets = release.optJSONArray("assets") ?: continue
            var apkName: String? = null
            var apkUrl: String? = null
            var apkSize = 0L
            for (j in 0 until assets.length()) {
                val asset = assets.optJSONObject(j) ?: continue
                val name = asset.optString("name")
                val url = asset.optString("browser_download_url").trim()
                if (name.endsWith(".apk", ignoreCase = true) && url.isNotEmpty()) {
                    apkName = name
                    apkUrl = url
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }
            if (apkName == null || apkUrl == null) continue
            if (bestVersion == null || compareVersion(version, bestVersion) > 0) {
                bestVersion = version
                bestInfo = UpdateInfo(
                    versionName = release.optString("tag_name").trim().trimStart('v', 'V')
                        .ifEmpty { release.optString("name") },
                    downloadUrl = apkUrl,
                    fileName = apkName,
                    notes = release.optString("body").trim().take(800),
                    sizeBytes = apkSize
                )
            }
        }

        val latest = bestInfo ?: throw IOException("还没有找到带 APK 附件的发行版")
        val current = parseVersion(currentVersionName) ?: emptyList()
        return if (bestVersion != null && compareVersion(bestVersion, current) > 0) {
            UpdateLookup.Available(latest)
        } else {
            UpdateLookup.UpToDate
        }
    }

    /** 下载并校验更新包，返回已下载好的 APK 文件。调用方放在 IO 线程执行。 */
    suspend fun downloadUpdate(
        context: Context,
        info: UpdateInfo,
        onProgress: suspend (Float) -> Unit
    ): File {
        val dir = File(context.filesDir, "update").apply { mkdirs() }
        val temp = File(dir, "update.apk.part")
        val target = File(dir, "update.apk")
        val connection = openConnection(info.downloadUrl, "*/*")
        try {
            val total = if (info.sizeBytes > 0) info.sizeBytes else connection.contentLengthLong
            var downloaded = 0L
            var lastPercent = -1
            connection.inputStream.use { input ->
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            val percent = (downloaded * 100 / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent / 100f)
                            }
                        }
                    }
                }
            }
            if (downloaded <= 0L) throw IOException("下载内容为空")
            val head = ByteArray(2)
            FileInputStream(temp).use { it.read(head) }
            if (head[0] != 'P'.code.toByte() || head[1] != 'K'.code.toByte()) {
                temp.delete()
                throw IOException("下载到的文件不是有效的 APK")
            }
            onProgress(1f)
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) throw IOException("无法保存更新文件")
            return target
        } catch (e: Exception) {
            temp.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }

    fun parseVersion(text: String): List<Int>? {
        val match = Regex("\\d+(?:\\.\\d+)*").find(text) ?: return null
        return match.value.split('.').mapNotNull { it.toIntOrNull() }
    }

    fun compareVersion(a: List<Int>, b: List<Int>): Int {
        val size = maxOf(a.size, b.size)
        for (i in 0 until size) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    private fun httpGetText(url: String): String {
        val connection = openConnection(url, "application/json, */*")
        try {
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(url: String, accept: String): HttpURLConnection {
        var current = URL(url)
        var redirects = 0
        while (true) {
            val connection = current.openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("User-Agent", "JunliQuiz-UpdateChecker")
            connection.setRequestProperty("Accept", accept)
            connection.setRequestProperty("Referer", "https://gitee.com/")
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank() || ++redirects > 5) {
                    throw IOException("网络重定向异常（HTTP $code）")
                }
                current = URL(current, location)
                continue
            }
            if (code !in 200..299) {
                connection.disconnect()
                if (code == 404) throw IOException("没有找到发布页，请确认 Gitee 仓库已经创建并发布过版本")
                throw IOException("服务器返回 HTTP $code")
            }
            return connection
        }
    }
}
