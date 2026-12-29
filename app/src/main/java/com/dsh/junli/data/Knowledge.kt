package com.dsh.junli.data

data class KnowledgePoint(
    val id: Int,
    val chapter: String,
    val index: Int,
    val content: String
)

data class Term(
    val id: Int,
    val term: String,
    val definition: String
)
