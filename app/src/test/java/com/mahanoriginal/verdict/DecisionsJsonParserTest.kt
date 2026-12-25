package com.mahanoriginal.verdict

import com.mahanoriginal.verdict.data.network.DecisionsJsonParser
import com.mahanoriginal.verdict.domain.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Test

class DecisionsJsonParserTest {

    @Test
    fun parsesExactDecisionsApiResponse() {
        val sample = """
        {
          "answers": {
            "main_decision": {
              "type": "choice",
              "choice": "replace",
              "probabilities": {"replace": 0.62, "repair": 0.30, "other": 0.08},
              "confidence": 0.62
            },
            "is_urgent": {
              "type": "noul",
              "noul": 0.87,
              "confidence": 0.87
            },
            "risk_level": {
              "type": "score",
              "score": 1.84,
              "probabilities": {"0": 0.05, "1": 0.30, "2": 0.45, "3": 0.20},
              "legend": {"0": "Low", "1": "Medium", "2": "High", "3": "Critical"},
              "confidence": 0.71
            }
          },
          "usage": {
            "total_input_tokens": 812,
            "total_output_tokens": 0,
            "total_tokens": 812
          }
        }
        """.trimIndent()

        val parsed = DecisionsJsonParser.parse(sample, "gemini-decision-2", usedFallback = false)
        assertEquals(3, parsed.answers.size)
        assertEquals(QuestionType.CHOICE, parsed.answers["main_decision"]?.type)
        assertEquals(0.62, parsed.answers["main_decision"]?.probabilities?.get("replace") ?: 0.0, 1e-6)
        assertEquals(0.87, parsed.answers["is_urgent"]?.noul ?: 0.0, 1e-6)
        assertEquals(1.84, parsed.answers["risk_level"]?.score ?: 0.0, 1e-6)
        assertEquals(812, parsed.usage.totalTokens)
    }

    @Test
    fun handlesPartialMissingFieldsWithoutCrashing() {
        val weird = """{"answers":{"only_noul":{"noul":0.73},"broken":"ignore_me"}}"""
        val parsed = DecisionsJsonParser.parse(weird, "gemini-decision-1", usedFallback = true)
        assertEquals(1, parsed.answers.size)
        assertEquals(0.73, parsed.answers["only_noul"]?.noul ?: 0.0, 1e-6)
        assertEquals(true, parsed.usedFallbackModel)
    }
}
