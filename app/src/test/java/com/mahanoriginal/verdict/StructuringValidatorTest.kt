package com.mahanoriginal.verdict

import com.mahanoriginal.verdict.domain.ForcedQuestionType
import com.mahanoriginal.verdict.domain.QuestionType
import com.mahanoriginal.verdict.domain.StructuringValidator
import com.mahanoriginal.verdict.domain.ValidationOutcome
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StructuringValidatorTest {

    @Test
    fun englishWorkedExample_validatesAndBuildsExactDecisionsContract() {
        val ramble = "remote job offer +20%, startup, lose stable job, rent monthly, 2 months savings, hate manager, answer by Friday"
        val rawModelJson = """
        ```json
        {
          "language": "en",
          "title": "Remote Startup Job Offer",
          "input": "Situation: Evaluating a remote startup job offer by Friday.\nFacts: Offer is +20% pay; current job is stable; monthly rent; 2 months savings.\nPreferences: Strongly dislikes current manager.\nUnknowns or contradictions: Startup funding runway is unknown.",
          "questions": [
            {
              "key": "Main Decision!",
              "role": "main",
              "type": "choice",
              "instructions": "Which course of action best fits this job offer before Friday?",
              "criteria": {
                "true_description": null,
                "false_description": null,
                "options": [
                  {"id": "accept_offer", "description": "Accept the remote startup offer for +20% pay"},
                  {"id": "stay_current", "description": "Decline and keep the stable current job"},
                  {"id": "negotiate_first", "description": "Negotiate terms or runway clarity before deciding"}
                ],
                "levels": []
              },
              "rationale": "Central decision among mutually exclusive actions."
            },
            {
              "key": "savings_gate",
              "role": "constraint",
              "type": "noul",
              "instructions": "Is 2 months of savings sufficient to absorb startup layoff risk with monthly rent?",
              "criteria": {
                "true_description": "Two months of runway adequately covers transition risk",
                "false_description": "Two months of savings is too thin for monthly rent exposure",
                "options": [],
                "levels": []
              },
              "rationale": "Checks hard financial safety buffer."
            },
            {
              "key": "downside_risk",
              "role": "risk",
              "type": "score",
              "instructions": "Rate the financial downside risk of switching to the startup.",
              "criteria": {
                "true_description": null,
                "false_description": null,
                "options": [],
                "levels": [
                  "Low: Minimal disruption and easy recovery",
                  "Moderate: Manageable short-term cash strain",
                  "High: Serious rent pressure if startup fails",
                  "Critical: Immediate inability to cover housing"
                ]
              },
              "rationale": "Quantifies degree of financial downside."
            }
          ]
        }
        ```
        """.trimIndent()

        val outcome = StructuringValidator.validateAndRepair(rawModelJson, ramble, ForcedQuestionType.AUTO)
        assertTrue(outcome is ValidationOutcome.Valid)
        val valid = outcome as ValidationOutcome.Valid

        // Key repaired & "other" automatically inserted
        assertEquals("main_decision", valid.payload.questions[0].key)
        assertTrue("main_decision" in valid.flags.repairedKeys)
        assertTrue("main_decision" in valid.flags.insertedOtherForKeys)
        assertTrue(valid.payload.questions[0].criteria.options.any { it.id == "other" })
        assertTrue(valid.flags.inventedNumbers.isEmpty())

        // Verify exact Decisions API JSON contract (no role/rationale/title/language leaked)
        val apiJson = StructuringValidator.buildDecisionsRequestJson(
            modelId = "gemini-decision-2",
            input = valid.payload.input,
            questions = valid.payload.questions
        )
        assertEquals("gemini-decision-2", apiJson["model"]?.jsonPrimitive?.content)
        val qMap = apiJson["questions"]!!.jsonObject
        val mainObj = qMap["main_decision"]!!.jsonObject
        assertEquals("choice", mainObj["type"]?.jsonPrimitive?.content)
        assertFalse(mainObj.containsKey("role"))
        assertFalse(mainObj.containsKey("rationale"))
        assertTrue(mainObj["criteria"]!!.jsonObject.containsKey("other"))

        val scoreObj = qMap["downside_risk"]!!.jsonObject
        assertEquals(4, scoreObj["criteria"]!!.jsonArray.size)
    }

    @Test
    fun persianWorkedExample_preservesPersianAndDetectsInventedNumbers() {
        val ramble = "باتری گوشیم داره می‌میره، تعمیرش مطمئن نیست درست شه، بودجه‌م محدوده ولی گوشی رو هر روز برای کار لازم دارم"
        val rawModelJson = """
        {
          "language": "fa",
          "title": "تعمیر یا خرید گوشی",
          "input": "موقعیت: باتری گوشی در حال خراب شدن است و گوشی برای کار روزانه حیاتی است. هزینه تقریبی ۵۰۰ دلار است.",
          "questions": [
            {
              "key": "main_decision",
              "role": "main",
              "type": "choice",
              "instructions": "بهترین اقدام برای مشکل باتری گوشی با بودجه محدود کدام است؟",
              "criteria": {
                "true_description": null,
                "false_description": null,
                "options": [
                  {"id": "repair", "description": "تعمیر باتری گوشی فعلی با ریسک نامطمئن"},
                  {"id": "buy_cheap", "description": "خرید یک گوشی ارزان‌قیمت جایگزین"},
                  {"id": "wait", "description": "صبر کردن و ادامه با گوشی فعلی فعلاً"},
                  {"id": "other", "description": "هر گزینه دیگری مثل قرض گرفتن گوشی موقت"}
                ],
                "levels": []
              },
              "rationale": "تصمیم اصلی بین مسیرهای جایگزین"
            }
          ]
        }
        """.trimIndent()

        val outcome = StructuringValidator.validateAndRepair(rawModelJson, ramble, ForcedQuestionType.AUTO)
        assertTrue(outcome is ValidationOutcome.Valid)
        val valid = outcome as ValidationOutcome.Valid
        assertEquals("fa", valid.payload.language)
        // Persian ۵۰۰ normalized to 500 and flagged as not present in original ramble
        assertTrue("500" in valid.flags.inventedNumbers)
    }

    @Test
    fun forcedTypeMismatch_requestsRetryInsteadOfSilentConversion() {
        val raw = """
        {
          "language": "en",
          "title": "Test",
          "input": "Situation: Quick test.",
          "questions": [
            {
              "key": "q1",
              "role": "main",
              "type": "choice",
              "instructions": "Which option should be chosen right now?",
              "criteria": {
                "true_description": null,
                "false_description": null,
                "options": [
                  {"id": "a", "description": "Option A"},
                  {"id": "other", "description": "Other"}
                ],
                "levels": []
              },
              "rationale": "Main"
            }
          ]
        }
        """.trimIndent()

        val outcome = StructuringValidator.validateAndRepair(raw, "test ramble", ForcedQuestionType.NOUL)
        assertTrue(outcome is ValidationOutcome.NeedsRetry)
    }

    @Test
    fun crossReferenceInQuestion_requestsRetry() {
        val raw = """
        {
          "language": "en",
          "title": "Test",
          "input": "Situation: Quick test.",
          "questions": [
            {
              "key": "q1",
              "role": "main",
              "type": "noul",
              "instructions": "Based on the previous question, should I proceed?",
              "criteria": {
                "true_description": "Yes proceed",
                "false_description": "No stop",
                "options": [],
                "levels": []
              },
              "rationale": "Check"
            }
          ]
        }
        """.trimIndent()

        val outcome = StructuringValidator.validateAndRepair(raw, "test ramble", ForcedQuestionType.AUTO)
        assertTrue(outcome is ValidationOutcome.NeedsRetry)
    }

    @Test
    fun choiceWithMoreThanEightOptions_requestsRetryNoTruncation() {
        val opts = (1..9).joinToString(",") { "{"id":"opt_$it","description":"Desc $it"}" }
        val raw = """
        {
          "language": "en",
          "title": "Many",
          "input": "Situation: Too many choices.",
          "questions": [
            {
              "key": "q1",
              "role": "main",
              "type": "choice",
              "instructions": "Which of these many options fits best?",
              "criteria": {
                "true_description": null,
                "false_description": null,
                "options": [$opts],
                "levels": []
              },
              "rationale": "Main"
            }
          ]
        }
        """.trimIndent()

        val outcome = StructuringValidator.validateAndRepair(raw, "many options", ForcedQuestionType.AUTO)
        assertTrue(outcome is ValidationOutcome.NeedsRetry)
    }
}
