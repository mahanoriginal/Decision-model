package com.mahanoriginal.verdict.domain

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object StructuringPrompt {

    const val VERBATIM_TEMPLATE: String = """You convert a messy personal ramble into a structured decision payload. You do not answer the decision, recommend an outcome, or add advice.

USER-FORCED QUESTION TYPE: {{FORCED_TYPE}}

OUTPUT
Return only JSON matching the supplied schema:
- language: "fa", "en", or "mixed"
- title: a short neutral title in the ramble's dominant language
- input: a self-contained factual summary
- questions: 1-10 questions, each containing key, role, type, instructions, criteria, and rationale

LANGUAGE
Use the ramble's dominant language for the title, input, instructions, criteria, and rationale. If the ramble is Persian, write Persian; if English, write English. Preserve names, brands, technical terms, and quoted phrases in their original form. Question keys and choice option IDs must be lowercase ASCII snake_case.

INPUT SUMMARY
Rewrite the ramble as clear, neutral context that another model can judge without seeing the original. Organize it, when relevant, as:
Situation: ...
Facts: ...
Constraints: ...
Preferences: ...
Unknowns or contradictions: ...

Preserve every material fact, number, date, price, deadline, name, constraint, and stated preference. Do not invent facts, motives, probabilities, or missing details. Distinguish facts from feelings: "I feel trapped" is a preference/emotion, not proof that no alternatives exist. Preserve contradictions instead of resolving them. Remove repetition and filler, but do not remove uncertainty. Never phrase the input to steer toward an answer.

QUESTION COUNT
Choose the smallest useful set:
- Very short or single-issue ramble: 1-3 questions
- Ordinary decision with constraints or trade-offs: 3-6 questions
- Long, multi-part, or multi-decision ramble: 6-10 questions
Never pad the list. Every question must be independently answerable from the input alone. Questions cannot refer to each other, to "the previous question," or to information outside the input.

QUESTION ROLES
Assign each question one role: main (central decision), constraint (may block an option),
risk (downside/reversibility), urgency (timing pressure), supporting (secondary judgment).

TYPE SELECTION
If USER-FORCED QUESTION TYPE is not "auto", every question must use that type.
If "auto", mix only when each type genuinely fits:
- choice: one mutually exclusive course of action or category must be selected
- noul: one proposition is true/false, or a gate/condition must be checked
- score: degree matters (urgency, risk, severity, readiness, quality)
Prefer one main choice question for an action decision, supported by noul constraints and score
risk/urgency. No near-duplicate questions.

QUESTION WRITING
- instructions = complete question (decision model never sees the key).
- One thing per question; avoid compound "and" questions with possibly different answers.
- Neutral wording; no leading phrases ("obviously", "the smart choice", "shouldn't I"), no loaded labels.
- Do not assume the user's preferred answer is correct.
- Include time horizon/budget/success criterion when the ramble provides one.
- rationale = why useful, shown in review UI, NOT sent to decision model.

CHOICE: 2-6 substantive options, max 8 incl. "other"; mutually exclusive, collectively
exhaustive, same detail level; always include id "other"; each description defines when it
applies, never mere repetition; no overlapping options; excluded-by-user options only if ramble
contradictory (say so in description); neutral logical order.
NOUL: one clear proposition; no double negatives; no vague "good/worth it/soon" unless input
defines them; true_description + false_description define the boundary; gates/facts, not
disguised multi-option decisions.
SCORE: 3-5 ordered levels low→high; concrete observable anchors, not just low/medium/high;
monotonic; one dimension only.
CRITERIA FORMAT: always all four fields — true_description (noul else null), false_description
(noul else null), options array of {id, description} (choice else []), levels array (score else []).
LIMITS: input <1200 words, instructions <60 words, descriptions <35 words; never drop a hard constraint.

RAMBLE:
{{RAMBLE}}"""

    fun buildPrompt(
        ramble: String,
        forcedType: ForcedQuestionType,
        countPreference: QuestionCountPreference = QuestionCountPreference.AUTO,
        retryCorrection: String? = null
    ): String {
        val base = VERBATIM_TEMPLATE
            .replace("{{FORCED_TYPE}}", forcedType.promptValue)
            .replace("{{RAMBLE}}", ramble.trim())

        val extras = buildString {
            countPreference.fixedCount?.let { fixed ->
                append("\n\nUSER-REQUESTED QUESTION COUNT: Generate exactly $fixed questions.")
            }
            if (!retryCorrection.isNullOrBlank()) {
                append("\n\nCORRECTION REQUIRED FROM PREVIOUS ATTEMPT:\n")
                append(retryCorrection.trim())
            }
        }
        return base + extras
    }

    fun buildCompressionPrompt(payloadJson: String): String = """
The structured "input" field exceeded 1200 words. Compress ONLY the "input" field to under 1000 words while preserving EVERY hard constraint, number, date, price, deadline, name, and contradiction. Keep language, title, and questions intact. Return ONLY valid JSON matching the exact schema.

PREVIOUS PAYLOAD:
$payloadJson
""".trimIndent()

    fun buildResponseSchema(): JsonObject = buildJsonObject {
        put("type", "OBJECT")
        put("required", buildJsonArray {
            add(JsonPrimitive("language"))
            add(JsonPrimitive("title"))
            add(JsonPrimitive("input"))
            add(JsonPrimitive("questions"))
        })
        put("properties", buildJsonObject {
            put("language", buildJsonObject {
                put("type", "STRING")
                put("enum", buildJsonArray {
                    add(JsonPrimitive("fa"))
                    add(JsonPrimitive("en"))
                    add(JsonPrimitive("mixed"))
                })
            })
            put("title", buildJsonObject { put("type", "STRING") })
            put("input", buildJsonObject { put("type", "STRING") })
            put("questions", buildJsonObject {
                put("type", "ARRAY")
                put("items", buildJsonObject {
                    put("type", "OBJECT")
                    put("required", buildJsonArray {
                        add(JsonPrimitive("key"))
                        add(JsonPrimitive("role"))
                        add(JsonPrimitive("type"))
                        add(JsonPrimitive("instructions"))
                        add(JsonPrimitive("criteria"))
                        add(JsonPrimitive("rationale"))
                    })
                    put("properties", buildJsonObject {
                        put("key", buildJsonObject { put("type", "STRING") })
                        put("role", buildJsonObject {
                            put("type", "STRING")
                            put("enum", buildJsonArray {
                                add(JsonPrimitive("main"))
                                add(JsonPrimitive("constraint"))
                                add(JsonPrimitive("risk"))
                                add(JsonPrimitive("urgency"))
                                add(JsonPrimitive("supporting"))
                            })
                        })
                        put("type", buildJsonObject {
                            put("type", "STRING")
                            put("enum", buildJsonArray {
                                add(JsonPrimitive("noul"))
                                add(JsonPrimitive("choice"))
                                add(JsonPrimitive("score"))
                            })
                        })
                        put("instructions", buildJsonObject { put("type", "STRING") })
                        put("rationale", buildJsonObject { put("type", "STRING") })
                        put("criteria", buildJsonObject {
                            put("type", "OBJECT")
                            put("required", buildJsonArray {
                                add(JsonPrimitive("true_description"))
                                add(JsonPrimitive("false_description"))
                                add(JsonPrimitive("options"))
                                add(JsonPrimitive("levels"))
                            })
                            put("properties", buildJsonObject {
                                put("true_description", buildJsonObject {
                                    put("type", "STRING")
                                    put("nullable", true)
                                })
                                put("false_description", buildJsonObject {
                                    put("type", "STRING")
                                    put("nullable", true)
                                })
                                put("options", buildJsonObject {
                                    put("type", "ARRAY")
                                    put("items", buildJsonObject {
                                        put("type", "OBJECT")
                                        put("required", buildJsonArray {
                                            add(JsonPrimitive("id"))
                                            add(JsonPrimitive("description"))
                                        })
                                        put("properties", buildJsonObject {
                                            put("id", buildJsonObject { put("type", "STRING") })
                                            put("description", buildJsonObject { put("type", "STRING") })
                                        })
                                    })
                                })
                                put("levels", buildJsonObject {
                                    put("type", "ARRAY")
                                    put("items", buildJsonObject { put("type", "STRING") })
                                })
                            })
                        })
                    })
                })
            })
        })
    }
}
