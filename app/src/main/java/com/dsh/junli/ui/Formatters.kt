package com.dsh.junli.ui

import com.dsh.junli.data.KnowledgeSave
import com.dsh.junli.data.QuizSave
import com.dsh.junli.data.TermSave
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatSaveTime(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(timestamp))

fun formatDuration(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0 -> "${hours}小时${minutes}分"
        minutes > 0 -> "${minutes}分${seconds}秒"
        else -> "${seconds}秒"
    }
}

fun QuizSave.displayName(): String = name.ifBlank { formatSaveTime(createdAt) }

fun KnowledgeSave.displayName(): String = name.ifBlank { formatSaveTime(createdAt) }

fun TermSave.displayName(): String = name.ifBlank { formatSaveTime(createdAt) }
