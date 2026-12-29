package com.dsh.junli.data

data class QuizSave(
    val id: String,
    val mode: QuizMode,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean,
    val timeSpentMillis: Long,
    val questionIds: List<Int>,
    val answers: Map<Int, Set<Int>>,
    val submittedIds: Set<Int>,
    val index: Int,
    val deadlineEpochMs: Long? = null,
    val completed: Boolean = false,
    val autoSubmitted: Boolean = false,
    /** 用户自定义的存档名；空字符串表示使用创建时间作为默认名称。 */
    val name: String = ""
)

data class KnowledgeSave(
    val id: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean,
    val timeSpentMillis: Long,
    val masteredIds: Set<Int>,
    val currentId: Int?,
    val name: String = ""
)

data class TermSave(
    val id: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean,
    val timeSpentMillis: Long,
    val seenIds: Set<Int>,
    val currentId: Int?,
    val rounds: Int,
    val name: String = ""
)

enum class SaveKind {
    QUIZ,
    KNOWLEDGE,
    TERM
}
