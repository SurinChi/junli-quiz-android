package com.dsh.junli.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dsh.junli.BuildConfig
import com.dsh.junli.data.BackupFormatException
import com.dsh.junli.data.BackupImportMode
import com.dsh.junli.data.BankUpdateMode
import com.dsh.junli.data.JunliBackupCodec
import com.dsh.junli.data.JunliBackupData
import com.dsh.junli.data.UpdateCheckMode
import com.dsh.junli.ui.QuizViewModel
import com.dsh.junli.ui.UpdateState
import com.dsh.junli.ui.components.Icon
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiConfirmationDialog
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSectionHeader
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme
import kotlin.math.roundToInt
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ClearAction {
    ANSWERS,
    QUIZ_SAVES,
    KNOWLEDGE_SAVES,
    TERM_SAVES
}

private data class PendingImport(val raw: String, val data: JunliBackupData)

@Composable
fun SettingsScreen(viewModel: QuizViewModel) {
    val colors = MochiTheme.colorScheme
    val context = LocalContext.current
    var pending by remember { mutableStateOf<ClearAction?>(null) }
    var dialogVisible by remember { mutableStateOf(false) }
    var secondsDialogVisible by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<PendingImport?>(null) }
    var resultDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    val scrollState = rememberScrollState()
    BackHandler { viewModel.closeSettings() }
    DisposableEffect(Unit) {
        onDispose { viewModel.swipeBackExclusion = null }
    }

    fun askToClear(action: ClearAction) {
        pending = action
        dialogVisible = true
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                val json = viewModel.buildBackupJson()
                val stream = context.contentResolver.openOutputStream(uri)
                if (stream == null) {
                    resultDialog = "导出失败" to "无法写入所选文件。"
                } else {
                    stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    resultDialog = "导出成功" to "已导出到所选文件。可在网页版或另一台 Android 设备的设置中导入。"
                }
            } catch (e: Exception) {
                resultDialog = "导出失败" to (e.message ?: "无法写入所选文件。")
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                if (text.isNullOrBlank()) {
                    resultDialog = "导入失败" to "所选文件是空的。"
                } else {
                    pendingImport = PendingImport(text, JunliBackupCodec.decode(text))
                }
            } catch (e: BackupFormatException) {
                resultDialog = "导入失败" to (e.message ?: "备份文件无效。")
            } catch (_: Exception) {
                resultDialog = "导入失败" to "无法读取所选文件。"
            }
        }
    }

    MochiCompactTitleScaffold(
        title = "设置",
        scrollState = scrollState,
        modifier = Modifier.mochiVelocityBlur(scrollState),
        navigationIcon = { MochiBackButton(onClick = { viewModel.closeSettings() }) }
    ) {
        MochiListSection(header = "答题设置") {
            MochiListRow(
                title = "答对后自动下一题",
                trailing = {
                    MochiSwitch(
                        checked = viewModel.autoAdvanceEnabled,
                        onCheckedChange = { viewModel.updateAutoAdvanceEnabled(it) }
                    )
                }
            )
            if (viewModel.autoAdvanceEnabled) {
                MochiListSliderRow(
                    value = viewModel.autoAdvanceSeconds,
                    onValueChange = { viewModel.updateAutoAdvanceSeconds(it) },
                    valueRange = 0f..10f,
                    steps = 0,
                    title = "停留时间",
                    valueText = "${secondsText(viewModel.autoAdvanceSeconds)} 秒",
                    modifier = Modifier.onGloballyPositioned { coordinates ->
                        viewModel.swipeBackExclusion = coordinates.boundsInRoot()
                    }
                )
                MochiListRow(
                    title = "精确输入",
                    value = "0–10 秒",
                    chevron = true,
                    onClick = { secondsDialogVisible = true }
                )
            }
            MochiListRow(
                title = "取消二次确认",
                subtitle = "开启后选中答案即提交",
                trailing = {
                    MochiSwitch(
                        checked = viewModel.instantSubmit,
                        onCheckedChange = { viewModel.updateInstantSubmit(it) }
                    )
                }
            )
        }

        MochiListSection(header = "存档卡片") {
            MochiListRow(
                title = "正确率",
                trailing = {
                    MochiSwitch(
                        checked = viewModel.saveCardShowAccuracy,
                        onCheckedChange = { viewModel.updateSaveCardShowAccuracy(it) }
                    )
                }
            )
            MochiListRow(
                title = "用时",
                trailing = {
                    MochiSwitch(
                        checked = viewModel.saveCardShowTime,
                        onCheckedChange = { viewModel.updateSaveCardShowTime(it) }
                    )
                }
            )
            MochiListRow(
                title = "状态",
                trailing = {
                    MochiSwitch(
                        checked = viewModel.saveCardShowStatus,
                        onCheckedChange = { viewModel.updateSaveCardShowStatus(it) }
                    )
                }
            )
            MochiListRow(
                title = "进度条",
                trailing = {
                    MochiSwitch(
                        checked = viewModel.saveCardShowProgress,
                        onCheckedChange = { viewModel.updateSaveCardShowProgress(it) }
                    )
                }
            )
        }

        MochiListSection(
            header = "答题记录",
            footer = "已记录 ${viewModel.questionRecords.size} 题 · 做错 ${viewModel.totalWrongs} 次"
        ) {
            MochiListRow(
                title = "清除答题记录",
                destructive = true,
                onClick = { askToClear(ClearAction.ANSWERS) }
            )
        }

        MochiListSection(header = "存档", footer = "清除后无法恢复。") {
            MochiListRow(
                title = "删除全部刷题存档",
                value = "${viewModel.quizSaves.size} 个",
                destructive = true,
                enabled = viewModel.quizSaves.isNotEmpty(),
                onClick = { askToClear(ClearAction.QUIZ_SAVES) }
            )
            MochiListRow(
                title = "删除全部知识点存档",
                value = "${viewModel.knowledgeSaves.size} 个",
                destructive = true,
                enabled = viewModel.knowledgeSaves.isNotEmpty(),
                onClick = { askToClear(ClearAction.KNOWLEDGE_SAVES) }
            )
            MochiListRow(
                title = "删除全部名词解释存档",
                value = "${viewModel.termSaves.size} 个",
                destructive = true,
                enabled = viewModel.termSaves.isNotEmpty(),
                onClick = { askToClear(ClearAction.TERM_SAVES) }
            )
        }

        MochiListSection(
            header = "数据迁移",
            footer = "可在 Android 与网页版之间互通。覆盖会替换本机全部数据；融合会合并记录与存档。"
        ) {
            MochiListRow(
                title = "导出数据",
                value = "JSON 备份",
                chevron = true,
                onClick = {
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                    exportLauncher.launch("junli-quiz-backup-$stamp.json")
                }
            )
            MochiListRow(
                title = "导入数据",
                value = "覆盖 / 融合",
                chevron = true,
                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
            )
        }

        val pendingBackup = pendingImport
        if (pendingBackup != null) {
            val totalSaves = pendingBackup.data.quizSaves.size +
                pendingBackup.data.knowledgeSaves.size +
                pendingBackup.data.termSaves.size
            MochiDialog(
                visible = true,
                onDismissRequest = { pendingImport = null },
                title = "导入数据",
                message = "备份包含 ${pendingBackup.data.questionRecords.size} 道题的答题记录、$totalSaves 个存档。\n请选择导入方式：",
                actions = persistentListOf(
                    MochiDialogAction(
                        label = "取消",
                        role = MochiDialogActionRole.Cancel,
                        onClick = { pendingImport = null }
                    )
                ),
                content = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "覆盖导入：替换本机全部数据和设置。",
                            style = MochiTheme.textStyles.footnote,
                            color = colors.onSurfaceVariant
                        )
                        MochiButton(
                            onClick = {
                                val result = viewModel.importBackupJson(pendingBackup.raw, BackupImportMode.OVERWRITE)
                                pendingImport = null
                                resultDialog = if (result.success) "导入成功" to result.message else "导入失败" to result.message
                            },
                            style = MochiButtonStyle.Glass,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("覆盖导入")
                        }
                        Text(
                            text = "融合导入：累加答题记录；同一 ID 的存档保留较新的一份；保留本机设置。",
                            style = MochiTheme.textStyles.footnote,
                            color = colors.onSurfaceVariant
                        )
                        MochiButton(
                            onClick = {
                                val result = viewModel.importBackupJson(pendingBackup.raw, BackupImportMode.MERGE)
                                pendingImport = null
                                resultDialog = if (result.success) "导入成功" to result.message else "导入失败" to result.message
                            },
                            style = MochiButtonStyle.ProminentGlass,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("融合导入")
                        }
                    }
                }
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            MochiListSectionHeader("更新", color = colors.onSurfaceVariant)
            MochiListCard(showDividers = false) {
            val state = viewModel.updateState
            MochiListRow(
                title = "当前版本",
                value = BuildConfig.VERSION_NAME
            )
            MochiListRow(
                title = "检查更新",
                value = when (state) {
                    is UpdateState.Checking -> "正在检查…"
                    is UpdateState.Downloading -> "${(state.progress * 100).toInt()}%"
                    is UpdateState.Available -> "发现 ${state.info.versionName}"
                    is UpdateState.InstallReady -> "待安装"
                    is UpdateState.UpToDate -> "已是最新"
                    else -> null
                },
                loading = state is UpdateState.Checking,
                enabled = state is UpdateState.Idle,
                chevron = true,
                onClick = { viewModel.checkForUpdate() }
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            ) {
                Text(
                    text = "更新提醒",
                    style = MochiTheme.textStyles.body,
                    color = colors.onSurface
                )
                MochiSegmentedControl(
                    selectedIndex = viewModel.updateCheckMode.ordinal,
                    onSelect = { viewModel.updateUpdateCheckMode(UpdateCheckMode.entries[it]) },
                    items = persistentListOf("启动时", "永不"),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }
            }
        }

        MochiListSection(
            header = "题库",
            footer = "静默更新会在启动时后台检查 Gitee，下载完成后在下次启动替换题库并弹出公告；原有答题记录和存档会保留。永不更新则不会检查和下载。"
        ) {
            MochiListRow(title = "题库版本", value = viewModel.bankVersion)
            MochiListRow(title = "题库题目数量", value = "${viewModel.totalQuestions} 题")
            viewModel.bankPendingVersion?.let { pending ->
                MochiListRow(title = "待生效题库", value = "v$pending（下次启动）")
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            ) {
                Text(
                    text = "题库更新",
                    style = MochiTheme.textStyles.body,
                    color = colors.onSurface
                )
                MochiSegmentedControl(
                    selectedIndex = viewModel.bankUpdateMode.ordinal,
                    onSelect = { viewModel.updateBankUpdateMode(BankUpdateMode.entries[it]) },
                    items = persistentListOf("静默更新", "永不更新"),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }
        }

    }

    val action = pending
    if (action != null) {
        val (title, message) = when (action) {
            ClearAction.ANSWERS -> "清除答题记录？" to "会清除每道题的做过次数、做错次数、最近对错和错题本。各存档的进度不会被删除。"
            ClearAction.QUIZ_SAVES -> "删除全部刷题存档？" to "所有顺序练习、随机练习、错题本和模拟考试存档都会被删除，无法恢复。"
            ClearAction.KNOWLEDGE_SAVES -> "删除全部知识点存档？" to "所有知识点速记存档都会被删除，无法恢复。"
            ClearAction.TERM_SAVES -> "删除全部名词解释存档？" to "所有名词解释存档都会被删除，无法恢复。"
        }
        MochiConfirmationDialog(
            visible = dialogVisible,
            onDismissRequest = { dialogVisible = false },
            title = title,
            message = message,
            actions = persistentListOf(
                MochiDialogAction(
                    label = "删除",
                    role = MochiDialogActionRole.Destructive,
                    onClick = {
                        when (action) {
                            ClearAction.ANSWERS -> viewModel.clearAnswerRecords()
                            ClearAction.QUIZ_SAVES -> viewModel.clearAllQuizSaves()
                            ClearAction.KNOWLEDGE_SAVES -> viewModel.clearAllKnowledgeSaves()
                            ClearAction.TERM_SAVES -> viewModel.clearAllTermSaves()
                        }
                    }
                ),
                MochiDialogAction(label = "取消", role = MochiDialogActionRole.Cancel)
            )
        )
    }

    if (secondsDialogVisible) {
        AutoAdvanceSecondsDialog(
            initial = viewModel.autoAdvanceSeconds,
            onDismiss = { secondsDialogVisible = false },
            onConfirm = {
                viewModel.updateAutoAdvanceSeconds(it)
                secondsDialogVisible = false
            }
        )
    }

    resultDialog?.let { (title, message) ->
        MochiDialog(
            visible = true,
            onDismissRequest = { resultDialog = null },
            title = title,
            message = message,
            actions = persistentListOf(
                MochiDialogAction(
                    label = "好的",
                    role = MochiDialogActionRole.Cancel,
                    onClick = { resultDialog = null }
                )
            )
        )
    }
}

private fun secondsText(value: Float): String = String.format(Locale.US, "%.1f", value)

@Composable
private fun AutoAdvanceSecondsDialog(
    initial: Float,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit
) {
    var text by remember(initial) { mutableStateOf(secondsText(initial)) }
    val parsed = text.trim().toFloatOrNull()
    val valid = parsed != null && parsed in 0f..10f
    MochiDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = "停留时间（秒）",
        message = "输入 0 到 10，可带一位小数。",
        actions = persistentListOf(
            MochiDialogAction(label = "取消", role = MochiDialogActionRole.Cancel),
            MochiDialogAction(
                label = "保存",
                role = MochiDialogActionRole.Primary,
                enabled = valid,
                onClick = { if (parsed != null) onConfirm(parsed) }
            )
        ),
        content = {
            MochiTextField(
                value = text,
                onValueChange = { raw ->
                    if (raw.length <= 4 && raw.all { it.isDigit() || it == '.' } && raw.count { it == '.' } <= 1) {
                        text = raw
                    }
                },
                placeholder = "0–10",
                singleLine = true,
                error = if (!valid) "请输入 0 到 10 之间的数字" else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                clearButton = true
            )
        }
    )
}

@Composable
fun UpdateDialogs(viewModel: QuizViewModel) {
    val state = viewModel.updateState
    when (state) {
        is UpdateState.UpToDate -> MochiDialog(
            visible = true,
            onDismissRequest = { viewModel.dismissUpdateState() },
            title = "已是最新版本",
            message = "当前版本 ${BuildConfig.VERSION_NAME} 已经是最新版本。",
            actions = persistentListOf(
                MochiDialogAction(label = "好的", role = MochiDialogActionRole.Cancel)
            )
        )
        is UpdateState.Available -> MochiDialog(
            visible = true,
            onDismissRequest = { viewModel.dismissUpdateState() },
            title = "发现新版本 ${state.info.versionName}",
            message = state.info.notes.ifBlank { "点击“下载并更新”获取新版本。" },
            actions = persistentListOf(
                MochiDialogAction(label = "稍后", role = MochiDialogActionRole.Cancel),
                MochiDialogAction(
                    label = "下载并更新",
                    role = MochiDialogActionRole.Primary,
                    onClick = { viewModel.downloadUpdate() }
                )
            )
        )
        is UpdateState.Downloading -> MochiDialog(
            visible = true,
            onDismissRequest = {},
            title = "正在下载更新 ${state.info.versionName}",
            actions = persistentListOf<MochiDialogAction>(),
            content = {
                MochiProgressBar(
                    progress = state.progress,
                    modifier = Modifier.fillMaxWidth(),
                    height = 8.dp
                )
                Text(
                    text = "已下载 ${(state.progress * 100).toInt()}%",
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        )
        is UpdateState.InstallReady -> MochiDialog(
            visible = true,
            onDismissRequest = { viewModel.dismissUpdateState() },
            title = "更新已下载",
            message = "版本 ${state.info.versionName} 已下载完成。点击“安装”完成更新；如果系统提示需要允许安装未知应用，请授权后再回到这里点一次“安装”。",
            actions = persistentListOf(
                MochiDialogAction(label = "稍后", role = MochiDialogActionRole.Cancel),
                MochiDialogAction(
                    label = "安装",
                    role = MochiDialogActionRole.Primary,
                    onClick = { viewModel.installUpdate() }
                )
            )
        )
        is UpdateState.Error -> MochiDialog(
            visible = true,
            onDismissRequest = { viewModel.dismissUpdateState() },
            title = "检查更新失败",
            message = state.message,
            actions = persistentListOf(
                MochiDialogAction(label = "知道了", role = MochiDialogActionRole.Cancel)
            )
        )
        else -> Unit
    }
}
