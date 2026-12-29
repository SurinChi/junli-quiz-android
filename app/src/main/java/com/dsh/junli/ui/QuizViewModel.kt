package com.dsh.junli.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dsh.junli.BuildConfig
import com.dsh.junli.data.KnowledgePoint
import com.dsh.junli.data.KnowledgeSave
import com.dsh.junli.data.BackupImportMode
import com.dsh.junli.data.BackupImportResult
import com.dsh.junli.data.BackupSettings
import com.dsh.junli.data.JunliBackupCodec
import com.dsh.junli.data.BackupFormatException
import com.dsh.junli.data.JunliBackupData
import com.dsh.junli.data.BankRepository
import com.dsh.junli.data.BankUpdateMode
import com.dsh.junli.data.ProgressStore
import com.dsh.junli.data.Question
import com.dsh.junli.data.QuestionBank
import com.dsh.junli.data.QuestionRecord
import com.dsh.junli.data.QuestionType
import com.dsh.junli.data.QuizMode
import com.dsh.junli.data.QuizSave
import com.dsh.junli.data.SaveKind
import com.dsh.junli.data.SaveStore
import com.dsh.junli.data.SessionStore
import com.dsh.junli.data.Term
import com.dsh.junli.data.TermSave
import com.dsh.junli.data.UpdateChecker
import com.dsh.junli.data.UpdateCheckMode
import com.dsh.junli.data.UpdateInfo
import com.dsh.junli.data.UpdateLookup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.roundToInt

private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

enum class Screen {
    PRACTICE,
    MODE_SAVES,
    QUIZ,
    RESULT,
    REVIEW,
    KNOWLEDGE,
    KNOWLEDGE_RUN,
    TERM,
    TERM_RUN,
    SETTINGS,
    SEARCH,
    LICENSES,
    USER_AGREEMENT
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
    data class InstallReady(val info: UpdateInfo) : UpdateState
    data class Error(val message: String) : UpdateState
}

class QuizViewModel(application: Application) : AndroidViewModel(application) {

    private val bank = QuestionBank.load(application)
    private val knowledgePoints = QuestionBank.loadKnowledge(application)
    private val terms = QuestionBank.loadTerms(application)
    private val bankById = bank.associateBy { it.id }
    private val knowledgeIds = knowledgePoints.map { it.id }.toSet()
    private val termIds = terms.map { it.id }.toSet()

    private val store = ProgressStore(application)
    private val saveStore = SaveStore(application)
    private val onboardingPrefs = application.getSharedPreferences("junli_onboarding_v1", Context.MODE_PRIVATE)
    private val announcementPrefs = application.getSharedPreferences("junli_announcement_v1", Context.MODE_PRIVATE)
    private val pendingBankNotice = BankRepository.pendingNotice(application)

    val totalQuestions: Int = bank.size
    val totalKnowledge: Int = knowledgePoints.size
    val totalTerms: Int = terms.size
    val bankVersion: String = BankRepository.currentManifest(application).version

    var screen by mutableStateOf(Screen.PRACTICE)
        private set

    var selectedMode by mutableStateOf<QuizMode?>(null)
        private set

    var quizSaves by mutableStateOf<List<QuizSave>>(emptyList())
        private set

    var knowledgeSaves by mutableStateOf<List<KnowledgeSave>>(emptyList())
        private set

    var termSaves by mutableStateOf<List<TermSave>>(emptyList())
        private set

    var mode by mutableStateOf<QuizMode?>(null)
        private set

    var questions by mutableStateOf<List<Question>>(emptyList())
        private set

    var answers by mutableStateOf<Map<Int, Set<Int>>>(emptyMap())
        private set

    var submittedIds by mutableStateOf<Set<Int>>(emptySet())
        private set

    var index by mutableStateOf(0)
        private set

    var correctCount by mutableStateOf(0)
        private set

    var resultTotal by mutableStateOf(0)
        private set

    var autoSubmitted by mutableStateOf(false)
        private set

    /** 分析/结果页对应的存档；用于只读回顾与从结果页重试。 */
    var resultSaveId by mutableStateOf<String?>(null)
        private set

    /** 只读回顾页当前题号（独立于答题页 index）。 */
    var reviewIndex by mutableStateOf(0)
        private set

    var questionRecords by mutableStateOf<Map<Int, QuestionRecord>>(emptyMap())
        private set

    var autoAdvanceEnabled by mutableStateOf(store.autoAdvanceEnabled)
        private set

    var autoAdvanceSeconds by mutableStateOf(store.autoAdvanceSeconds)
        private set

    var autoAdvanceRemaining by mutableStateOf(0)
        private set

    var updateState by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    var updateCheckMode by mutableStateOf(store.updateCheckMode)
        private set

    /** 设置页停留时间滑杆在根布局里的区域；右滑返回会避开这里。 */
    var swipeBackExclusion: Rect? = null

    var saveCardShowAccuracy by mutableStateOf(store.saveCardShowAccuracy)
        private set

    var saveCardShowTime by mutableStateOf(store.saveCardShowTime)
        private set

    var saveCardShowStatus by mutableStateOf(store.saveCardShowStatus)
        private set

    var saveCardShowProgress by mutableStateOf(store.saveCardShowProgress)
        private set

    var instantSubmit by mutableStateOf(store.instantSubmit)
        private set

    var bankUpdateMode by mutableStateOf(store.bankUpdateMode)
        private set

    var dockPanelShown by mutableStateOf(store.dockPanelShown)
        private set

    /** 已下载等待下次启动生效的题库版本（供设置页提示）。 */
    var bankPendingVersion by mutableStateOf(BankRepository.stagedVersion(application))
        private set

    var bankNoticeVisible by mutableStateOf(pendingBankNotice != null)
        private set
    var bankNoticeVersion by mutableStateOf(pendingBankNotice?.version ?: "")
        private set
    var bankNoticeNotes by mutableStateOf(pendingBankNotice?.notes ?: "")
        private set

    var drawerOpen by mutableStateOf(false)
        private set

    var onboardingVisible by mutableStateOf(
        !onboardingPrefs.getBoolean("accepted", false)
    )
        private set

    /** 已通过引导的用户在版本更新后弹出一次「重要更新」；新用户在完成引导时直接标记当前版本。 */
    var announcementVisible by mutableStateOf(
        onboardingPrefs.getBoolean("accepted", false) &&
            announcementPrefs.getString("seen_version", null) != BuildConfig.VERSION_NAME
    )
        private set

    var browserUrl by mutableStateOf<String?>(null)
        private set

    private var returnScreen: Screen = Screen.PRACTICE

    var examDeadline by mutableStateOf<Long?>(null)
        private set

    var examRemainingMillis by mutableStateOf(0L)
        private set

    var knowledgeCurrentId by mutableStateOf<Int?>(null)
        private set

    var knowledgeMastered by mutableStateOf<Set<Int>>(emptySet())
        private set

    var termCurrentId by mutableStateOf<Int?>(null)
        private set

    var termSeenIds by mutableStateOf<Set<Int>>(emptySet())
        private set

    var termRounds by mutableStateOf(0)
        private set

    private var activeSaveId: String? = null
    private var activeSaveKind: SaveKind? = null
    private var autoAdvanceJob: Job? = null
    private var timerJob: Job? = null
    private var timeJob: Job? = null
    private var bankUpdateJob: Job? = null
    private var timeTicks = 0

    val totalAnswered: Int
        get() = questionRecords.values.sumOf { it.attempts }

    val totalCorrect: Int
        get() = questionRecords.values.sumOf { it.attempts - it.wrongs }

    val totalWrongs: Int
        get() = questionRecords.values.sumOf { it.wrongs }

    val wrongCount: Int
        get() = questionRecords.values.count { it.wrongs > 0 }

    val currentQuestion: Question?
        get() = questions.getOrNull(index)

    val currentSelected: Set<Int>
        get() = currentQuestion?.let { answers[it.id] } ?: emptySet()

    val currentSubmitted: Boolean
        get() = mode != QuizMode.EXAM && currentQuestion?.let { it.id in submittedIds } == true

    val currentKnowledge: KnowledgePoint?
        get() = knowledgePoints.firstOrNull { it.id == knowledgeCurrentId }

    val currentTerm: Term?
        get() = terms.firstOrNull { it.id == termCurrentId }

    val knowledgeMasteredCount: Int
        get() = knowledgeMastered.size

    val termRoundComplete: Boolean
        get() = terms.isNotEmpty() && termSeenIds.size >= terms.size

    init {
        // 题库可以动态更新；历史答题记录按题目 ID 原样保留，不因题库变化而删除。
        // 题库下载/生效流程另行校验新题库必须保留全部旧 ID，保证已有存档可继续使用。
        questionRecords = store.questionRecords
        quizSaves = sortQuizSaves(saveStore.loadQuizSaves())
        knowledgeSaves = sortKnowledgeSaves(saveStore.loadKnowledgeSaves())
        termSaves = sortTermSaves(saveStore.loadTermSaves())
        sanitizeQuizSaves()
        migrateLegacyProgress(application)
    }

    // ---------- Navigation ----------

    /**
     * 1.6 起题库只保留单选题。旧存档如果混入了已删除的判断题、多选题，
     * 这里把队列、答案和当前位置收拢到仍存在的题目上，避免进度总数对不上。
     */
    private fun sanitizeQuizSaves() {
        val cleaned = sortQuizSaves(
            quizSaves.mapNotNull { save ->
                val ids = save.questionIds.filter { it in bankById }
                if (ids.isEmpty()) return@mapNotNull null
                val validSet = ids.toSet()
                val index = save.questionIds
                    .take(save.index.coerceAtLeast(0))
                    .count { it in validSet }
                    .coerceIn(0, ids.lastIndex)
                save.copy(
                    questionIds = ids,
                    answers = save.answers.filterKeys { it in validSet },
                    submittedIds = save.submittedIds.filterTo(HashSet()) { it in validSet },
                    index = index
                )
            }
        )
        if (cleaned != quizSaves) {
            quizSaves = cleaned
            saveStore.saveQuizSaves(cleaned)
        }
    }

    private fun migrateLegacyProgress(application: Application) {
        val now = System.currentTimeMillis()

        if (quizSaves.isEmpty()) {
            val oldSession = SessionStore(application).load()
            if (oldSession != null) {
                val validIds = oldSession.questionIds.filter { it in bankById }
                if (validIds.isNotEmpty()) {
                    val save = QuizSave(
                        id = newId("q"),
                        mode = oldSession.mode,
                        createdAt = now,
                        updatedAt = now,
                        pinned = false,
                        timeSpentMillis = 0L,
                        questionIds = validIds,
                        answers = oldSession.answers.filterKeys { it in validIds },
                        submittedIds = oldSession.submittedIds.filter { it in validIds }.toSet(),
                        index = oldSession.index.coerceIn(0, (validIds.size - 1).coerceAtLeast(0)),
                        deadlineEpochMs = oldSession.deadlineEpochMs,
                        completed = false
                    )
                    quizSaves = sortQuizSaves(listOf(save))
                    saveStore.saveQuizSaves(quizSaves)
                    SessionStore(application).clear()
                }
            }
        }

        if (knowledgeSaves.isEmpty()) {
            val mastered = store.knowledgeMastered.filter { it in knowledgeIds }.toSet()
            val oldCurrent = store.knowledgeCurrentId.takeIf { it in knowledgeIds }
            if (mastered.isNotEmpty() || oldCurrent != null) {
                val current = oldCurrent?.takeIf { it !in mastered }
                    ?: knowledgePoints.firstOrNull { it.id !in mastered }?.id
                val save = KnowledgeSave(
                    id = newId("k"),
                    createdAt = now,
                    updatedAt = now,
                    pinned = false,
                    timeSpentMillis = 0L,
                    masteredIds = mastered,
                    currentId = current
                )
                knowledgeSaves = sortKnowledgeSaves(listOf(save))
                saveStore.saveKnowledgeSaves(knowledgeSaves)
                store.clearKnowledgeProgress()
            }
        }

        if (termSaves.isEmpty()) {
            val seen = store.termSeenIds.filter { it in termIds }.toSet()
            val oldCurrent = store.termCurrentId.takeIf { it in termIds }
            val oldRounds = store.termRounds
            if (seen.isNotEmpty() || oldCurrent != null || oldRounds > 0) {
                val save = TermSave(
                    id = newId("t"),
                    createdAt = now,
                    updatedAt = now,
                    pinned = false,
                    timeSpentMillis = 0L,
                    seenIds = seen,
                    currentId = oldCurrent,
                    rounds = oldRounds
                )
                termSaves = sortTermSaves(listOf(save))
                saveStore.saveTermSaves(termSaves)
                store.clearTermProgress()
            }
        }
    }

    fun openPractice() {
        screen = Screen.PRACTICE
    }

    fun openKnowledge() {
        screen = Screen.KNOWLEDGE
    }

    fun openTerm() {
        screen = Screen.TERM
    }

    fun openSettings() {
        returnScreen = screen
        screen = Screen.SETTINGS
    }

    fun openSearch() {
        if (screen == Screen.SEARCH) return
        returnScreen = screen
        screen = Screen.SEARCH
    }

    fun closeSearch() {
        screen = returnScreen
    }

    fun openDrawer() {
        drawerOpen = true
    }

    fun closeDrawer() {
        drawerOpen = false
    }

    fun openLicenses() {
        drawerOpen = false
        returnScreen = screen
        screen = Screen.LICENSES
    }

    fun closeLicenses() {
        screen = returnScreen
    }

    fun openUserAgreement() {
        drawerOpen = false
        returnScreen = screen
        screen = Screen.USER_AGREEMENT
    }

    fun closeUserAgreement() {
        screen = returnScreen
    }

    fun acceptOnboarding() {
        onboardingPrefs.edit().putBoolean("accepted", true).apply()
        announcementPrefs.edit().putString("seen_version", BuildConfig.VERSION_NAME).apply()
        announcementVisible = false
        onboardingVisible = false
    }

    fun dismissAnnouncement() {
        announcementPrefs.edit().putString("seen_version", BuildConfig.VERSION_NAME).apply()
        announcementVisible = false
    }

    fun openBrowser(url: String) {
        browserUrl = url
    }

    fun consumeBrowserRequest() {
        browserUrl = null
    }

    fun closeSettings() {
        screen = returnScreen
    }

    /** 右滑返回、系统返回键在各二级页面上的统一动作。 */
    fun navigateBack() {
        when (screen) {
            Screen.MODE_SAVES -> backToPractice()
            Screen.QUIZ -> backToModeSaves()
            Screen.RESULT -> backToModeSaves()
            Screen.REVIEW -> closeReview()
            Screen.KNOWLEDGE_RUN -> backToKnowledgeList()
            Screen.TERM_RUN -> backToTermList()
            Screen.SEARCH -> closeSearch()
            Screen.LICENSES -> closeLicenses()
            Screen.USER_AGREEMENT -> closeUserAgreement()
            Screen.SETTINGS -> closeSettings()
            else -> Unit
        }
    }

    fun openModeSaves(targetMode: QuizMode) {
        selectedMode = targetMode
        screen = Screen.MODE_SAVES
    }

    fun backToPractice() {
        screen = Screen.PRACTICE
    }

    fun backToModeSaves() {
        if (activeSaveId != null) {
            syncActiveQuizSave()
            stopTiming()
            cancelExamTimer()
            cancelAutoAdvance()
            activeSaveId = null
            activeSaveKind = null
            clearActiveQuizState()
        }
        if (selectedMode == null) selectedMode = mode
        resultSaveId = null
        screen = Screen.MODE_SAVES
    }

    fun backToKnowledgeList() {
        if (activeSaveId != null) {
            syncActiveKnowledgeSave()
            stopTiming()
            activeSaveId = null
            activeSaveKind = null
        }
        screen = Screen.KNOWLEDGE
    }

    fun backToTermList() {
        if (activeSaveId != null) {
            syncActiveTermSave()
            stopTiming()
            activeSaveId = null
            activeSaveKind = null
        }
        screen = Screen.TERM
    }

    // ---------- Quiz saves ----------

    fun startNewQuizSave(targetMode: QuizMode? = null) {
        val target = targetMode ?: selectedMode ?: return
        val pool = when (target) {
            QuizMode.SEQUENTIAL -> bank
            QuizMode.RANDOM -> bank.shuffled().take(RANDOM_COUNT)
            QuizMode.WRONG -> bank.filter { (questionRecords[it.id]?.wrongs ?: 0) > 0 }.shuffled()
            QuizMode.EXAM -> bank.shuffled().take(EXAM_QUESTION_COUNT)
        }
        if (pool.isEmpty()) return
        val now = System.currentTimeMillis()
        val save = QuizSave(
            id = newId("q"),
            mode = target,
            createdAt = now,
            updatedAt = now,
            pinned = false,
            timeSpentMillis = 0L,
            questionIds = pool.map { it.id },
            answers = emptyMap(),
            submittedIds = emptySet(),
            index = 0,
            deadlineEpochMs = if (target == QuizMode.EXAM) now + EXAM_DURATION_MILLIS else null
        )
        selectedMode = target
        quizSaves = sortQuizSaves(quizSaves + save)
        saveStore.saveQuizSaves(quizSaves)
        openQuizSave(save.id)
    }

    fun openQuizSave(saveId: String) {
        val save = quizSaves.firstOrNull { it.id == saveId } ?: return
        selectedMode = save.mode
        if (save.completed) {
            showCompletedQuizResult(save)
            return
        }
        if (save.mode == QuizMode.EXAM && (save.deadlineEpochMs ?: Long.MAX_VALUE) <= System.currentTimeMillis()) {
            loadQuizSave(save)
            submitExam(auto = true)
            return
        }
        loadQuizSave(save)
        screen = Screen.QUIZ
        if (save.mode == QuizMode.EXAM) startExamTimer()
        startTiming(save.id, SaveKind.QUIZ)
    }

    fun deleteQuizSave(saveId: String) {
        if (activeSaveId == saveId) {
            stopTiming()
            clearActiveQuizState()
            activeSaveId = null
            activeSaveKind = null
        }
        quizSaves = quizSaves.filterNot { it.id == saveId }
        saveStore.saveQuizSaves(quizSaves)
        if (resultSaveId == saveId) resultSaveId = null
    }

    fun togglePinQuizSave(saveId: String) {
        quizSaves = sortQuizSaves(
            quizSaves.map { if (it.id == saveId) it.copy(pinned = !it.pinned) else it }
        )
        saveStore.saveQuizSaves(quizSaves)
    }

    fun renameQuizSave(saveId: String, name: String) {
        quizSaves = quizSaves.map {
            if (it.id == saveId) it.copy(name = normalizeSaveName(name)) else it
        }
        saveStore.saveQuizSaves(quizSaves)
    }

    fun clearAllQuizSaves() {
        quizSaves = emptyList()
        saveStore.saveQuizSaves(quizSaves)
        if (screen == Screen.QUIZ) {
            stopTiming()
            clearActiveQuizState()
            activeSaveId = null
            activeSaveKind = null
            screen = Screen.MODE_SAVES
        }
    }

    fun quizSaveTotal(save: QuizSave): Int = save.questionIds.size

    fun quizSaveAnsweredCount(save: QuizSave): Int =
        if (save.mode == QuizMode.EXAM) save.answers.size else save.submittedIds.size

    fun quizSaveCorrectCount(save: QuizSave): Int = save.questionIds.count { id ->
        val question = bankById[id] ?: return@count false
        val chosen = save.answers[id] ?: return@count false
        val counted = if (save.mode == QuizMode.EXAM) true else id in save.submittedIds
        counted && chosen == question.answers
    }

    // ---------- Quiz interaction ----------

    fun selectAnswer(optionIndex: Int) {
        val question = currentQuestion ?: return
        if (mode != QuizMode.EXAM && question.id in submittedIds) return

        val current = answers[question.id] ?: emptySet()
        val updated = when (question.type) {
            QuestionType.SINGLE, QuestionType.JUDGE -> setOf(optionIndex)
            QuestionType.MULTIPLE -> if (optionIndex in current) current - optionIndex else current + optionIndex
        }
    answers = if (updated.isEmpty()) answers - question.id else answers + (question.id to updated)
    syncActiveQuizSave()
    if (mode != QuizMode.EXAM && instantSubmit) submitAnswer()
    }

    fun submitAnswer() {
        if (mode == QuizMode.EXAM) return
        val question = currentQuestion ?: return
        if (question.id in submittedIds) return
        val chosen = answers[question.id] ?: return

        val correct = chosen == question.answers
        submittedIds = submittedIds + question.id
        questionRecords = store.recordAttempt(question.id, correct)
        syncActiveQuizSave()

        if (correct && autoAdvanceEnabled) startAutoAdvance() else cancelAutoAdvance()
    }

    fun previous() {
        if (index > 0) {
            cancelAutoAdvance()
            index -= 1
            syncActiveQuizSave()
        }
    }

    fun nextQuestion() {
        if (index < questions.lastIndex) {
            cancelAutoAdvance()
            index += 1
            syncActiveQuizSave()
        }
    }

    fun jumpTo(target: Int) {
        if (target in questions.indices) {
            cancelAutoAdvance()
            index = target
            syncActiveQuizSave()
        }
    }

    fun advanceAfterAnswer() {
        cancelAutoAdvance()
        advanceFromCurrent()
    }

    fun finishPractice() {
        if (questions.isEmpty()) return
        cancelAutoAdvance()
        val correct = questions.count { question ->
            question.id in submittedIds && answers[question.id] == question.answers
        }
        completeActiveQuizSave(correct, questions.size, auto = false)
    }

    fun submitExam(auto: Boolean = false) {
        if (questions.isEmpty()) return
        cancelAutoAdvance()
        cancelExamTimer()
        val correct = questions.count { answers[it.id] == it.answers }
        val results = questions.mapNotNull { question ->
            answers[question.id]?.let { chosen -> question.id to (chosen == question.answers) }
        }
        if (results.isNotEmpty()) questionRecords = store.recordAttempts(results)
        completeActiveQuizSave(correct, questions.size, auto = auto)
    }

    fun retry() {
        val currentMode = mode ?: return
        startNewQuizSave(currentMode)
    }

    // ---------- Knowledge saves ----------

    fun startNewKnowledgeSave() {
        if (knowledgePoints.isEmpty()) return
        val now = System.currentTimeMillis()
        val save = KnowledgeSave(
            id = newId("k"),
            createdAt = now,
            updatedAt = now,
            pinned = false,
            timeSpentMillis = 0L,
            masteredIds = emptySet(),
            currentId = knowledgePoints.first().id
        )
        knowledgeSaves = sortKnowledgeSaves(knowledgeSaves + save)
        saveStore.saveKnowledgeSaves(knowledgeSaves)
        openKnowledgeSave(save.id)
    }

    fun openKnowledgeSave(saveId: String) {
        val save = knowledgeSaves.firstOrNull { it.id == saveId } ?: return
        activeSaveId = save.id
        activeSaveKind = SaveKind.KNOWLEDGE
        val validMastered = save.masteredIds.filter { it in knowledgeIds }.toSet()
        knowledgeMastered = validMastered
        var current = save.currentId?.takeIf { it in knowledgeIds }
        if (current == null || current in validMastered) {
            current = knowledgePoints.firstOrNull { it.id !in validMastered }?.id
        }
        knowledgeCurrentId = current
        syncActiveKnowledgeSave()
        startTiming(save.id, SaveKind.KNOWLEDGE)
        screen = Screen.KNOWLEDGE_RUN
    }

    fun markKnowledgeMastered() {
        val currentId = knowledgeCurrentId ?: return
        val updated = knowledgeMastered + currentId
        knowledgeMastered = updated
        val pos = knowledgePoints.indexOfFirst { it.id == currentId }
        val next = knowledgePoints.drop(pos + 1).firstOrNull { it.id !in updated }?.id
            ?: knowledgePoints.firstOrNull { it.id !in updated }?.id
        knowledgeCurrentId = next
        syncActiveKnowledgeSave()
    }

    fun skipKnowledge() {
        val currentId = knowledgeCurrentId ?: return
        val unmastered = knowledgePoints.filter { it.id !in knowledgeMastered }
        if (unmastered.size <= 1) return
        val pos = unmastered.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        knowledgeCurrentId = unmastered[(pos + 1) % unmastered.size].id
        syncActiveKnowledgeSave()
    }

    fun deleteKnowledgeSave(saveId: String) {
        if (activeSaveId == saveId) {
            stopTiming()
            activeSaveId = null
            activeSaveKind = null
        }
        knowledgeSaves = knowledgeSaves.filterNot { it.id == saveId }
        saveStore.saveKnowledgeSaves(knowledgeSaves)
    }

    fun togglePinKnowledgeSave(saveId: String) {
        knowledgeSaves = sortKnowledgeSaves(
            knowledgeSaves.map { if (it.id == saveId) it.copy(pinned = !it.pinned) else it }
        )
        saveStore.saveKnowledgeSaves(knowledgeSaves)
    }

    fun renameKnowledgeSave(saveId: String, name: String) {
        knowledgeSaves = knowledgeSaves.map {
            if (it.id == saveId) it.copy(name = normalizeSaveName(name)) else it
        }
        saveStore.saveKnowledgeSaves(knowledgeSaves)
    }

    fun clearAllKnowledgeSaves() {
        knowledgeSaves = emptyList()
        saveStore.saveKnowledgeSaves(knowledgeSaves)
        if (screen == Screen.KNOWLEDGE_RUN) {
            stopTiming()
            activeSaveId = null
            activeSaveKind = null
            screen = Screen.KNOWLEDGE
        }
    }

    fun knowledgeSaveMasteredCount(save: KnowledgeSave): Int = save.masteredIds.count { it in knowledgeIds }

    // ---------- Term saves ----------

    fun startNewTermSave() {
        if (terms.isEmpty()) return
        val now = System.currentTimeMillis()
        val save = TermSave(
            id = newId("t"),
            createdAt = now,
            updatedAt = now,
            pinned = false,
            timeSpentMillis = 0L,
            seenIds = emptySet(),
            currentId = null,
            rounds = 0
        )
        termSaves = sortTermSaves(termSaves + save)
        saveStore.saveTermSaves(termSaves)
        openTermSave(save.id)
    }

    fun openTermSave(saveId: String) {
        val save = termSaves.firstOrNull { it.id == saveId } ?: return
        activeSaveId = save.id
        activeSaveKind = SaveKind.TERM
        termSeenIds = save.seenIds.filter { it in termIds }.toSet()
        termCurrentId = save.currentId?.takeIf { it in termIds }
        termRounds = save.rounds
        ensureCurrentTerm()
        syncActiveTermSave()
        startTiming(save.id, SaveKind.TERM)
        screen = Screen.TERM_RUN
    }

    fun nextTerm() {
        if (termRoundComplete) return
        val unseen = terms.filter { it.id !in termSeenIds }
        if (unseen.isEmpty()) return
        val picked = unseen.random().id
        termSeenIds = termSeenIds + picked
        termCurrentId = picked
        syncActiveTermSave()
    }

    fun startNewTermRound() {
        if (!termRoundComplete || terms.isEmpty()) return
        val picked = terms.random().id
        termRounds += 1
        termSeenIds = setOf(picked)
        termCurrentId = picked
        syncActiveTermSave()
    }

    fun deleteTermSave(saveId: String) {
        if (activeSaveId == saveId) {
            stopTiming()
            activeSaveId = null
            activeSaveKind = null
        }
        termSaves = termSaves.filterNot { it.id == saveId }
        saveStore.saveTermSaves(termSaves)
    }

    fun togglePinTermSave(saveId: String) {
        termSaves = sortTermSaves(
            termSaves.map { if (it.id == saveId) it.copy(pinned = !it.pinned) else it }
        )
        saveStore.saveTermSaves(termSaves)
    }

    fun renameTermSave(saveId: String, name: String) {
        termSaves = termSaves.map {
            if (it.id == saveId) it.copy(name = normalizeSaveName(name)) else it
        }
        saveStore.saveTermSaves(termSaves)
    }

    fun clearAllTermSaves() {
        termSaves = emptyList()
        saveStore.saveTermSaves(termSaves)
        if (screen == Screen.TERM_RUN) {
            stopTiming()
            activeSaveId = null
            activeSaveKind = null
            screen = Screen.TERM
        }
    }

    fun termSaveSeenCount(save: TermSave): Int = save.seenIds.count { it in termIds }

    // ---------- Settings ----------

    fun updateAutoAdvanceEnabled(enabled: Boolean) {
        autoAdvanceEnabled = enabled
        store.setAutoAdvance(enabled, autoAdvanceSeconds)
        if (!enabled) {
            swipeBackExclusion = null
            cancelAutoAdvance()
        }
    }

    fun updateAutoAdvanceSeconds(seconds: Float) {
        autoAdvanceSeconds = (seconds.coerceIn(0f, 10f) * 10f).roundToInt() / 10f
        store.setAutoAdvance(autoAdvanceEnabled, autoAdvanceSeconds)
    }

    fun updateUpdateCheckMode(mode: UpdateCheckMode) {
        updateCheckMode = mode
        store.setUpdateCheckMode(mode)
    }

    fun updateSaveCardShowAccuracy(show: Boolean) {
        saveCardShowAccuracy = show
        store.setSaveCardShowAccuracy(show)
    }

    fun updateSaveCardShowTime(show: Boolean) {
        saveCardShowTime = show
        store.setSaveCardShowTime(show)
    }

    fun updateSaveCardShowStatus(show: Boolean) {
        saveCardShowStatus = show
        store.setSaveCardShowStatus(show)
    }

    fun updateSaveCardShowProgress(show: Boolean) {
        saveCardShowProgress = show
        store.setSaveCardShowProgress(show)
    }

    fun updateInstantSubmit(enabled: Boolean) {
        instantSubmit = enabled
        store.setInstantSubmit(enabled)
    }

    fun pauseAutoAdvance() {
        cancelAutoAdvance()
    }

    fun clearAnswerRecords() {
        store.clearAnswerRecords()
        questionRecords = emptyMap()
    }

    // ---------- 数据迁移（Android / 网页版共用 JSON 格式） ----------

    fun buildBackupJson(): String = JunliBackupCodec.encode(
        settings = BackupSettings(
            autoAdvanceEnabled = autoAdvanceEnabled,
            autoAdvanceSeconds = autoAdvanceSeconds,
            instantSubmit = instantSubmit,
            updateCheckMode = updateCheckMode,
            saveCardShowAccuracy = saveCardShowAccuracy,
            saveCardShowTime = saveCardShowTime,
            saveCardShowStatus = saveCardShowStatus,
            saveCardShowProgress = saveCardShowProgress
        ),
        questionRecords = questionRecords,
        quizSaves = quizSaves,
        knowledgeSaves = knowledgeSaves,
        termSaves = termSaves,
        source = "android"
    )

    fun importBackupJson(json: String, mode: BackupImportMode): BackupImportResult {
        val remote = try {
            JunliBackupCodec.decode(json)
        } catch (e: BackupFormatException) {
            return BackupImportResult(false, e.message ?: "备份文件无法读取。")
        } catch (_: Exception) {
            return BackupImportResult(false, "备份文件无法读取。")
        }

        val remoteRecords = remote.questionRecords.filterKeys { it in bankById }
        val remoteQuiz = cleanImportedQuizSaves(remote.quizSaves)
        val remoteKnowledge = cleanImportedKnowledgeSaves(remote.knowledgeSaves)
        val remoteTerms = cleanImportedTermSaves(remote.termSaves)

        val mergedRecords: Map<Int, QuestionRecord>
        val mergedQuiz: List<QuizSave>
        val mergedKnowledge: List<KnowledgeSave>
        val mergedTerms: List<TermSave>
        if (mode == BackupImportMode.OVERWRITE) {
            mergedRecords = remoteRecords
            mergedQuiz = remoteQuiz
            mergedKnowledge = remoteKnowledge
            mergedTerms = remoteTerms
            remote.settings?.let { settings ->
                autoAdvanceEnabled = settings.autoAdvanceEnabled
                autoAdvanceSeconds = settings.autoAdvanceSeconds
                store.setAutoAdvance(autoAdvanceEnabled, autoAdvanceSeconds)
                instantSubmit = settings.instantSubmit
                store.setInstantSubmit(instantSubmit)
                settings.updateCheckMode?.let { updateMode ->
                    updateCheckMode = updateMode
                    store.setUpdateCheckMode(updateMode)
                }
                saveCardShowAccuracy = settings.saveCardShowAccuracy
                saveCardShowTime = settings.saveCardShowTime
                saveCardShowStatus = settings.saveCardShowStatus
                saveCardShowProgress = settings.saveCardShowProgress
                store.setSaveCardShowAccuracy(saveCardShowAccuracy)
                store.setSaveCardShowTime(saveCardShowTime)
                store.setSaveCardShowStatus(saveCardShowStatus)
                store.setSaveCardShowProgress(saveCardShowProgress)
            }
        } else {
            mergedRecords = JunliBackupCodec.mergeQuestionRecords(questionRecords, remoteRecords)
            mergedQuiz = sortQuizSaves(JunliBackupCodec.mergeQuizSaves(quizSaves, remoteQuiz))
            mergedKnowledge = sortKnowledgeSaves(JunliBackupCodec.mergeKnowledgeSaves(knowledgeSaves, remoteKnowledge))
            mergedTerms = sortTermSaves(JunliBackupCodec.mergeTermSaves(termSaves, remoteTerms))
        }

        questionRecords = mergedRecords
        store.replaceRecords(mergedRecords)
        quizSaves = mergedQuiz
        knowledgeSaves = mergedKnowledge
        termSaves = mergedTerms
        saveStore.saveQuizSaves(quizSaves)
        saveStore.saveKnowledgeSaves(knowledgeSaves)
        saveStore.saveTermSaves(termSaves)
        SessionStore(getApplication()).clear()
        resultSaveId = null
        val action = if (mode == BackupImportMode.OVERWRITE) "覆盖导入" else "融合导入"
        return BackupImportResult(
            true,
            "已$action：${questionRecords.size} 道题的答题记录、${quizSaves.size} 个刷题存档、${knowledgeSaves.size} 个知识点存档、${termSaves.size} 个名词存档。"
        )
    }

    private fun cleanImportedQuizSaves(saves: List<QuizSave>): List<QuizSave> =
        sortQuizSaves(saves.mapNotNull { raw ->
            val ids = raw.questionIds.filter { it in bankById }.distinct()
            if (ids.isEmpty()) return@mapNotNull null
            val validSet = ids.toSet()
            val originalIndex = raw.index.coerceIn(0, (raw.questionIds.size - 1).coerceAtLeast(0))
            val index = raw.questionIds.take(originalIndex + 1).count { it in validSet }.minus(1).coerceIn(0, ids.lastIndex)
            raw.copy(
                questionIds = ids,
                answers = raw.answers.filterKeys { it in validSet },
                submittedIds = raw.submittedIds.filterTo(HashSet()) { it in validSet },
                index = index,
                name = normalizeSaveName(raw.name)
            )
        })

    private fun cleanImportedKnowledgeSaves(saves: List<KnowledgeSave>): List<KnowledgeSave> =
        sortKnowledgeSaves(saves.map { raw ->
            val mastered = raw.masteredIds.filter { it in knowledgeIds }.toSet()
            val current = raw.currentId?.takeIf { it in knowledgeIds && it !in mastered }
                ?: knowledgePoints.firstOrNull { it.id !in mastered }?.id
            raw.copy(masteredIds = mastered, currentId = current, name = normalizeSaveName(raw.name))
        })

    private fun cleanImportedTermSaves(saves: List<TermSave>): List<TermSave> =
        sortTermSaves(saves.mapNotNull { raw ->
            val seen = raw.seenIds.filter { it in termIds }.toSet()
            val current = raw.currentId?.takeIf { it in termIds }
                ?: seen.firstOrNull()
                ?: return@mapNotNull null
            val normalizedSeen = if (current in seen) seen else seen + current
            raw.copy(seenIds = normalizedSeen, currentId = current, rounds = raw.rounds.coerceAtLeast(0), name = normalizeSaveName(raw.name))
        })

    // ---------- 搜索 ----------

    fun searchQuestions(query: String): List<Question> {
        val text = query.trim()
        if (text.isEmpty()) return emptyList()
        return bank.asSequence()
            .filter { question ->
                question.stem.contains(text, ignoreCase = true) ||
                    question.options.any { it.contains(text, ignoreCase = true) } ||
                    question.answers.any { index ->
                        index in question.options.indices &&
                            question.options[index].contains(text, ignoreCase = true)
                    }
            }
            .take(SEARCH_LIMIT)
            .toList()
    }

    fun searchKnowledgePoints(query: String): List<KnowledgePoint> {
        val text = query.trim()
        if (text.isEmpty()) return emptyList()
        return knowledgePoints.asSequence()
            .filter { point ->
                point.content.contains(text, ignoreCase = true) ||
                    point.chapter.contains(text, ignoreCase = true)
            }
            .take(SEARCH_LIMIT)
            .toList()
    }

    fun searchTerms(query: String): List<Term> {
        val text = query.trim()
        if (text.isEmpty()) return emptyList()
        return terms.asSequence()
            .filter { term ->
                term.term.contains(text, ignoreCase = true) ||
                    term.definition.contains(text, ignoreCase = true)
            }
            .take(SEARCH_LIMIT)
            .toList()
    }

    fun searchQuizSaves(query: String): List<QuizSave> {
        val text = query.trim()
        if (text.isEmpty()) return emptyList()
        return quizSaves.filter { save ->
            save.displayName().contains(text, ignoreCase = true) ||
                save.mode.title().contains(text, ignoreCase = true) ||
                save.mode.subtitle().contains(text, ignoreCase = true) ||
                "刷题".contains(text) || "练习".contains(text)
        }.take(SEARCH_SAVE_LIMIT)
    }

    fun searchKnowledgeSaves(query: String): List<KnowledgeSave> {
        val text = query.trim()
        if (text.isEmpty()) return emptyList()
        return knowledgeSaves.filter { save ->
            save.displayName().contains(text, ignoreCase = true) ||
                "知识点".contains(text) || "速记".contains(text)
        }.take(SEARCH_SAVE_LIMIT)
    }

    fun searchTermSaves(query: String): List<TermSave> {
        val text = query.trim()
        if (text.isEmpty()) return emptyList()
        return termSaves.filter { save ->
            save.displayName().contains(text, ignoreCase = true) ||
                "名词".contains(text) || "名词解释".contains(text)
        }.take(SEARCH_SAVE_LIMIT)
    }

    // ---------- Gitee 更新 ----------

    fun dismissUpdateState() {
        if (updateState is UpdateState.Checking || updateState is UpdateState.Downloading) return
        updateState = UpdateState.Idle
    }

    fun checkForUpdate(auto: Boolean = false) {
        if (updateState !is UpdateState.Idle) return
        updateState = UpdateState.Checking
        viewModelScope.launch {
            updateState = try {
                val lookup = withContext(Dispatchers.IO) {
                    UpdateChecker.fetchLatest(BuildConfig.VERSION_NAME)
                }
                when (lookup) {
                    is UpdateLookup.Available -> UpdateState.Available(lookup.info)
                    UpdateLookup.UpToDate -> if (auto) UpdateState.Idle else UpdateState.UpToDate
                }
            } catch (e: Exception) {
                if (auto) {
                    UpdateState.Idle
                } else {
                    UpdateState.Error(e.message?.takeIf { it.isNotBlank() } ?: "请检查网络后重试")
                }
            }
        }
    }

    fun checkForUpdateOnStartup() {
        if (updateCheckMode == UpdateCheckMode.STARTUP) checkForUpdate(auto = true)
    }

    /** 题库静默更新：只检查并下载到暂存目录，下次启动时由 MainActivity 生效。 */
    fun checkForBankUpdateOnStartup() {
        if (bankUpdateMode != BankUpdateMode.SILENT || bankUpdateJob?.isActive == true) return
        val app = getApplication<Application>()
        val currentVersion = bankVersion
        bankUpdateJob = viewModelScope.launch {
            val downloaded = withContext(Dispatchers.IO) {
                BankRepository.downloadNewBank(app, currentVersion)
            }
            if (downloaded != null) bankPendingVersion = downloaded
        }
    }

    fun updateBankUpdateMode(mode: BankUpdateMode) {
        bankUpdateMode = mode
        store.setBankUpdateMode(mode)
        if (mode == BankUpdateMode.SILENT) checkForBankUpdateOnStartup()
    }

    fun updateDockPanelShown(show: Boolean) {
        dockPanelShown = show
        store.setDockPanelShown(show)
    }

    fun dismissBankNotice() {
        BankRepository.markNoticeShown(getApplication())
        bankNoticeVisible = false
    }

    fun downloadUpdate() {
        val info = (updateState as? UpdateState.Available)?.info ?: return
        updateState = UpdateState.Downloading(info, 0f)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    UpdateChecker.downloadUpdate(getApplication(), info) { progress ->
                        withContext(Dispatchers.Main) {
                            updateState = UpdateState.Downloading(info, progress)
                        }
                    }
                }
                updateState = UpdateState.InstallReady(info)
            } catch (e: Exception) {
                updateState = UpdateState.Error(e.message?.takeIf { it.isNotBlank() } ?: "下载失败，请稍后重试")
            }
        }
    }

    fun installUpdate() {
        if (updateState !is UpdateState.InstallReady) return
        val context = getApplication<Application>()
        val file = File(File(context.filesDir, "update"), "update.apk")
        if (!file.exists()) {
            updateState = UpdateState.Error("更新包已不存在，请重新检查更新")
            return
        }
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(settings) }
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            updateState = UpdateState.Error("无法打开安装程序：${it.message ?: "未知错误"}")
            return
        }
        updateState = UpdateState.Idle
    }

    // ---------- Internal ----------

    private fun loadQuizSave(save: QuizSave) {
        activeSaveId = save.id
        activeSaveKind = SaveKind.QUIZ
        mode = save.mode
        val restored = save.questionIds.mapNotNull { bankById[it] }
        val validIds = restored.map { it.id }.toSet()
        questions = restored
        answers = save.answers.filterKeys { it in validIds }
        submittedIds = if (save.mode == QuizMode.EXAM) emptySet() else save.submittedIds.filter { it in validIds }.toSet()
        index = save.index.coerceIn(0, (restored.size - 1).coerceAtLeast(0))
        examDeadline = if (save.mode == QuizMode.EXAM) save.deadlineEpochMs else null
        examRemainingMillis = examDeadline?.let { (it - System.currentTimeMillis()).coerceAtLeast(0L) } ?: 0L
    }

    private fun syncActiveQuizSave() {
        val id = activeSaveId ?: return
        val now = System.currentTimeMillis()
        quizSaves = quizSaves.map { save ->
            if (save.id == id) {
                save.copy(
                    answers = answers,
                    submittedIds = submittedIds,
                    index = index,
                    updatedAt = now,
                    deadlineEpochMs = examDeadline
                )
            } else save
        }
        saveStore.saveQuizSaves(quizSaves)
    }

    private fun completeActiveQuizSave(correct: Int, total: Int, auto: Boolean) {
        val id = activeSaveId
        if (id != null) {
            val now = System.currentTimeMillis()
            quizSaves = sortQuizSaves(
                quizSaves.map { save ->
                    if (save.id == id) {
                        save.copy(
                            answers = answers,
                            submittedIds = submittedIds,
                            index = index,
                            updatedAt = now,
                            deadlineEpochMs = examDeadline,
                            completed = true,
                            autoSubmitted = auto
                        )
                    } else save
                }
            )
            saveStore.saveQuizSaves(quizSaves)
        }
        stopTiming()
        cancelExamTimer()
        cancelAutoAdvance()
        activeSaveId = null
        activeSaveKind = null
        correctCount = correct
        resultTotal = total
        autoSubmitted = auto
        resultSaveId = id
        clearActiveQuizState()
        screen = Screen.RESULT
    }

    private fun showCompletedQuizResult(save: QuizSave) {
        activeSaveId = null
        activeSaveKind = null
        mode = save.mode
        selectedMode = save.mode
        correctCount = quizSaveCorrectCount(save)
        resultTotal = save.questionIds.size
        autoSubmitted = save.autoSubmitted
        resultSaveId = save.id
        clearActiveQuizState()
        screen = Screen.RESULT
    }

    val reviewSave: QuizSave?
        get() = resultSaveId?.let { id -> quizSaves.firstOrNull { it.id == id && it.completed } }

    val reviewQuestions: List<Question>
        get() = reviewSave?.questionIds?.mapNotNull { bankById[it] } ?: emptyList()

    val reviewQuestion: Question?
        get() = reviewQuestions.getOrNull(reviewIndex)

    val reviewSelected: Set<Int>
        get() = reviewQuestion?.let { reviewSave?.answers?.get(it.id) } ?: emptySet()

    val canReviewResult: Boolean
        get() = reviewSave != null

    fun openReview() {
        val save = reviewSave ?: return
        val count = reviewQuestions.size
        if (count == 0) return
        reviewIndex = save.index.coerceIn(0, count - 1)
        screen = Screen.REVIEW
    }

    fun closeReview() {
        screen = Screen.RESULT
    }

    fun reviewPrevious() {
        if (reviewIndex > 0) reviewIndex -= 1
    }

    fun reviewNext() {
        val last = reviewQuestions.lastIndex
        if (last >= 0 && reviewIndex < last) reviewIndex += 1
    }

    fun reviewJumpTo(index: Int) {
        val count = reviewQuestions.size
        if (count == 0) return
        reviewIndex = index.coerceIn(0, count - 1)
    }

    private fun clearActiveQuizState() {
        questions = emptyList()
        answers = emptyMap()
        submittedIds = emptySet()
        index = 0
        examDeadline = null
        examRemainingMillis = 0L
    }

    private fun syncActiveKnowledgeSave() {
        val id = activeSaveId ?: return
        val now = System.currentTimeMillis()
        knowledgeSaves = knowledgeSaves.map { save ->
            if (save.id == id) {
                save.copy(
                    masteredIds = knowledgeMastered,
                    currentId = knowledgeCurrentId,
                    updatedAt = now
                )
            } else save
        }
        saveStore.saveKnowledgeSaves(knowledgeSaves)
    }

    private fun syncActiveTermSave() {
        val id = activeSaveId ?: return
        val now = System.currentTimeMillis()
        termSaves = termSaves.map { save ->
            if (save.id == id) {
                save.copy(
                    seenIds = termSeenIds,
                    currentId = termCurrentId,
                    rounds = termRounds,
                    updatedAt = now
                )
            } else save
        }
        saveStore.saveTermSaves(termSaves)
    }

    private fun ensureCurrentTerm() {
        if (terms.isEmpty()) return
        val validIds = termIds
        val seen = termSeenIds.filter { it in validIds }.toSet()
        if (seen != termSeenIds) termSeenIds = seen
        val current = termCurrentId
        if (current != null && current in validIds && current in seen) return
        val remaining = terms.filter { it.id !in seen }
        if (remaining.isEmpty()) {
            if (termCurrentId == null || termCurrentId !in validIds) {
                termCurrentId = terms.last().id
            }
            return
        }
        val picked = remaining.random().id
        termSeenIds = seen + picked
        termCurrentId = picked
    }

    private fun startAutoAdvance() {
        autoAdvanceJob?.cancel()
        autoAdvanceRemaining = ceil(autoAdvanceSeconds).toInt()
        autoAdvanceJob = viewModelScope.launch {
            var remainingMs = (autoAdvanceSeconds * 1000f).toLong()
            while (isActive && remainingMs > 0L) {
                val step = minOf(1_000L, remainingMs)
                delay(step)
                remainingMs -= step
                autoAdvanceRemaining = ((remainingMs + 999L) / 1000L).toInt()
            }
            if (isActive) {
                autoAdvanceRemaining = 0
                advanceFromCurrent()
            }
        }
    }

    private fun cancelAutoAdvance() {
        autoAdvanceJob?.cancel()
        autoAdvanceJob = null
        autoAdvanceRemaining = 0
    }

    private fun advanceFromCurrent() {
        if (screen != Screen.QUIZ || mode == QuizMode.EXAM) return
        if (index >= questions.lastIndex) {
            finishPractice()
        } else {
            index += 1
            syncActiveQuizSave()
        }
    }

    private fun startExamTimer() {
        cancelExamTimer()
        val deadline = examDeadline ?: return
        timerJob = viewModelScope.launch {
            while (isActive) {
                val remaining = (deadline - System.currentTimeMillis()).coerceAtLeast(0L)
                examRemainingMillis = remaining
                if (remaining <= 0L) {
                    timerJob = null
                    submitExam(auto = true)
                    break
                }
                delay(500L)
            }
        }
    }

    private fun cancelExamTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun startTiming(saveId: String, kind: SaveKind) {
        stopTiming()
        timeJob = viewModelScope.launch {
            timeTicks = 0
            while (isActive && activeSaveId == saveId && activeSaveKind == kind) {
                delay(1_000L)
                if (activeSaveId != saveId || activeSaveKind != kind) break
                addTime(saveId, kind, 1_000L)
                timeTicks += 1
                if (timeTicks % 5 == 0) persistAll()
            }
        }
    }

    private fun stopTiming() {
        timeJob?.cancel()
        timeJob = null
        persistAll()
    }

    private fun addTime(saveId: String, kind: SaveKind, millis: Long) {
        val now = System.currentTimeMillis()
        when (kind) {
            SaveKind.QUIZ -> quizSaves = quizSaves.map {
                if (it.id == saveId) it.copy(timeSpentMillis = it.timeSpentMillis + millis) else it
            }
            SaveKind.KNOWLEDGE -> knowledgeSaves = knowledgeSaves.map {
                if (it.id == saveId) it.copy(timeSpentMillis = it.timeSpentMillis + millis, updatedAt = now) else it
            }
            SaveKind.TERM -> termSaves = termSaves.map {
                if (it.id == saveId) it.copy(timeSpentMillis = it.timeSpentMillis + millis, updatedAt = now) else it
            }
        }
    }

    private fun persistAll() {
        saveStore.saveQuizSaves(quizSaves)
        saveStore.saveKnowledgeSaves(knowledgeSaves)
        saveStore.saveTermSaves(termSaves)
    }

    private fun sortQuizSaves(saves: List<QuizSave>): List<QuizSave> =
        saves.sortedWith(compareByDescending<QuizSave> { it.pinned }.thenByDescending { it.createdAt }.thenByDescending { it.id })

    private fun sortKnowledgeSaves(saves: List<KnowledgeSave>): List<KnowledgeSave> =
        saves.sortedWith(compareByDescending<KnowledgeSave> { it.pinned }.thenByDescending { it.createdAt }.thenByDescending { it.id })

    private fun sortTermSaves(saves: List<TermSave>): List<TermSave> =
        saves.sortedWith(compareByDescending<TermSave> { it.pinned }.thenByDescending { it.createdAt }.thenByDescending { it.id })

    private fun newId(prefix: String): String = "$prefix-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(8)}"

    private companion object {
        const val RANDOM_COUNT = 20
        const val EXAM_QUESTION_COUNT = 100
        const val EXAM_DURATION_MILLIS = 30 * 60 * 1_000L
        const val SAVE_NAME_MAX = 24
        const val SEARCH_LIMIT = 40
        const val SEARCH_SAVE_LIMIT = 20

        fun normalizeSaveName(name: String): String = name.trim().take(SAVE_NAME_MAX)
    }
}
