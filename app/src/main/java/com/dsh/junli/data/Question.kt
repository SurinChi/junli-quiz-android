package com.dsh.junli.data

enum class QuestionType {
    SINGLE,
    MULTIPLE,
    JUDGE
}

data class Question(
    val id: Int,
    val chapter: String,
    val type: QuestionType,
    val stem: String,
    val options: List<String>,
    val answers: Set<Int>
)

data class QuestionRecord(
    val attempts: Int = 0,
    val wrongs: Int = 0,
    val lastCorrect: Boolean? = null
)

enum class QuizMode {
    SEQUENTIAL,
    RANDOM,
    WRONG,
    EXAM
}
