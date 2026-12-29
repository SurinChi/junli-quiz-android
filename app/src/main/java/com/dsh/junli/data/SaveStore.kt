package com.dsh.junli.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class SaveStore(context: Context) {

    private val prefs = context.getSharedPreferences("junli_saves_v1", Context.MODE_PRIVATE)

    fun loadQuizSaves(): List<QuizSave> {
        val raw = prefs.getString(KEY_QUIZ, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<QuizSave>()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val answersObj = item.optJSONObject("answers") ?: JSONObject()
                val answers = mutableMapOf<Int, Set<Int>>()
                val keys = answersObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val id = key.toIntOrNull() ?: continue
                    val arr = answersObj.optJSONArray(key) ?: continue
                    val chosen = mutableSetOf<Int>()
                    for (j in 0 until arr.length()) chosen.add(arr.getInt(j))
                    if (chosen.isNotEmpty()) answers[id] = chosen
                }
                val idsArray = item.optJSONArray("questionIds") ?: JSONArray()
                val questionIds = MutableList(idsArray.length()) { idsArray.getInt(it) }
                result.add(
                    QuizSave(
                        id = item.getString("id"),
                        mode = QuizMode.valueOf(item.getString("mode")),
                        createdAt = item.getLong("createdAt"),
                        updatedAt = item.optLong("updatedAt", item.getLong("createdAt")),
                        pinned = item.optBoolean("pinned", false),
                        timeSpentMillis = item.optLong("timeSpentMillis", 0L),
                        questionIds = questionIds,
                        answers = answers,
                        submittedIds = readIntSet(item.optJSONArray("submittedIds")),
                        index = item.optInt("index", 0),
                        deadlineEpochMs = if (item.has("deadlineEpochMs")) item.getLong("deadlineEpochMs") else null,
                        completed = item.optBoolean("completed", false),
                        autoSubmitted = item.optBoolean("autoSubmitted", false),
                        name = item.optString("name", "")
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun loadKnowledgeSaves(): List<KnowledgeSave> {
        val raw = prefs.getString(KEY_KNOWLEDGE, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<KnowledgeSave>()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                result.add(
                    KnowledgeSave(
                        id = item.getString("id"),
                        createdAt = item.getLong("createdAt"),
                        updatedAt = item.optLong("updatedAt", item.getLong("createdAt")),
                        pinned = item.optBoolean("pinned", false),
                        timeSpentMillis = item.optLong("timeSpentMillis", 0L),
                        masteredIds = readIntSet(item.optJSONArray("masteredIds")),
                        currentId = if (item.has("currentId")) item.getInt("currentId") else null,
                        name = item.optString("name", "")
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun loadTermSaves(): List<TermSave> {
        val raw = prefs.getString(KEY_TERM, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<TermSave>()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                result.add(
                    TermSave(
                        id = item.getString("id"),
                        createdAt = item.getLong("createdAt"),
                        updatedAt = item.optLong("updatedAt", item.getLong("createdAt")),
                        pinned = item.optBoolean("pinned", false),
                        timeSpentMillis = item.optLong("timeSpentMillis", 0L),
                        seenIds = readIntSet(item.optJSONArray("seenIds")),
                        currentId = if (item.has("currentId")) item.getInt("currentId") else null,
                        rounds = item.optInt("rounds", 0),
                        name = item.optString("name", "")
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveQuizSaves(saves: List<QuizSave>) {
        val array = JSONArray()
        for (save in saves) {
            val answers = JSONObject()
            save.answers.forEach { (id, chosen) ->
                answers.put(id.toString(), JSONArray(chosen.toList()))
            }
            array.put(
                JSONObject().apply {
                    put("id", save.id)
                    put("mode", save.mode.name)
                    put("createdAt", save.createdAt)
                    put("updatedAt", save.updatedAt)
                    put("pinned", save.pinned)
                    put("timeSpentMillis", save.timeSpentMillis)
                    put("questionIds", JSONArray(save.questionIds))
                    put("answers", answers)
                    put("submittedIds", JSONArray(save.submittedIds.toList()))
                    put("index", save.index)
                    save.deadlineEpochMs?.let { put("deadlineEpochMs", it) }
                    put("completed", save.completed)
                    put("autoSubmitted", save.autoSubmitted)
                    put("name", save.name)
                }
            )
        }
        prefs.edit().putString(KEY_QUIZ, array.toString()).apply()
    }

    fun saveKnowledgeSaves(saves: List<KnowledgeSave>) {
        val array = JSONArray()
        for (save in saves) {
            array.put(
                JSONObject().apply {
                    put("id", save.id)
                    put("createdAt", save.createdAt)
                    put("updatedAt", save.updatedAt)
                    put("pinned", save.pinned)
                    put("timeSpentMillis", save.timeSpentMillis)
                    put("masteredIds", JSONArray(save.masteredIds.toList()))
                    save.currentId?.let { put("currentId", it) }
                    put("name", save.name)
                }
            )
        }
        prefs.edit().putString(KEY_KNOWLEDGE, array.toString()).apply()
    }

    fun saveTermSaves(saves: List<TermSave>) {
        val array = JSONArray()
        for (save in saves) {
            array.put(
                JSONObject().apply {
                    put("id", save.id)
                    put("createdAt", save.createdAt)
                    put("updatedAt", save.updatedAt)
                    put("pinned", save.pinned)
                    put("timeSpentMillis", save.timeSpentMillis)
                    put("seenIds", JSONArray(save.seenIds.toList()))
                    save.currentId?.let { put("currentId", it) }
                    put("rounds", save.rounds)
                    put("name", save.name)
                }
            )
        }
        prefs.edit().putString(KEY_TERM, array.toString()).apply()
    }

    private fun readIntSet(array: JSONArray?): Set<Int> {
        if (array == null) return emptySet()
        val result = mutableSetOf<Int>()
        for (i in 0 until array.length()) result.add(array.getInt(i))
        return result
    }

    private companion object {
        const val KEY_QUIZ = "quiz_saves"
        const val KEY_KNOWLEDGE = "knowledge_saves"
        const val KEY_TERM = "term_saves"
    }
}
