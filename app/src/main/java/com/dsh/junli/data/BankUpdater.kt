package com.dsh.junli.data

import android.content.Context
import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

enum class BankUpdateMode { SILENT, NEVER }

data class BankManifest(val version: String, val notes: String = "")

data class BankNotice(val version: String, val notes: String)

/**
 * 题库动态更新的本地仓库与 Gitee 下载器。
 *
 * - 远端：https://gitee.com/surinchi/junli-quiz-data 的 main 分支
 *   - version.json
 *   - data/questions.json / data/knowledge.json / data/terms.json
 * - 下载先写入 filesDir/bank/staged/，完整校验后才保留；绝不直接改当前题库。
 * - 下次 App 启动时由 MainActivity 在创建 ViewModel 之前调用 promoteStaged()：
 *   把 staged 原子替换到 active，并记录待展示的更新公告。
 * - 更新只替换题库文件，不触碰答题记录/存档的 SharedPreferences。
 * - 为保护已有存档引用：新题库必须保留旧题库的全部 questions/knowledge/terms ID；
 *   缺少任何旧 ID 的更新会被拒绝，当前题库和记录保持原样。
 */
object BankRepository {

    const val BUNDLED_VERSION = "1.6"
    private const val RAW_BASE = "https://gitee.com/surinchi/junli-quiz-data/raw/main"
    private const val MANIFEST_URL = "$RAW_BASE/version.json"
    private const val API_CONTENTS = "https://gitee.com/api/v5/repos/surinchi/junli-quiz-data/contents"
    private const val PREFS_NAME = "junli_bank_update_v1"
    private const val KEY_PENDING_VERSION = "pending_version"
    private const val KEY_PENDING_NOTES = "pending_notes"
    private const val MAX_FILE_BYTES = 8 * 1024 * 1024

    private val BANK_FILES = listOf("questions.json", "knowledge.json", "terms.json")
    private val VERSION_REGEX = Regex("^\\d+(?:\\.\\d+)*$")

    private fun bankRoot(context: Context): File = File(context.filesDir, "bank")
    private fun activeDir(context: Context): File = File(bankRoot(context), "active")
    private fun stagedDir(context: Context): File = File(bankRoot(context), "staged")

    private fun activeComplete(context: Context): File? {
        val dir = activeDir(context)
        if (!dir.isDirectory) return null
        if (!File(dir, "version.json").isFile) return null
        if (BANK_FILES.any { !File(dir, it).isFile }) return null
        return dir
    }

    /** 当前生效题库的文本：优先 filesDir/bank/active，不存在/不完整时回退内置 assets。 */
    fun readText(context: Context, name: String): String {
        val dir = activeComplete(context)
        if (dir != null) {
            try {
                val file = File(dir, name)
                if (file.isFile) return file.readText(Charsets.UTF_8)
            } catch (_: Exception) {
                // 读取失败回退内置题库，绝不阻塞启动
            }
        }
        return context.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    fun currentManifest(context: Context): BankManifest {
        val dir = activeComplete(context) ?: return BankManifest(BUNDLED_VERSION)
        return try {
            parseManifest(File(dir, "version.json").readText(Charsets.UTF_8))
        } catch (_: Exception) {
            BankManifest(BUNDLED_VERSION)
        }
    }

    fun currentVersion(context: Context): String = currentManifest(context).version

    /** staged 目录中完整存在的版本；如果尚未下载或文件不全则为 null。 */
    fun stagedVersion(context: Context): String? {
        val dir = stagedDir(context)
        if (!dir.isDirectory) return null
        if (BANK_FILES.any { !File(dir, it).isFile }) return null
        return try {
            parseManifest(File(dir, "version.json").readText(Charsets.UTF_8)).version
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 在 App 启动、加载题库前调用。若存在完整 staged 题库，则把 active 备份后替换并写入公告信息。
     * 返回 true 表示本次启动了新题库。
     */
    fun promoteStaged(context: Context): Boolean {
        val root = bankRoot(context).apply { mkdirs() }
        val staged = stagedDir(context)
        if (!staged.isDirectory) return false
        if (BANK_FILES.any { !File(staged, it).isFile } || !File(staged, "version.json").isFile) {
            staged.deleteRecursively()
            return false
        }
        val manifest = try {
            parseManifest(File(staged, "version.json").readText(Charsets.UTF_8))
        } catch (_: Exception) {
            staged.deleteRecursively()
            return false
        }
        val active = activeDir(context)
        val backup = File(root, "active_backup")
        backup.deleteRecursively()
        if (active.exists() && !active.renameTo(backup)) {
            // 连当前题库目录都不能改名时保留 staged，下次启动再尝试
            return false
        }
        val promoted = staged.renameTo(active)
        if (!promoted) {
            if (backup.exists()) backup.renameTo(active)
            return false
        }
        backup.deleteRecursively()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_PENDING_VERSION, manifest.version)
            .putString(KEY_PENDING_NOTES, manifest.notes)
            .apply()
        return true
    }

    fun pendingNotice(context: Context): BankNotice? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val version = prefs.getString(KEY_PENDING_VERSION, null) ?: return null
        return BankNotice(version, prefs.getString(KEY_PENDING_NOTES, "") ?: "")
    }

    fun markNoticeShown(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove(KEY_PENDING_VERSION)
            .remove(KEY_PENDING_NOTES)
            .apply()
    }

    /**
     * 在后台线程调用：检查 Gitee 上的 version.json，若比当前生效版本和已暂存版本都新，
     * 下载三份题库并校验后写入 staged。返回当前已暂存（可供下次启动生效）的版本，失败返回 null。
     * 不修改 active 和任何用户记录。
     */
    fun downloadNewBank(context: Context, currentVersion: String): String? {
        return try {
            val remote = parseManifest(httpGetText(MANIFEST_URL))
            if (compareVersions(remote.version, currentVersion) <= 0) return null
            val stagedNow = stagedVersion(context)
            if (stagedNow != null && compareVersions(remote.version, stagedNow) <= 0) {
                return stagedNow
            }

            // 三份题库 JSON 含军事理论内容，Gitee raw 域名会返回 451；
            // 改用 Gitee OpenAPI 的 contents 接口（返回 base64 文件内容）读取。
            val questionsText = httpGetContent("data/questions.json")
            val knowledgeText = httpGetContent("data/knowledge.json")
            val termsText = httpGetContent("data/terms.json")

            val newQuestions = QuestionBank.parseQuestions(questionsText)
            val newKnowledge = QuestionBank.parseKnowledge(knowledgeText)
            val newTerms = QuestionBank.parseTerms(termsText)
            if (newQuestions.isEmpty() || newKnowledge.isEmpty() || newTerms.isEmpty()) {
                throw IOException("远端题库为空或格式不正确")
            }
            val newQuestionIds = newQuestions.map { it.id }
            val newKnowledgeIds = newKnowledge.map { it.id }
            val newTermIds = newTerms.map { it.id }
            if (newQuestionIds.size != newQuestionIds.toSet().size ||
                newKnowledgeIds.size != newKnowledgeIds.toSet().size ||
                newTermIds.size != newTermIds.toSet().size
            ) {
                throw IOException("远端题库存在重复 ID")
            }
            val currentQuestionIds = QuestionBank.load(context).map { it.id }.toSet()
            val currentKnowledgeIds = QuestionBank.loadKnowledge(context).map { it.id }.toSet()
            val currentTermIds = QuestionBank.loadTerms(context).map { it.id }.toSet()
            if (!newQuestionIds.toSet().containsAll(currentQuestionIds) ||
                !newKnowledgeIds.toSet().containsAll(currentKnowledgeIds) ||
                !newTermIds.toSet().containsAll(currentTermIds)
            ) {
                // 为保护旧存档/答题记录：远端不得删除任何既有题号、知识点 ID、名词 ID
                throw IOException("远端题库缺少已有条目 ID，已取消更新以保护答题记录")
            }

            val root = bankRoot(context).apply { mkdirs() }
            val temp = File(root, "staged_tmp")
            temp.deleteRecursively()
            temp.mkdirs()
            File(temp, "version.json").writeText(
                JSONObject().apply {
                    put("version", remote.version)
                    put("notes", remote.notes)
                }.toString(2),
                Charsets.UTF_8
            )
            File(temp, "questions.json").writeText(questionsText, Charsets.UTF_8)
            File(temp, "knowledge.json").writeText(knowledgeText, Charsets.UTF_8)
            File(temp, "terms.json").writeText(termsText, Charsets.UTF_8)

            val staged = stagedDir(context)
            staged.deleteRecursively()
            if (!temp.renameTo(staged)) {
                temp.copyRecursively(staged, overwrite = true)
                temp.deleteRecursively()
            }
            remote.version
        } catch (_: Exception) {
            null
        }
    }

    private fun parseManifest(text: String): BankManifest {
        val obj = JSONObject(text)
        val version = obj.optString("version").trim()
        if (!VERSION_REGEX.matches(version)) throw IOException("题库版本格式无效")
        return BankManifest(version, obj.optString("notes", "").trim())
    }

    fun compareVersions(a: String, b: String): Int {
        val left = a.split('.').map { it.toIntOrNull() ?: 0 }
        val right = b.split('.').map { it.toIntOrNull() ?: 0 }
        val count = maxOf(left.size, right.size)
        for (i in 0 until count) {
            val diff = (left.getOrElse(i) { 0 }) - (right.getOrElse(i) { 0 })
            if (diff != 0) return if (diff < 0) -1 else 1
        }
        return 0
    }

    private fun httpGetText(url: String): String {
        var current = URL(url)
        var redirects = 0
        while (true) {
            val connection = current.openConnection() as HttpURLConnection
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", "JunliQuiz-BankUpdater")
            connection.setRequestProperty("Accept", "application/json, text/plain, */*")
            try {
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location")
                    connection.disconnect()
                    if (location.isNullOrBlank() || ++redirects > 5) throw IOException("题目库下载重定向异常")
                    current = URL(current, location)
                    continue
                }
                if (code !in 200..299) throw IOException("题目库下载 HTTP $code")
                val data = connection.inputStream.use { readLimited(it) }
                return String(data, Charsets.UTF_8)
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun httpGetContent(path: String): String {
        val body = httpGetText("$API_CONTENTS/$path?ref=main")
        val obj = JSONObject(body)
        if (obj.optString("type") != "file") throw IOException("题库接口返回的不是文件")
        val encoded = obj.optString("content", "")
        if (!obj.optString("encoding").equals("base64", ignoreCase = true)) {
            throw IOException("题库接口编码格式不支持")
        }
        val cleaned = encoded.replace("\n", "").replace("\r", "")
        val data = Base64.decode(cleaned, Base64.DEFAULT)
        return String(data, Charsets.UTF_8)
    }

    private fun readLimited(input: java.io.InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > MAX_FILE_BYTES) throw IOException("题目库文件过大")
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}
