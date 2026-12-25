package com.mahanoriginal.verdict.domain

import java.util.Locale
import kotlin.math.roundToInt

enum class SemanticTone {
    LIME_WIN,
    TEAL_POSITIVE,
    AMBER_CAUTION,
    CORAL_NEGATIVE,
    NEUTRAL
}

data class QuestionInterpretation(
    val question: DecisionQuestion,
    val answer: DecisionAnswer,
    val headline: String,
    val label: String,
    val tone: SemanticTone,
    val isCloseCall: Boolean,
    val runnerUpLabel: String? = null,
    val runnerUpProb: Double? = null,
    val otherFramingWarning: Boolean = false,
    val scorePolarizedWarning: Boolean = false,
    val normalizedScore: Double? = null,
    val nearestLevelText: String? = null
)

data class CombinedVerdictSummary(
    val headline: String,
    val interpretationLine: String,
    val confidence: Double,
    val topProbability: Double,
    val isCloseCall: Boolean,
    val tone: SemanticTone,
    val gateNotes: List<String> = emptyList(),
    val qualifierNotes: List<String> = emptyList(),
    val missingFactHint: String? = null,
    val otherFramingWarning: Boolean = false,
    val questionInterpretations: List<QuestionInterpretation> = emptyList()
)

object VerdictInterpreter {

    fun interpret(
        payload: StructuredPayload,
        response: DecisionResponse,
        isPersianUi: Boolean
    ): CombinedVerdictSummary {
        val isFa = payload.language == "fa" || (payload.language == "mixed" && isPersianUi)
        val perQuestion = payload.questions.mapNotNull { q ->
            val ans = response.answers[q.key] ?: return@mapNotNull null
            interpretQuestion(q, ans, isFa)
        }

        if (perQuestion.isEmpty()) {
            return CombinedVerdictSummary(
                headline = if (isFa) "پاسخی دریافت نشد" else "No answers returned",
                interpretationLine = if (isFa) "مدل نتیجه‌ای برای این سوالات برنگرداند." else "The decision model returned no answers.",
                confidence = 0.0,
                topProbability = 0.0,
                isCloseCall = true,
                tone = SemanticTone.AMBER_CAUTION
            )
        }

        val mainItem = perQuestion.firstOrNull { it.question.role == QuestionRole.MAIN } ?: perQuestion.first()
        val constraintItems = perQuestion.filter { it.question.role == QuestionRole.CONSTRAINT && it.question.type == QuestionType.NOUL }
        val qualifierItems = perQuestion.filter { it.question.role == QuestionRole.RISK || it.question.role == QuestionRole.URGENCY }

        val gateNotes = mutableListOf<String>()
        var blockedByGate = false
        var unverifiedGate = false
        var primaryGateName: String? = null

        for (gate in constraintItems) {
            val p = gate.answer.noul ?: 0.5
            val shortQ = gate.question.instructions.take(64).trimEnd('?', '؟')
            when {
                p >= 0.65 -> {
                    gateNotes.add(
                        if (isFa) "شرط تایید شد (${pct(p)}): $shortQ"
                        else "Gate satisfied (${pct(p)}): $shortQ"
                    )
                }
                p >= 0.45 -> {
                    unverifiedGate = true
                    if (primaryGateName == null) primaryGateName = shortQ
                    gateNotes.add(
                        if (isFa) "پیش از اقدام بررسی شود (${pct(p)}): $shortQ"
                        else "Verify before acting (${pct(p)}): $shortQ"
                    )
                }
                else -> {
                    blockedByGate = true
                    if (primaryGateName == null) primaryGateName = shortQ
                    gateNotes.add(
                        if (isFa) "احتمال مانع در شرط (${pct(p)}): $shortQ"
                        else "Gate may block winner (${pct(p)}): $shortQ"
                    )
                }
            }
        }

        val qualifierNotes = mutableListOf<String>()
        for (qItem in qualifierItems) {
            val prefix = when (qItem.question.role) {
                QuestionRole.RISK -> if (isFa) "ریسک" else "Risk"
                QuestionRole.URGENCY -> if (isFa) "فوریت" else "Urgency"
                else -> ""
            }
            qualifierNotes.add("$prefix: ${qItem.label} (${qItem.headline})")
        }

        val topProb = when (mainItem.answer.type) {
            QuestionType.NOUL -> mainItem.answer.noul ?: mainItem.answer.confidence
            QuestionType.CHOICE -> mainItem.answer.probabilities.values.maxOrNull() ?: mainItem.answer.confidence
            QuestionType.SCORE -> mainItem.answer.confidence
        }

        val overallClose = mainItem.isCloseCall || mainItem.answer.confidence < 0.55
        val missingFact = if (overallClose || unverifiedGate || blockedByGate) {
            extractMissingFactFromInput(payload.input, isFa)
        } else null

        val headline = when {
            overallClose -> if (isFa) "برنده قطعی ندارد" else "No clear winner"
            blockedByGate && primaryGateName != null -> {
                if (isFa) "${mainItem.headline} — اما شرط «$primaryGateName» ممکن است مانع شود"
                else "${mainItem.headline}, but only if the gate holds"
            }
            unverifiedGate && primaryGateName != null -> {
                if (isFa) "${mainItem.headline} — مشروط به بررسی پیش‌نیازها"
                else "${mainItem.headline}, verify constraints first"
            }
            else -> mainItem.headline
        }

        val interpretationLine = when {
            overallClose -> {
                if (mainItem.runnerUpLabel != null) {
                    if (isFa) "رقابت نزدیک بین ${mainItem.headline} و ${mainItem.runnerUpLabel}. این برآورد مدل است، نه قطعیت."
                    else "Close call between ${mainItem.headline} and ${mainItem.runnerUpLabel}. Model judgment, not certainty."
                } else {
                    if (isFa) "این تصمیم نزدیک و نامطمئن است — به اطلاعات بیشتر نیاز دارد."
                    else "This is close — lean is weak, not certainty."
                }
            }
            blockedByGate -> if (isFa) "گزینه اصلی پیشتاز است، اما یک شرط کلیدی احتمالاً برقرار نیست."
            else "Main option leads, but a key constraint looks unfulfilled."
            mainItem.answer.confidence >= 0.80 -> if (isFa) "تمایل قوی مدل، نه تضمین قطعی." else "Strong lean, not certainty."
            mainItem.answer.confidence >= 0.65 -> if (isFa) "تمایل قابل توجه با کمی عدم قطعیت." else "Clear lean with room for judgment."
            else -> if (isFa) "تمایل ملایم — جزئیات و شرط‌ها را بسنجید." else "Moderate lean — weigh the constraints."
        }

        val tone = when {
            overallClose || unverifiedGate -> SemanticTone.AMBER_CAUTION
            blockedByGate -> SemanticTone.CORAL_NEGATIVE
            else -> mainItem.tone
        }

        return CombinedVerdictSummary(
            headline = headline,
            interpretationLine = interpretationLine,
            confidence = mainItem.answer.confidence,
            topProbability = topProb,
            isCloseCall = overallClose,
            tone = tone,
            gateNotes = gateNotes,
            qualifierNotes = qualifierNotes,
            missingFactHint = missingFact,
            otherFramingWarning = perQuestion.any { it.otherFramingWarning },
            questionInterpretations = perQuestion
        )
    }

    fun interpretQuestion(
        question: DecisionQuestion,
        answer: DecisionAnswer,
        isFa: Boolean
    ): QuestionInterpretation {
        return when (question.type) {
            QuestionType.NOUL -> interpretNoul(question, answer, isFa)
            QuestionType.CHOICE -> interpretChoice(question, answer, isFa)
            QuestionType.SCORE -> interpretScore(question, answer, isFa)
        }
    }

    private fun interpretNoul(
        question: DecisionQuestion,
        answer: DecisionAnswer,
        isFa: Boolean
    ): QuestionInterpretation {
        val p = (answer.noul ?: answer.probabilities["true"] ?: 0.5).coerceIn(0.0, 1.0)
        val (label, tone, isClose) = when {
            p >= 0.80 -> Triple(if (isFa) "بله قوی" else "Strong Yes", SemanticTone.TEAL_POSITIVE, false)
            p >= 0.65 -> Triple(if (isFa) "تمایل به بله" else "Lean Yes", SemanticTone.LIME_WIN, false)
            p >= 0.45 -> Triple(if (isFa) "نامشخص / نزدیک" else "Unresolved", SemanticTone.AMBER_CAUTION, true)
            p > 0.20 -> Triple(if (isFa) "تمایل به خیر" else "Lean No", SemanticTone.CORAL_NEGATIVE, false)
            else -> Triple(if (isFa) "خیر قوی" else "Strong No", SemanticTone.CORAL_NEGATIVE, false)
        }
        val headline = if (p >= 0.5) {
            if (isFa) "بله (${pct(p)})" else "Yes (${pct(p)})"
        } else {
            if (isFa) "خیر (${pct(1.0 - p)})" else "No (${pct(1.0 - p)})"
        }
        return QuestionInterpretation(
            question = question,
            answer = answer,
            headline = headline,
            label = label,
            tone = tone,
            isCloseCall = isClose || answer.confidence < 0.55
        )
    }

    private fun interpretChoice(
        question: DecisionQuestion,
        answer: DecisionAnswer,
        isFa: Boolean
    ): QuestionInterpretation {
        val sorted = answer.probabilities.entries.sortedByDescending { it.value }
        val winnerId = sorted.firstOrNull()?.key ?: answer.choice.orEmpty()
        val winnerProb = sorted.firstOrNull()?.value ?: answer.confidence
        val runnerUp = sorted.getOrNull(1)
        val margin = winnerProb - (runnerUp?.value ?: 0.0)
        val otherProb = answer.probabilities["other"] ?: 0.0
        val otherWarning = otherProb >= 0.25

        val displayWinner = formatOptionName(winnerId, question)
        val displayRunnerUp = runnerUp?.let { formatOptionName(it.key, question) }

        val (label, tone, isClose) = when {
            margin < 0.10 || winnerProb < 0.40 || answer.confidence < 0.55 ->
                Triple(if (isFa) "نزدیک / پراکنده" else "Close call", SemanticTone.AMBER_CAUTION, true)
            winnerProb >= 0.60 && margin >= 0.25 ->
                Triple(if (isFa) "برنده روشن" else "Clear winner", SemanticTone.LIME_WIN, false)
            winnerProb >= 0.45 && margin >= 0.10 ->
                Triple(if (isFa) "تمایل پیشتاز" else "Lean", SemanticTone.TEAL_POSITIVE, false)
            else ->
                Triple(if (isFa) "تمایل ملایم" else "Slight lean", SemanticTone.AMBER_CAUTION, margin < 0.10)
        }

        return QuestionInterpretation(
            question = question,
            answer = answer,
            headline = displayWinner,
            label = label,
            tone = tone,
            isCloseCall = isClose,
            runnerUpLabel = displayRunnerUp,
            runnerUpProb = runnerUp?.value,
            otherFramingWarning = otherWarning
        )
    }

    private fun interpretScore(
        question: DecisionQuestion,
        answer: DecisionAnswer,
        isFa: Boolean
    ): QuestionInterpretation {
        val levelsCount = maxOf(
            question.criteria.levels.size,
            answer.legend.size,
            answer.probabilities.size,
            2
        )
        val maxIndex = (levelsCount - 1).coerceAtLeast(1)
        val rawScore = (answer.score ?: 0.0).coerceIn(0.0, maxIndex.toDouble())
        val normalized = rawScore / maxIndex.toDouble()

        val pLow = answer.probabilities["0"] ?: 0.0
        val pHigh = answer.probabilities[maxIndex.toString()] ?: 0.0
        val polarized = pLow >= 0.25 && pHigh >= 0.25

        val (label, tone) = when {
            polarized -> Pair(if (isFa) "دوقطبی / نامطمئن" else "Polarized / uncertain", SemanticTone.AMBER_CAUTION)
            normalized < 0.25 -> Pair(if (isFa) "پایین" else "Low", SemanticTone.TEAL_POSITIVE)
            normalized < 0.50 -> Pair(if (isFa) "خفیف" else "Mild", SemanticTone.LIME_WIN)
            normalized < 0.75 -> Pair(if (isFa) "قابل توجه" else "Substantial", SemanticTone.AMBER_CAUTION)
            else -> Pair(if (isFa) "بالا" else "High", SemanticTone.CORAL_NEGATIVE)
        }

        val nearestIdx = rawScore.roundToInt().coerceIn(0, maxIndex)
        val nearestText = question.criteria.levels.getOrNull(nearestIdx)
            ?: answer.legend[nearestIdx.toString()]

        val headline = "${String.format(Locale.US, "%.1f", rawScore)} / $maxIndex"
        return QuestionInterpretation(
            question = question,
            answer = answer,
            headline = headline,
            label = label,
            tone = tone,
            isCloseCall = polarized || answer.confidence < 0.55,
            scorePolarizedWarning = polarized,
            normalizedScore = normalized,
            nearestLevelText = nearestText
        )
    }

    fun formatOptionName(id: String, question: DecisionQuestion): String {
        val opt = question.criteria.options.firstOrNull { it.id == id }
        val cleanId = id.replace('_', ' ').replaceFirstChar { it.uppercaseChar() }
        if (opt == null) return cleanId
        val hasPersian = opt.description.any { it in '؀'..'ۿ' }
        return if (hasPersian) {
            val snippet = opt.description.split(':', '؛', '.', '،').firstOrNull()?.trim().orEmpty()
            if (snippet.length in 2..36) snippet else opt.description.take(36)
        } else {
            cleanId
        }
    }

    fun extractMissingFactFromInput(input: String, isFa: Boolean): String? {
        val markers = listOf(
            "Unknowns or contradictions:",
            "Unknowns:",
            "مجهولات یا تناقض‌ها:",
            "مجهولات:",
            "نکات نامشخص:"
        )
        for (marker in markers) {
            val idx = input.indexOf(marker, ignoreCase = true)
            if (idx >= 0) {
                val tail = input.substring(idx + marker.length).trim()
                val firstLine = tail.lineSequence()
                    .map { it.trim().trimStart('-', '*', '•').trim() }
                    .firstOrNull { it.isNotBlank() }
                if (!firstLine.isNullOrBlank()) {
                    return firstLine.take(180)
                }
            }
        }
        return if (isFa) {
            "یک واقعیت یا عدد کلیدی درباره مهم‌ترین محدودیتت اضافه کن تا برآورد روشن‌تر شود."
        } else {
            "Clarifying one concrete constraint or unknown in your situation would sharpen this verdict."
        }
    }

    fun pct(v: Double): String = "${(v.coerceIn(0.0, 1.0) * 100.0).roundToInt()}%"
}
