package com.dsh.junli.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SavedSession(
    val mode: QuizMode,
    val questionIds: List<Int>,
    val answers: Map<Int, Set<Int>>,
    val submittedIds: Set<Int>,
    val index: Int,
    val deadlineEpochMs: Long? = null
)

class SessionStore(context: Context) {

    private val prefs = context.getSharedPreferences("junli_session_v2", Context.MODE_PRIVATE)

    fun load(): SavedSession? {
        val raw = prefs.getString(KEY_SESSION, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            val mode = QuizMode.valueOf(obj.getString("mode"))

            val idsArray = obj.getJSONArray("questionIds")
            val questionIds = MutableList(idsArray.length()) { idsArray.getInt(it) }

            val answersObj = obj.optJSONObject("answers") ?: JSONObject()
            val answers = mutableMapOf<Int, Set<Int>>()
            val answerKeys = answersObj.keys()
            while (answerKeys.hasNext()) {
                val key = answerKeys.next()
                val id = key.toIntOrNull() ?: continue
                val arr = answersObj.optJSONArray(key) ?: continue
                val chosen = mutableSetOf<Int>()
                for (i in 0 until arr.length()) chosen.add(arr.getInt(i))
                if (chosen.isNotEmpty()) answers[id] = chosen
            }

            val submittedArray = obj.optJSONArray("submittedIds") ?: JSONArray()
            val submittedIds = mutableSetOf<Int>()
            for (i in 0 until submittedArray.length()) submittedIds.add(submittedArray.getInt(i))

            val deadline = if (obj.has("deadlineEpochMs")) obj.getLong("deadlineEpochMs") else null
            SavedSession(
                mode = mode,
                questionIds = questionIds,
                answers = answers,
                submittedIds = submittedIds,
                index = obj.optInt("index", 0),
                deadlineEpochMs = deadline
            )
        } catch (_: Exception) {
            null
        }
    }

    fun save(session: SavedSession) {
        val obj = JSONObject()
        obj.put("mode", session.mode.name)
        obj.put("questionIds", JSONArray(session.questionIds))
        obj.put("answers", JSONObject().apply {
            session.answers.forEach { (id, chosen) -> put(id.toString(), JSONArray(chosen.toList())) }
        })
        obj.put("submittedIds", JSONArray(session.submittedIds.toList()))
        obj.put("index", session.index)
        session.deadlineEpochMs?.let { obj.put("deadlineEpochMs", it) }
        prefs.edit().putString(KEY_SESSION, obj.toString()).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_SESSION).apply()
    }

    private companion object {
        const val KEY_SESSION = "active_session"
    }
}
