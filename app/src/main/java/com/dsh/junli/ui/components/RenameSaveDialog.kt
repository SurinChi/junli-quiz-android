package com.dsh.junli.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiTextField

@Composable
fun RenameSaveDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initialName) { mutableStateOf(initialName) }
    MochiDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = "重命名存档",
        actions = persistentListOf(
            MochiDialogAction(label = "取消", role = MochiDialogActionRole.Cancel),
            MochiDialogAction(
                label = "保存",
                role = MochiDialogActionRole.Primary,
                onClick = { onConfirm(text) }
            )
        ),
        content = {
            MochiTextField(
                value = text,
                onValueChange = { text = it.take(24) },
                placeholder = "存档名称",
                supportingText = "留空则使用创建时间作为名称",
                singleLine = true,
                maxLength = 24,
                clearButton = true
            )
        }
    )
}
