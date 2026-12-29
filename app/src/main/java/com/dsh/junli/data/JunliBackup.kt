package com.dsh.junli.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

/** Android 与网页版共用的数据备份格式。字段使用 Android 端原生名称（timeSpentMillis / 大写 mode）。 */
const val JUNLI_BACKUP_APP = "junli-quiz"
const val JUNLI_BACKUP_FORMAT_VERSION = 1

enum class BackupImportMode { OVERWRITE, MERGE }

data class BackupSettings(
    val autoAdvanceEnabled: Boolean,
    val autoAdvanceSeconds: Float,
    val instantSubmit: Boolean = false,
    val updateCheckMode: UpdateCheckMode?,
    val saveCardShowAccuracy: Boolean,
    val saveCardShowTime: Boolean,
    val saveCardShowStatus: Boolean,
    val saveCardShowProgress: Boolean
)

data class JunliBackupData(
    val settings: BackupSettings?,
    val questionRecords: Map<Int, QuestionRecord>,
    val quizSaves: List<QuizSave>,
    val knowledgeSaves: List<KnowledgeSave>,
    val termSaves: List<TermSave>,
    val source: String = "",
    val exportedAt: Long = 0L
)

data class BackupImportResult(val success: Boolean, val message: String)

class BackupFormatException(message: String) : Exception(message)

/**
 * 备份 JSON 的读写与合并规则。
 * 覆盖：用备份替换本机全部数据；融合：题目记录累加 attempts/wrongs，同一 ID 的存档保留 updatedAt 较新的一份，设置保持本机不变。
 */
object JunliBackupCodec {

    fun encode(
        settings: BackupSettings,
        questionRecords: Map<Int, QuestionRecord>,
        quizSaves: List<QuizSave>,
        knowledgeSaves: List<KnowledgeSave>,
        termSaves: List<TermSave>,
        source: String = "android",
        exportedAt: Long = System.currentTimeMillis()
    ): String {
        val data = JSONObject()
        data.put("settings", JSONObject().apply {
            put("autoAdvanceEnabled", settings.autoAdvanceEnabled)
            put("autoAdvanceSeconds", settings.autoAdvanceSeconds.toDouble())
            put("instantSubmit", settings.instantSubmit)
            settings.updateCheckMode?.let { put("updateCheckMode", it.name) }
            put("saveCardShowAccuracy", settings.saveCardShowAccuracy)
            put("saveCardShowTime", settings.saveCardShowTime)
            put("saveCardShowStatus", settings.saveCardShowStatus)
            put("saveCardShowProgress", settings.saveCardShowProgress)
        })

        data.put("questionRecords", JSONObject().apply {
            for ((id, record) in questionRecords) {
                put(id.toString(), JSONObject().apply {
                    put("attempts", record.attempts)
                    put("wrongs", record.wrongs)
                    put("lastCorrect", record.lastCorrect ?: JSONObject.NULL)
                })
            }
        })

        data.put("quizSaves", JSONArray().apply {
            for (save in quizSaves) {
                put(JSONObject().apply {
                    put("id", save.id)
                    put("mode", save.mode.name)
                    put("createdAt", save.createdAt)
                    put("updatedAt", save.updatedAt)
                    put("pinned", save.pinned)
                    put("timeSpentMillis", save.timeSpentMillis)
                    put("questionIds", JSONArray(save.questionIds))
                    put("answers", JSONObject().apply {
                        for ((id, chosen) in save.answers) {
                            put(id.toString(), JSONArray(chosen.sorted()))
                        }
                    })
                    put("submittedIds", JSONArray(save.submittedIds.sorted()))
                    put("index", save.index)
                    save.deadlineEpochMs?.let { put("deadlineEpochMs", it) }
                    put("completed", save.completed)
                    put("autoSubmitted", save.autoSubmitted)
                    put("name", save.name)
                })
            }
        })

        data.put("knowledgeSaves", JSONArray().apply {
            for (save in knowledgeSaves) {
                put(JSONObject().apply {
                    put("id", save.id)
                    put("createdAt", save.createdAt)
                    put("updatedAt", save.updatedAt)
                    put("pinned", save.pinned)
                    put("timeSpentMillis", save.timeSpentMillis)
                    put("masteredIds", JSONArray(save.masteredIds.sorted()))
                    save.currentId?.let { put("currentId", it) }
                    put("name", save.name)
                })
            }
        })

        data.put("termSaves", JSONArray().apply {
            for (save in termSaves) {
                put(JSONObject().apply {
                    put("id", save.id)
                    put("createdAt", save.createdAt)
                    put("updatedAt", save.updatedAt)
                    put("pinned", save.pinned)
                    put("timeSpentMillis", save.timeSpentMillis)
                    put("seenIds", JSONArray(save.seenIds.sorted()))
                    save.currentId?.let { put("currentId", it) }
                    put("rounds", save.rounds)
                    put("name", save.name)
                })
            }
        })

        return JSONObject().apply {
            put("app", JUNLI_BACKUP_APP)
            put("formatVersion", JUNLI_BACKUP_FORMAT_VERSION)
            put("exportedAt", exportedAt)
            put("source", source)
            put("data", data)
        }.toString(2)
    }

    fun decode(text: String): JunliBackupData {
        val root = try {
            JSONObject(text)
        } catch (_: Exception) {
            throw BackupFormatException("备份文件不是有效的 JSON。")
        }
        if (root.optString("app") != JUNLI_BACKUP_APP) {
            throw BackupFormatException("这不是军理刷题导出的备份文件。")
        }
        val version = root.optInt("formatVersion", -1)
        if (version < 1 || version > JUNLI_BACKUP_FORMAT_VERSION) {
            throw BackupFormatException("不支持的备份格式版本：${if (version < 0) "未知" else version.toString()}。")
        }
        val data = root.optJSONObject("data") ?: throw BackupFormatException("备份文件缺少 data 字段。")
        try {
            val settings = data.optJSONObject("settings")?.let { obj ->
                val rawMode = obj.optString("updateCheckMode", "")
                val mode = rawMode.takeIf { it.isNotEmpty() }?.let { name ->
                    runCatching { UpdateCheckMode.valueOf(name) }.getOrNull()
                }
                val seconds = (obj.optDouble("autoAdvanceSeconds", 0.7).coerceIn(0.0, 10.0) * 10.0).roundToInt() / 10.0
                BackupSettings(
                    autoAdvanceEnabled = obj.optBoolean("autoAdvanceEnabled", true),
                    autoAdvanceSeconds = seconds.toFloat(),
                    instantSubmit = obj.optBoolean("instantSubmit", false),
                    updateCheckMode = mode,
                    saveCardShowAccuracy = obj.optBoolean("saveCardShowAccuracy", true),
                    saveCardShowTime = obj.optBoolean("saveCardShowTime", false),
                    saveCardShowStatus = obj.optBoolean("saveCardShowStatus", false),
                    saveCardShowProgress = obj.optBoolean("saveCardShowProgress", true)
                )
            }

            val records = mutableMapOf<Int, QuestionRecord>()
            data.optJSONObject("questionRecords")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val id = key.toIntOrNull() ?: throw BackupFormatException("题目记录中存在无效的题目 ID：$key")
                    val item = obj.optJSONObject(key) ?: throw BackupFormatException("题目记录 $key 格式无效。")
                    val attempts = item.optInt("attempts", 0).coerceAtLeast(0)
                    val wrongs = item.optInt("wrongs", 0).coerceAtLeast(0)
                    val lastCorrect = if (!item.has("lastCorrect") || item.isNull("lastCorrect")) null else item.optBoolean("lastCorrect", false)
                    if (attempts > 0 || wrongs > 0 || lastCorrect != null) {
                        records[id] = QuestionRecord(attempts = attempts, wrongs = wrongs, lastCorrect = lastCorrect)
                    }
                }
            }

            val quizSaves = data.optJSONArray("quizSaves")?.let { array ->
                (0 until array.length()).map { index ->
                    val item = array.optJSONObject(index) ?: throw BackupFormatException("刷题存档第 ${index + 1} 项格式无效。")
                    val id = item.optString("id").trim()
                    if (id.isEmpty()) throw BackupFormatException("刷题存档第 ${index + 1} 项缺少 ID。")
                    val modeName = item.optString("mode").uppercase(Locale.ROOT)
                    val mode = runCatching { QuizMode.valueOf(modeName) }.getOrNull()
                        ?: throw BackupFormatException("刷题存档 $id 的模式无效：${item.optString("mode")}")
                    val createdAt = item.optLong("createdAt", 0L)
                    if (createdAt <= 0L) throw BackupFormatException("刷题存档 $id 缺少创建时间。")
                    val answersObj = item.optJSONObject("answers") ?: JSONObject()
                    val answers = mutableMapOf<Int, Set<Int>>()
                    val answerKeys = answersObj.keys()
                    while (answerKeys.hasNext()) {
                        val key = answerKeys.next()
                        val questionId = key.toIntOrNull() ?: throw BackupFormatException("刷题存档 $id 的答案题目 ID 无效：$key")
                        val chosen = readIntSet(answersObj.optJSONArray(key), "刷题存档 $id 的答案 $key")
                        if (chosen.isNotEmpty()) answers[questionId] = chosen
                    }
                    val questionIds = readIntList(item.optJSONArray("questionIds"), "刷题存档 $id 的题目列表").distinct()
                    if (questionIds.isEmpty()) throw BackupFormatException("刷题存档 $id 没有题目。")
                    val submitted = readIntSet(item.optJSONArray("submittedIds"), "刷题存档 $id 的已提交题目")
                    val deadline = if (item.has("deadlineEpochMs") && !item.isNull("deadlineEpochMs")) item.optLong("deadlineEpochMs") else null
                    QuizSave(
                        id = id,
                        mode = mode,
                        createdAt = createdAt,
                        updatedAt = item.optLong("updatedAt", createdAt),
                        pinned = item.optBoolean("pinned", false),
                        timeSpentMillis = item.optLong("timeSpentMillis", 0L).coerceAtLeast(0L),
                        questionIds = questionIds,
                        answers = answers,
                        submittedIds = submitted,
                        index = item.optInt("index", 0).coerceAtLeast(0),
                        deadlineEpochMs = deadline,
                        completed = item.optBoolean("completed", false),
                        autoSubmitted = item.optBoolean("autoSubmitted", false),
                        name = item.optString("name", "")
                    )
                }
            } ?: emptyList()

            val knowledgeSaves = data.optJSONArray("knowledgeSaves")?.let { array ->
                (0 until array.length()).map { index ->
                    val item = array.optJSONObject(index) ?: throw BackupFormatException("知识点存档第 ${index + 1} 项格式无效。")
                    val id = item.optString("id").trim()
                    if (id.isEmpty()) throw BackupFormatException("知识点存档第 ${index + 1} 项缺少 ID。")
                    val createdAt = item.optLong("createdAt", 0L)
                    if (createdAt <= 0L) throw BackupFormatException("知识点存档 $id 缺少创建时间。")
                    KnowledgeSave(
                        id = id,
                        createdAt = createdAt,
                        updatedAt = item.optLong("updatedAt", createdAt),
                        pinned = item.optBoolean("pinned", false),
                        timeSpentMillis = item.optLong("timeSpentMillis", 0L).coerceAtLeast(0L),
                        masteredIds = readIntSet(item.optJSONArray("masteredIds"), "知识点存档 $id 的已掌握列表"),
                        currentId = if (item.has("currentId") && !item.isNull("currentId")) item.optInt("currentId") else null,
                        name = item.optString("name", "")
                    )
                }
            } ?: emptyList()

            val termSaves = data.optJSONArray("termSaves")?.let { array ->
                (0 until array.length()).map { index ->
                    val item = array.optJSONObject(index) ?: throw BackupFormatException("名词存档第 ${index + 1} 项格式无效。")
                    val id = item.optString("id").trim()
                    if (id.isEmpty()) throw BackupFormatException("名词存档第 ${index + 1} 项缺少 ID。")
                    val createdAt = item.optLong("createdAt", 0L)
                    if (createdAt <= 0L) throw BackupFormatException("名词存档 $id 缺少创建时间。")
                    TermSave(
                        id = id,
                        createdAt = createdAt,
                        updatedAt = item.optLong("updatedAt", createdAt),
                        pinned = item.optBoolean("pinned", false),
                        timeSpentMillis = item.optLong("timeSpentMillis", 0L).coerceAtLeast(0L),
                        seenIds = readIntSet(item.optJSONArray("seenIds"), "名词存档 $id 的已看列表"),
                        currentId = if (item.has("currentId") && !item.isNull("currentId")) item.optInt("currentId") else null,
                        rounds = item.optInt("rounds", 0).coerceAtLeast(0),
                        name = item.optString("name", "")
                    )
                }
            } ?: emptyList()

            return JunliBackupData(
                settings = settings,
                questionRecords = records,
                quizSaves = quizSaves,
                knowledgeSaves = knowledgeSaves,
                termSaves = termSaves,
                source = root.optString("source", ""),
                exportedAt = root.optLong("exportedAt", 0L)
            )
        } catch (e: BackupFormatException) {
            throw e
        } catch (_: Exception) {
            throw BackupFormatException("备份文件内容格式不正确，无法读取。")
        }
    }

    fun mergeQuestionRecords(local: Map<Int, QuestionRecord>, remote: Map<Int, QuestionRecord>): Map<Int, QuestionRecord> {
        val merged = local.toMutableMap()
        for ((id, incoming) in remote) {
            val existing = merged[id]
            if (existing == null) {
                merged[id] = incoming
                continue
            }
            val lastCorrect = when {
                incoming.attempts > existing.attempts -> incoming.lastCorrect
                incoming.attempts < existing.attempts -> existing.lastCorrect
                else -> incoming.lastCorrect ?: existing.lastCorrect
            }
            merged[id] = QuestionRecord(
                attempts = existing.attempts + incoming.attempts,
                wrongs = existing.wrongs + incoming.wrongs,
                lastCorrect = lastCorrect
            )
        }
        return merged
    }

    fun mergeQuizSaves(local: List<QuizSave>, remote: List<QuizSave>): List<QuizSave> =
        mergeNewerById(local, remote, { it.id }, { it.updatedAt })

    fun mergeKnowledgeSaves(local: List<KnowledgeSave>, remote: List<KnowledgeSave>): List<KnowledgeSave> =
        mergeNewerById(local, remote, { it.id }, { it.updatedAt })

    fun mergeTermSaves(local: List<TermSave>, remote: List<TermSave>): List<TermSave> =
        mergeNewerById(local, remote, { it.id }, { it.updatedAt })

    private fun <T> mergeNewerById(local: List<T>, remote: List<T>, idOf: (T) -> String, updatedAt: (T) -> Long): List<T> {
        val merged = LinkedHashMap<String, T>()
        for (item in local) merged[idOf(item)] = item
        for (item in remote) {
            val existing = merged[idOf(item)]
            if (existing == null || updatedAt(item) > updatedAt(existing)) merged[idOf(item)] = item
        }
        return merged.values.toList()
    }

    private fun readIntList(array: JSONArray?, field: String): List<Int> {
        if (array == null) return emptyList()
        val result = mutableListOf<Int>()
        for (i in 0 until array.length()) {
            val value = array.opt(i)
            if (value !is Number) throw BackupFormatException("$field 第 ${i + 1} 项不是数字。")
            val number = value.toDouble()
            if (number % 1.0 != 0.0 || number < 0.0 || number > Int.MAX_VALUE.toDouble()) {
                throw BackupFormatException("$field 第 ${i + 1} 项不是有效的题目/选项序号。")
            }
            result.add(number.toInt())
        }
        return result
    }

    private fun readIntSet(array: JSONArray?, field: String): Set<Int> = readIntList(array, field).toSet()
}
