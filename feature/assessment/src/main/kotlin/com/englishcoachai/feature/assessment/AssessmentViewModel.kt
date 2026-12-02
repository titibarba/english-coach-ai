package com.englishcoachai.feature.assessment

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.data.AssessmentRepository
import com.englishcoachai.core.evaluation.CanDoStatement
import com.englishcoachai.core.evaluation.MEASURED_LEVELS
import com.englishcoachai.core.evaluation.PlacementBank
import com.englishcoachai.core.evaluation.PlacementItem
import com.englishcoachai.core.evaluation.PlacementResult
import com.englishcoachai.core.evaluation.PlacementScorer
import com.englishcoachai.core.model.Skill
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject

enum class SectionKind { OBJECTIVE, WRITING_SAMPLE, SELF }

enum class Section(val skill: Skill, val kind: SectionKind, val titleFr: String) {
    VOCABULARY(Skill.VOCABULARY, SectionKind.OBJECTIVE, "Vocabulaire"),
    GRAMMAR(Skill.GRAMMAR, SectionKind.OBJECTIVE, "Grammaire"),
    READING(Skill.READING, SectionKind.OBJECTIVE, "Compréhension écrite"),
    LISTENING(Skill.LISTENING, SectionKind.OBJECTIVE, "Compréhension orale"),
    WRITING_SAMPLE(Skill.WRITING, SectionKind.WRITING_SAMPLE, "Expression écrite"),
    WRITING_SELF(Skill.WRITING, SectionKind.SELF, "Expression écrite — auto-évaluation"),
    SPEAKING(Skill.SPEAKING, SectionKind.SELF, "Expression orale — auto-évaluation"),
    PRONUNCIATION(Skill.PRONUNCIATION, SectionKind.SELF, "Prononciation — auto-évaluation"),
    FLUENCY(Skill.FLUENCY, SectionKind.SELF, "Fluidité — auto-évaluation"),
}

enum class Phase { INTRO, RUNNING, SAVING, RESULT }

@Serializable
data class RunState(
    val phase: Phase = Phase.INTRO,
    val section: Int = 0,
    val level: Int = 0,
    val item: Int = 0,
    val answers: Map<String, Int> = emptyMap(),
    val selfYes: Set<String> = emptySet(),
    val pendingYes: Set<String> = emptySet(),
    val writing: String = "",
    val plays: Map<String, Int> = emptyMap(),
    val startedAt: Long = 0,
    val error: String? = null,
)

@HiltViewModel
class AssessmentViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val repo: AssessmentRepository,
    private val clock: AppClock,
) : ViewModel() {
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow(
        saved.get<String>(KEY)?.let { runCatching { json.decodeFromString(RunState.serializer(), it) }.getOrNull() } ?: RunState()
    )
    val state: StateFlow<RunState> = _state

    /** Notation de l'écrit par l'IA : null = pas demandée ; sinon message d'état affiché sous les résultats. */
    private val _writingStatus = MutableStateFlow<String?>(null)
    val writingStatus: StateFlow<String?> = _writingStatus

    private val _result = MutableStateFlow<PlacementResult?>(null)
    val result: StateFlow<PlacementResult?> = _result

    init { if (_state.value.phase == Phase.RESULT) _result.value = compute(_state.value) }

    private fun set(s: RunState) { _state.value = s; saved[KEY] = json.encodeToString(RunState.serializer(), s) }

    val section: Section get() = Section.entries[_state.value.section.coerceIn(0, Section.entries.lastIndex)]

    fun currentItems(s: RunState = _state.value): List<PlacementItem> {
        val sec = Section.entries[s.section]
        return PlacementBank.objectiveItems(sec.skill).filter { it.level == MEASURED_LEVELS[s.level] }
    }

    fun currentItem(): PlacementItem? = currentItems().getOrNull(_state.value.item)

    fun currentStatements(s: RunState = _state.value): List<CanDoStatement> =
        PlacementBank.canDo.filter { it.skill == Section.entries[s.section].skill && it.level == MEASURED_LEVELS[s.level] }

    fun start() = set(_state.value.copy(phase = Phase.RUNNING, startedAt = clock.nowMillis()))

    fun answer(optionIndex: Int) {
        val s = _state.value
        val item = currentItem() ?: return
        val answers = s.answers + (item.id to optionIndex)
        val next = s.copy(answers = answers)
        if (s.item + 1 < currentItems(s).size) set(next.copy(item = s.item + 1))
        else if (PlacementScorer.shouldContinueAfter(section.skill, MEASURED_LEVELS[s.level], answers)) set(next.copy(level = s.level + 1, item = 0))
        else nextSection(next)
    }

    fun recordPlay(stimulusId: String) {
        val s = _state.value
        set(s.copy(plays = s.plays + (stimulusId to (s.plays[stimulusId] ?: 0) + 1)))
    }

    fun togglePending(id: String) {
        val s = _state.value
        set(s.copy(pendingYes = if (id in s.pendingYes) s.pendingYes - id else s.pendingYes + id))
    }

    fun confirmSelf() {
        val s = _state.value
        val yes = s.selfYes + s.pendingYes
        val next = s.copy(selfYes = yes, pendingYes = emptySet())
        if (PlacementScorer.shouldContinueSelf(section.skill, MEASURED_LEVELS[s.level], yes)) set(next.copy(level = s.level + 1))
        else nextSection(next)
    }

    fun setWriting(text: String) = set(_state.value.copy(writing = text.take(2_000)))

    /** Section passée (ex. synthèse vocale indisponible) : la compétence reste « non évaluée ». */
    fun skipSection() = nextSection(_state.value)

    fun continueWriting() = nextSection(_state.value)

    private fun nextSection(s: RunState) {
        if (s.section + 1 < Section.entries.size) set(s.copy(section = s.section + 1, level = 0, item = 0, pendingYes = emptySet()))
        else finish(s)
    }

    private fun compute(s: RunState) = PlacementScorer.result(s.answers, s.selfYes, s.writing)

    private fun finish(s: RunState) {
        set(s.copy(phase = Phase.SAVING, error = null))
        val result = compute(s)
        viewModelScope.launch {
            runCatching { repo.savePlacement(result, s.startedAt) }
                .onSuccess {
                    _result.value = result; set(_state.value.copy(phase = Phase.RESULT))
                    if (result.writingSample.isNotBlank()) evaluateWriting()
                }
                .onFailure { set(_state.value.copy(phase = Phase.RUNNING, error = "Enregistrement impossible : ${it.message}")) }
        }
    }

    private fun evaluateWriting() = viewModelScope.launch {
        _writingStatus.value = "Notation de votre courriel par le professeur IA…"
        _writingStatus.value = when (val r = repo.evaluateLatestWriting()) {
            null -> null
            is com.englishcoachai.core.ai.AiResult.Success -> r.value.level
                ?.let { "Expression écrite évaluée par l'IA : ${it.code}. ${r.value.rationaleFr}" }
                ?: "Courriel trop court pour estimer un niveau ; l'auto-évaluation est conservée."
            is com.englishcoachai.core.ai.AiResult.Failure ->
                "Notation par l'IA indisponible (serveur non connecté ou consentement non accordé) : l'auto-évaluation est conservée."
        }
    }

    fun retrySave() { if (_state.value.error != null) finish(_state.value) }

    private companion object { const val KEY = "placement_run" }
}
