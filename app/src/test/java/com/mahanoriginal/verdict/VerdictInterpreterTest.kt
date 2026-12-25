package com.mahanoriginal.verdict

import com.mahanoriginal.verdict.domain.ChoiceOption
import com.mahanoriginal.verdict.domain.DecisionAnswer
import com.mahanoriginal.verdict.domain.DecisionQuestion
import com.mahanoriginal.verdict.domain.DecisionResponse
import com.mahanoriginal.verdict.domain.QuestionCriteria
import com.mahanoriginal.verdict.domain.QuestionRole
import com.mahanoriginal.verdict.domain.QuestionType
import com.mahanoriginal.verdict.domain.SemanticTone
import com.mahanoriginal.verdict.domain.StructuredPayload
import com.mahanoriginal.verdict.domain.VerdictInterpreter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerdictInterpreterTest {

    @Test
    fun closeCallAndMissingFact_triggersAmberCloseCallState() {
        val mainQ = DecisionQuestion(
            key = "main_decision",
            role = QuestionRole.MAIN,
            type = QuestionType.CHOICE,
            instructions = "Which offer should I pick?",
            criteria = QuestionCriteria(
                options = listOf(
                    ChoiceOption("accept_offer", "Take startup offer"),
                    ChoiceOption("stay_current", "Keep stable job"),
                    ChoiceOption("other", "Something else")
                )
            )
        )
        val payload = StructuredPayload(
            language = "en",
            title = "Job Offer",
            input = "Situation: Job choice.\nUnknowns or contradictions: Startup funding runway is unknown.",
            questions = listOf(mainQ)
        )
        val response = DecisionResponse(
            answers = mapOf(
                "main_decision" to DecisionAnswer(
                    type = QuestionType.CHOICE,
                    choice = "accept_offer",
                    probabilities = mapOf("accept_offer" to 0.48, "stay_current" to 0.44, "other" to 0.08),
                    confidence = 0.48
                )
            )
        )

        val summary = VerdictInterpreter.interpret(payload, response, isPersianUi = false)
        assertTrue(summary.isCloseCall)
        assertEquals("No clear winner", summary.headline)
        assertEquals(SemanticTone.AMBER_CAUTION, summary.tone)
        assertNotNull(summary.missingFactHint)
        assertTrue(summary.missingFactHint!!.contains("Startup funding runway"))
    }

    @Test
    fun blockedConstraintGate_producesConditionalVerdict() {
        val mainQ = DecisionQuestion(
            key = "main_decision",
            role = QuestionRole.MAIN,
            type = QuestionType.CHOICE,
            instructions = "Should I repair or replace?",
            criteria = QuestionCriteria(
                options = listOf(
                    ChoiceOption("replace", "Buy a replacement"),
                    ChoiceOption("repair", "Repair current unit"),
                    ChoiceOption("other", "Other")
                )
            )
        )
        val gateQ = DecisionQuestion(
            key = "budget_gate",
            role = QuestionRole.CONSTRAINT,
            type = QuestionType.NOUL,
            instructions = "Does the current budget cover replacement?",
            criteria = QuestionCriteria(trueDescription = "Enough cash", falseDescription = "Not enough cash")
        )
        val payload = StructuredPayload(language = "en", title = "Phone", input = "Tight budget", questions = listOf(mainQ, gateQ))
        val response = DecisionResponse(
            answers = mapOf(
                "main_decision" to DecisionAnswer(
                    type = QuestionType.CHOICE,
                    choice = "replace",
                    probabilities = mapOf("replace" to 0.72, "repair" to 0.22, "other" to 0.06),
                    confidence = 0.72
                ),
                "budget_gate" to DecisionAnswer(
                    type = QuestionType.NOUL,
                    noul = 0.28,
                    confidence = 0.72
                )
            )
        )

        val summary = VerdictInterpreter.interpret(payload, response, isPersianUi = false)
        assertFalse(summary.isCloseCall)
        assertTrue(summary.headline.contains("only if the gate holds"))
        assertEquals(SemanticTone.CORAL_NEGATIVE, summary.tone)
    }

    @Test
    fun scorePolarizedAndOtherFramingWarning_detectedAccurately() {
        val choiceQ = DecisionQuestion(
            key = "main_choice",
            role = QuestionRole.MAIN,
            type = QuestionType.CHOICE,
            instructions = "Choose path",
            criteria = QuestionCriteria(options = listOf(ChoiceOption("a", "A"), ChoiceOption("other", "Other")))
        )
        val scoreQ = DecisionQuestion(
            key = "risk_level",
            role = QuestionRole.RISK,
            type = QuestionType.SCORE,
            instructions = "Rate risk",
            criteria = QuestionCriteria(levels = listOf("Low", "Med", "High", "Critical"))
        )
        val payload = StructuredPayload(language = "en", title = "Risk", input = "Context", questions = listOf(choiceQ, scoreQ))
        val response = DecisionResponse(
            answers = mapOf(
                "main_choice" to DecisionAnswer(
                    type = QuestionType.CHOICE,
                    choice = "a",
                    probabilities = mapOf("a" to 0.65, "other" to 0.35),
                    confidence = 0.65
                ),
                "risk_level" to DecisionAnswer(
                    type = QuestionType.SCORE,
                    score = 1.5,
                    probabilities = mapOf("0" to 0.40, "1" to 0.10, "2" to 0.10, "3" to 0.40),
                    confidence = 0.50
                )
            )
        )

        val summary = VerdictInterpreter.interpret(payload, response, isPersianUi = false)
        assertTrue(summary.otherFramingWarning)
        val scoreInterp = summary.questionInterpretations.first { it.question.key == "risk_level" }
        assertTrue(scoreInterp.scorePolarizedWarning)
    }
}
