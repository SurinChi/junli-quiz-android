package com.dsh.junli.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.collections.immutable.persistentListOf
import com.dsh.junli.R
import com.dsh.junli.ProjectInfo
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiBrowserState
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState
import ui.feice.mochi.theme.MochiTheme
import com.dsh.junli.data.QuestionType
import com.dsh.junli.data.QuizMode
import com.dsh.junli.ui.components.Icon
import com.dsh.junli.ui.screens.KnowledgeListScreen
import com.dsh.junli.ui.screens.AnnouncementDialog
import com.dsh.junli.ui.screens.BankUpdateNoticeDialog
import com.dsh.junli.ui.screens.KnowledgeScreen
import com.dsh.junli.ui.screens.LicensesScreen
import com.dsh.junli.ui.screens.ModeSavesScreen
import com.dsh.junli.ui.screens.OnboardingScreen
import com.dsh.junli.ui.screens.PracticeScreen
import com.dsh.junli.ui.screens.QuizScreen
import com.dsh.junli.ui.screens.ResultScreen
import com.dsh.junli.ui.screens.ReviewScreen
import com.dsh.junli.ui.screens.SearchScreen
import com.dsh.junli.ui.screens.SettingsScreen
import com.dsh.junli.ui.screens.TermListScreen
import com.dsh.junli.ui.screens.TermScreen
import com.dsh.junli.ui.screens.UserAgreementScreen
import com.dsh.junli.ui.screens.UpdateDialogs

enum class MainTab { PRACTICE, KNOWLEDGE, TERM }

@Composable
fun QuizApp(viewModel: QuizViewModel = viewModel()) {
    val colors = MochiTheme.colorScheme
    if (viewModel.onboardingVisible) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 820.dp)
                    .fillMaxWidth()
            ) {
                OnboardingScreen(viewModel)
            }
        }
        return
    }
    LaunchedEffect(Unit) {
        viewModel.checkForUpdateOnStartup()
        viewModel.checkForBankUpdateOnStartup()
    }
    val browser = rememberMochiBrowserState(
        detents = persistentListOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
        initialDetent = MochiSheetDetent.Medium
    )
    LaunchedEffect(viewModel.browserUrl) {
        val url = viewModel.browserUrl ?: return@LaunchedEffect
        browser.open(url)
        viewModel.consumeBrowserRequest()
    }
    val rootTab = when (viewModel.screen) {
        Screen.PRACTICE -> MainTab.PRACTICE
        Screen.KNOWLEDGE -> MainTab.KNOWLEDGE
        Screen.TERM -> MainTab.TERM
        else -> null
    }

    var lastRootTab by remember { mutableStateOf(rootTab ?: MainTab.PRACTICE) }
    LaunchedEffect(rootTab) {
        if (rootTab != null) lastRootTab = rootTab
    }

    val tabs = remember {
        persistentListOf(
            MochiTabItem(label = "刷题", icon = Icons.Filled.Edit, selectedIcon = Icons.Filled.Edit),
            MochiTabItem(label = "速记", icon = Icons.Filled.Star, selectedIcon = Icons.Filled.Star),
            MochiTabItem(
                label = "名词",
                icon = Icons.AutoMirrored.Filled.List,
                selectedIcon = Icons.AutoMirrored.Filled.List
            )
        )
    }
    val tabState = rememberMochiTabScaffoldState(initialIndex = lastRootTab.ordinal)
    LaunchedEffect(rootTab) {
        if (rootTab != null && tabState.selectedIndex != rootTab.ordinal) {
            tabState.select(rootTab.ordinal)
        }
    }
    // 只显示图标；选中项的标签横向展开在图标侧边。标签栏使用主题原有的玻璃材质。
    val tabBehavior = remember {
        MochiTabBarDefaults.iconOnlyBehavior(selectedLabelOnly = true)
    }

    // 所有一级标签共用同一个 target（null），因此切换标签仍由 MochiTabScaffold 自己带动画；
    // 进入没有底部导航栏的二级页面时，用 iOS 风格的横向侧推。
    val secondaryTarget: Screen? = if (rootTab == null) viewModel.screen else null
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .then(
                if (secondaryTarget != null) {
                    Modifier.swipeBackToPrevious(
                        isExcluded = { point ->
                            viewModel.swipeBackExclusion?.contains(point) == true
                        }
                    ) { viewModel.navigateBack() }
                } else {
                    Modifier
                }
            )
            .mochiSheetBackdrop(browser.sheetState)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 1120.dp)
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            AnimatedContent(
                targetState = secondaryTarget,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val enteringDetail = targetState != null &&
                        (initialState == null || detailDepth(targetState) >= detailDepth(initialState))
                    if (enteringDetail) {
                        (slideInHorizontally { fullWidth -> fullWidth } + fadeIn()) togetherWith
                            (slideOutHorizontally { fullWidth -> -fullWidth / 3 } + fadeOut())
                    } else {
                        (slideInHorizontally { fullWidth -> -fullWidth / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { fullWidth -> fullWidth } + fadeOut())
                    }
                },
                label = "screenPush"
            ) { targetScreen ->
                val pageMaxWidth =
                    if (targetScreen == Screen.QUIZ || targetScreen == Screen.REVIEW) 1120.dp else 900.dp
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = pageMaxWidth)
                            .fillMaxWidth()
                    ) {
                        if (targetScreen == null) {
                            MochiTabScaffold(
                                items = tabs,
                                state = tabState,
                                behavior = tabBehavior,
                                collapseOnScroll = false,
                                onSelect = { index ->
                                    when (MainTab.entries[index]) {
                                        MainTab.PRACTICE -> viewModel.openPractice()
                                        MainTab.KNOWLEDGE -> viewModel.openKnowledge()
                                        MainTab.TERM -> viewModel.openTerm()
                                    }
                                }
                            ) { index ->
                                when (MainTab.entries[index]) {
                                    MainTab.PRACTICE -> PracticeScreen(viewModel)
                                    MainTab.KNOWLEDGE -> KnowledgeListScreen(viewModel)
                                    MainTab.TERM -> TermListScreen(viewModel)
                                }
                            }
                        } else {
                            when (targetScreen) {
                                Screen.MODE_SAVES -> ModeSavesScreen(viewModel)
                                Screen.QUIZ -> QuizScreen(viewModel)
                                Screen.RESULT -> ResultScreen(viewModel)
                                Screen.REVIEW -> ReviewScreen(viewModel)
                                Screen.KNOWLEDGE_RUN -> KnowledgeScreen(viewModel)
                                Screen.TERM_RUN -> TermScreen(viewModel)
                                Screen.SEARCH -> SearchScreen(viewModel)
                                Screen.LICENSES -> LicensesScreen(viewModel)
                                Screen.USER_AGREEMENT -> UserAgreementScreen(viewModel)
                                Screen.SETTINGS -> SettingsScreen(viewModel)
                                else -> PracticeScreen(viewModel)
                            }
                        }
                    }
                }
            }
        }

        MenuDrawer(
            open = viewModel.drawerOpen,
            onClose = { viewModel.closeDrawer() },
            onProfile = {
                viewModel.closeDrawer()
                viewModel.openBrowser(ProjectInfo.AUTHOR_URL)
            },
            onSettings = {
                viewModel.closeDrawer()
                viewModel.openSettings()
            },
            onFeedback = {
                viewModel.closeDrawer()
                viewModel.openBrowser(ProjectInfo.FEEDBACK_ISSUE_URL)
            },
            onBankUpdate = {
                viewModel.closeDrawer()
                viewModel.openBrowser(ProjectInfo.CONTENT_ISSUE_URL)
            },
            onLicenses = { viewModel.openLicenses() },
            onAgreement = { viewModel.openUserAgreement() },
            onProject = {
                viewModel.closeDrawer()
                viewModel.openBrowser(ProjectInfo.GITHUB_REPO_URL)
            }
        )
        UpdateDialogs(viewModel)
        AnnouncementDialog(viewModel)
        BankUpdateNoticeDialog(viewModel)
        MochiBrowserSheet(
            state = browser,
            onDismiss = {}
        )
    }
}

@Composable
private fun MenuDrawer(
    open: Boolean,
    onClose: () -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
    onFeedback: () -> Unit,
    onBankUpdate: () -> Unit,
    onLicenses: () -> Unit,
    onAgreement: () -> Unit,
    onProject: () -> Unit
) {
    BackHandler(enabled = open) { onClose() }
    val colors = MochiTheme.colorScheme

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClose
                    )
            )
        }

        AnimatedVisibility(
            visible = open,
            enter = slideInHorizontally { width -> width } + fadeIn(),
            exit = slideOutHorizontally { width -> width } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.84f)
                    .widthIn(max = 360.dp)
                    .clip(RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp))
                    .background(colors.surfaceContainerLowest)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = 22.dp, bottom = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    MochiListSection {
                        MochiListRow(
                            title = "设置",
                            leading = { Icon(Icons.Filled.Settings, contentDescription = null, tint = colors.primary) },
                            chevron = true,
                            onClick = onSettings
                        )
                        MochiListRow(
                            title = "题库勘误/新增",
                            leading = { Icon(Icons.Filled.Refresh, contentDescription = null, tint = colors.primary) },
                            chevron = true,
                            onClick = onBankUpdate
                        )
                        MochiListRow(
                            title = "反馈",
                            leading = { Icon(Icons.Filled.MailOutline, contentDescription = null, tint = colors.primary) },
                            chevron = true,
                            onClick = onFeedback
                        )
                        MochiListRow(
                            title = "开源软件许可",
                            leading = { Icon(Icons.Filled.Info, contentDescription = null, tint = colors.primary) },
                            chevron = true,
                            onClick = onLicenses
                        )
                        MochiListRow(
                            title = "用户协议",
                            leading = { Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.primary) },
                            chevron = true,
                            onClick = onAgreement
                        )
                        MochiListRow(
                            title = "项目地址",
                            leading = { Icon(Icons.Filled.Share, contentDescription = null, tint = colors.primary) },
                            chevron = true,
                            onClick = onProject
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                DrawerAuthorsBox(onProfile = onProfile)
            }
        }
    }
}

@Composable
private fun DrawerAuthorsBox(onProfile: () -> Unit) {
    val colors = MochiTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DrawerAuthorItem(
            role = "作者",
            name = "SurinChi",
            avatarRes = R.drawable.author,
            onClick = onProfile,
            modifier = Modifier.weight(1f)
        )
        DrawerAuthorItem(
            role = "贡献者",
            name = "春离安然～",
            avatarRes = R.drawable.chunli,
            onClick = { },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun DrawerAuthorItem(
    role: String,
    name: String,
    avatarRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = role,
            style = styles.footnote,
            color = colors.primary
        )
        Spacer(Modifier.height(5.dp))
        Image(
            painter = painterResource(avatarRes),
            contentDescription = null,
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = name,
            style = styles.footnote,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 二级页越深，侧推方向越“向前”；返回时反向侧推。一级标签页的深度为 0。 */
private fun detailDepth(screen: Screen?): Int = when (screen) {
    null -> 0
    Screen.MODE_SAVES -> 1
    Screen.QUIZ -> 2
    Screen.RESULT -> 2
    Screen.REVIEW -> 3
    Screen.KNOWLEDGE_RUN -> 1
    Screen.TERM_RUN -> 1
    Screen.SEARCH -> 1
    Screen.LICENSES -> 1
    Screen.USER_AGREEMENT -> 1
    Screen.SETTINGS -> 1
    else -> 0
}

fun QuizMode.title(): String = when (this) {
    QuizMode.SEQUENTIAL -> "顺序练习"
    QuizMode.RANDOM -> "随机练习"
    QuizMode.WRONG -> "错题本"
    QuizMode.EXAM -> "模拟考试"
}

fun QuizMode.subtitle(): String = when (this) {
    QuizMode.SEQUENTIAL -> "按顺序逐题"
    QuizMode.RANDOM -> "随机 20 题"
    QuizMode.WRONG -> "历史错题"
    QuizMode.EXAM -> "100 题 · 30 分钟"
}

fun QuestionType.label(): String = when (this) {
    QuestionType.SINGLE -> "单选"
    QuestionType.MULTIPLE -> "多选"
    QuestionType.JUDGE -> "判断"
}

fun formatRemaining(millis: Long): String {
    val seconds = (millis / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(seconds / 60L, seconds % 60L)
}
