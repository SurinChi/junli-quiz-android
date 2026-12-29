package com.dsh.junli.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

enum class UpdateCheckMode {
    STARTUP,
    NEVER
}

class ProgressStore(context: Context) {

    private val prefs = context.getSharedPreferences("junli_learning_v2", Context.MODE_PRIVATE)
    private var recordsCache: Map<Int, QuestionRecord>? = null

    val questionRecords: Map<Int, QuestionRecord>
        get() = recordsCache ?: loadRecords().also { recordsCache = it }

    val autoAdvanceEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_ENABLED, true)

    val autoAdvanceSeconds: Float
        get() {
            val raw = prefs.all[KEY_AUTO_SECONDS] ?: return 0.7f
            val value = when (raw) {
                is Number -> raw.toFloat()
                is String -> raw.toFloatOrNull()
                else -> null
            } ?: return 0.7f
            return roundOne(value)
        }

    val updateCheckMode: UpdateCheckMode
        get() = runCatching {
            UpdateCheckMode.valueOf(
                prefs.getString(KEY_UPDATE_MODE, UpdateCheckMode.STARTUP.name)
                    ?: UpdateCheckMode.STARTUP.name
            )
        }.getOrDefault(UpdateCheckMode.STARTUP)

    val bankUpdateMode: BankUpdateMode
        get() = runCatching {
            BankUpdateMode.valueOf(
                prefs.getString(KEY_BANK_UPDATE_MODE, BankUpdateMode.SILENT.name)
                    ?: BankUpdateMode.SILENT.name
            )
        }.getOrDefault(BankUpdateMode.SILENT)

    /** 宽屏停靠题目面板的偏好；独立于学习数据，不进入备份。 */
    val dockPanelShown: Boolean
        get() = prefs.getBoolean(KEY_DOCK_PANEL_SHOWN, true)

    val saveCardShowAccuracy: Boolean
        get() = prefs.getBoolean(KEY_CARD_ACCURACY, true)

    val saveCardShowTime: Boolean
        get() = prefs.getBoolean(KEY_CARD_TIME, false)

    val saveCardShowStatus: Boolean
        get() = prefs.getBoolean(KEY_CARD_STATUS, false)

    val saveCardShowProgress: Boolean
        get() = prefs.getBoolean(KEY_CARD_PROGRESS, true)

    val instantSubmit: Boolean
        get() = prefs.getBoolean(KEY_INSTANT_SUBMIT, false)

    val knowledgeMastered: Set<Int>
        get() = prefs.getStringSet(KEY_KNOWLEDGE_MASTERED, emptySet())
            ?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()

    val knowledgeCurrentId: Int
        get() = prefs.getInt(KEY_KNOWLEDGE_CURRENT, -1)

    val termSeenIds: Set<Int>
        get() = prefs.getStringSet(KEY_TERM_SEEN, emptySet())
            ?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()

    val termCurrentId: Int
        get() = prefs.getInt(KEY_TERM_CURRENT, -1)

    val termRounds: Int
        get() = prefs.getInt(KEY_TERM_ROUNDS, 0)

    fun recordAttempt(questionId: Int, correct: Boolean): Map<Int, QuestionRecord> =
        recordAttempts(listOf(questionId to correct))

    fun recordAttempts(results: List<Pair<Int, Boolean>>): Map<Int, QuestionRecord> {
        if (results.isEmpty()) return questionRecords
        val updated = questionRecords.toMutableMap()
        for ((id, correct) in results) {
            val old = updated[id] ?: QuestionRecord()
            updated[id] = old.copy(
                attempts = old.attempts + 1,
                wrongs = old.wrongs + if (correct) 0 else 1,
                lastCorrect = correct
            )
        }
        recordsCache = updated
        saveRecords(updated)
        return updated
    }

    fun clearAnswerRecords() {
        recordsCache = emptyMap()
        prefs.edit().remove(KEY_RECORDS).apply()
    }

    /** Replaces the cached records, e.g. after pruning ids that no longer exist in the question bank. */
    fun replaceRecords(records: Map<Int, QuestionRecord>) {
        recordsCache = records
        saveRecords(records)
    }

    fun setAutoAdvance(enabled: Boolean, seconds: Float) {
        prefs.edit()
            .putBoolean(KEY_AUTO_ENABLED, enabled)
            .putFloat(KEY_AUTO_SECONDS, roundOne(seconds))
            .apply()
    }

    fun setUpdateCheckMode(mode: UpdateCheckMode) {
        prefs.edit().putString(KEY_UPDATE_MODE, mode.name).apply()
    }

    fun setBankUpdateMode(mode: BankUpdateMode) {
        prefs.edit().putString(KEY_BANK_UPDATE_MODE, mode.name).apply()
    }

    fun setDockPanelShown(show: Boolean) {
        prefs.edit().putBoolean(KEY_DOCK_PANEL_SHOWN, show).apply()
    }

    fun setSaveCardShowAccuracy(show: Boolean) {
        prefs.edit().putBoolean(KEY_CARD_ACCURACY, show).apply()
    }

    fun setSaveCardShowTime(show: Boolean) {
        prefs.edit().putBoolean(KEY_CARD_TIME, show).apply()
    }

    fun setSaveCardShowStatus(show: Boolean) {
        prefs.edit().putBoolean(KEY_CARD_STATUS, show).apply()
    }

    fun setSaveCardShowProgress(show: Boolean) {
        prefs.edit().putBoolean(KEY_CARD_PROGRESS, show).apply()
    }

    fun setInstantSubmit(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_INSTANT_SUBMIT, enabled).apply()
    }

    private fun roundOne(value: Float): Float =
        (value.coerceIn(0f, 10f) * 10f).roundToInt() / 10f

    fun saveKnowledgeProgress(mastered: Set<Int>, currentId: Int) {
        prefs.edit()
            .putStringSet(KEY_KNOWLEDGE_MASTERED, mastered.map { it.toString() }.toSet())
            .putInt(KEY_KNOWLEDGE_CURRENT, currentId)
            .apply()
    }

    fun clearKnowledgeProgress() {
        prefs.edit()
            .remove(KEY_KNOWLEDGE_MASTERED)
            .remove(KEY_KNOWLEDGE_CURRENT)
            .apply()
    }

    fun saveTermProgress(seen: Set<Int>, currentId: Int, rounds: Int) {
        prefs.edit()
            .putStringSet(KEY_TERM_SEEN, seen.map { it.toString() }.toSet())
            .putInt(KEY_TERM_CURRENT, currentId)
            .putInt(KEY_TERM_ROUNDS, rounds)
            .apply()
    }

    fun clearTermProgress() {
        prefs.edit()
            .remove(KEY_TERM_SEEN)
            .remove(KEY_TERM_CURRENT)
            .remove(KEY_TERM_ROUNDS)
            .apply()
    }

    private fun loadRecords(): Map<Int, QuestionRecord> {
        val raw = prefs.getString(KEY_RECORDS, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<Int, QuestionRecord>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val id = key.toIntOrNull() ?: continue
                val value = obj.optJSONArray(key) ?: continue
                val attempts = value.optInt(0, 0)
                val wrongs = value.optInt(1, 0)
                val last = value.optInt(2, -1)
                result[id] = QuestionRecord(
                    attempts = attempts,
                    wrongs = wrongs,
                    lastCorrect = when (last) {
                        1 -> true
                        0 -> false
                        else -> null
                    }
                )
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun saveRecords(records: Map<Int, QuestionRecord>) {
        val obj = JSONObject()
        for ((id, record) in records) {
            obj.put(
                id.toString(),
                JSONArray().put(record.attempts).put(record.wrongs).put(
                    when (record.lastCorrect) {
                        true -> 1
                        false -> 0
                        null -> -1
                    }
                )
            )
        }
        prefs.edit().putString(KEY_RECORDS, obj.toString()).apply()
    }

    private companion object {
        const val KEY_RECORDS = "question_records"
        const val KEY_AUTO_ENABLED = "auto_advance_enabled"
        const val KEY_AUTO_SECONDS = "auto_advance_seconds"
        const val KEY_UPDATE_MODE = "update_check_mode"
        const val KEY_BANK_UPDATE_MODE = "bank_update_mode"
        const val KEY_DOCK_PANEL_SHOWN = "dock_panel_shown"
        const val KEY_CARD_ACCURACY = "save_card_show_accuracy"
        const val KEY_CARD_TIME = "save_card_show_time"
        const val KEY_CARD_STATUS = "save_card_show_status"
        const val KEY_CARD_PROGRESS = "save_card_show_progress"
        const val KEY_INSTANT_SUBMIT = "instant_submit"
        const val KEY_KNOWLEDGE_MASTERED = "knowledge_mastered"
        const val KEY_KNOWLEDGE_CURRENT = "knowledge_current"
        const val KEY_TERM_SEEN = "term_seen"
        const val KEY_TERM_CURRENT = "term_current"
        const val KEY_TERM_ROUNDS = "term_rounds"
    }
}
