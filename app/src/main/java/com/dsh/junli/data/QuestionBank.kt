package com.dsh.junli.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object QuestionBank {

    fun load(context: Context): List<Question> {
        return parseQuestions(BankRepository.readText(context, "questions.json"))
    }

    fun parseQuestions(json: String): List<Question> {
        val array = JSONArray(json)
        val result = mutableListOf<Question>()

        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optInt("id", i + 1)
            val chapter = item.optString("chapter").trim()
            val stem = item.optString("stem").trim()
            val type = when (item.optString("type")) {
                "multiple" -> QuestionType.MULTIPLE
                "judge" -> QuestionType.JUDGE
                else -> QuestionType.SINGLE
            }
            val optionsArray = item.optJSONArray("options") ?: continue
            val options = mutableListOf<String>()
            for (j in 0 until optionsArray.length()) {
                val option = optionsArray.optString(j).trim()
                if (option.isNotEmpty()) options.add(option)
            }
            val answersArray = item.optJSONArray("answers") ?: continue
            val answers = mutableSetOf<Int>()
            for (j in 0 until answersArray.length()) answers.add(answersArray.optInt(j, -1))

            if (stem.isEmpty() || options.size < 2 || answers.isEmpty()) continue
            if (answers.any { it !in options.indices }) continue

            result.add(
                Question(
                    id = id,
                    chapter = chapter,
                    type = type,
                    stem = stem,
                    options = options,
                    answers = answers
                )
            )
        }
        return result
    }

    fun loadKnowledge(context: Context): List<KnowledgePoint> {
        return parseKnowledge(BankRepository.readText(context, "knowledge.json"))
    }

    fun parseKnowledge(json: String): List<KnowledgePoint> {
        val array = JSONArray(json)
        val result = mutableListOf<KnowledgePoint>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val content = item.optString("content").trim()
            if (content.isEmpty()) continue
            result.add(
                KnowledgePoint(
                    id = item.optInt("id", i + 1),
                    chapter = item.optString("chapter").trim(),
                    index = item.optInt("index", i + 1),
                    content = content
                )
            )
        }
        return result
    }

    fun loadTerms(context: Context): List<Term> {
        return parseTerms(BankRepository.readText(context, "terms.json"))
    }

    fun parseTerms(json: String): List<Term> {
        val array = JSONArray(json)
        val result = mutableListOf<Term>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val term = item.optString("term").trim()
            val definition = item.optString("definition").trim()
            if (term.isEmpty() || definition.isEmpty()) continue
            result.add(Term(item.optInt("id", i + 1), term, definition))
        }
        return result
    }

}
