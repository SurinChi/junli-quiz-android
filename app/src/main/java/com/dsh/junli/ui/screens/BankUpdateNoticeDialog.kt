package com.dsh.junli.ui.screens

import androidx.compose.runtime.Composable
import com.dsh.junli.ui.QuizViewModel
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole

/** 新题库已在本次启动生效时弹出；App 的「重要更新」公告优先，关闭后再展示题库公告。 */
@Composable
fun BankUpdateNoticeDialog(viewModel: QuizViewModel) {
    if (!viewModel.bankNoticeVisible || viewModel.announcementVisible) return
    val message = buildString {
        append("题库已更新到 ${viewModel.bankNoticeVersion}。")
        if (viewModel.bankNoticeNotes.isNotBlank()) {
            append("\n\n")
            append(viewModel.bankNoticeNotes)
        }
        append("\n\n你的答题记录和存档均已保留。")
    }
    MochiDialog(
        visible = true,
        onDismissRequest = { viewModel.dismissBankNotice() },
        title = "题库已更新",
        message = message,
        actions = persistentListOf(
            MochiDialogAction(
                label = "知道了",
                role = MochiDialogActionRole.Primary,
                onClick = { viewModel.dismissBankNotice() }
            )
        )
    )
}
