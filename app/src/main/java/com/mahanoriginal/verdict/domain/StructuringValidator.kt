package com.mahanoriginal.verdict.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

sealed class ValidationOutcome {
    data class Valid(
        val payload: StructuredPayload,
        val flags: RepairFlags
    ) : ValidationOutcome()

    data class NeedsRetry(
        val reason: String,
        val requiresCompression: Boolean = false,
        val rawPayloadJson: String? = null
    ) : ValidationOutcome()
}

object StructuringValidator {

    private val KEY_REGEX = Regex("^[A-Za-z0-9_-]{1,64}$")
    private val OPTION_ID_REGEX = Regex("^[a-z0-9_]{1,64}$")
    private val CROSS_REF_PATTERNS = listOf(
        Regex("\\bprevious question\\b", RegexOption.IGNORE_CASE),
        Regex("\\babove question\\b", RegexOption.IGNORE_CASE),
        Regex("\\babove option\\b", RegexOption.IGNORE_CASE),
        Regex("\\bquestion\\s+[1-9]\\b", RegexOption.IGNORE_CASE),
        Regex("\\bearlier question\\b", RegexOption.IGNORE_CASE),
        Regex("\\bnext question\\b", RegexOption.IGNORE_CASE),
        Regex("\\bthe other question\\b", RegexOption.IGNORE_CASE),
        Regex("سوال\\s+قبلی"),
        Regex("پرسش\\s+قبلی"),
        Regex("گزینه\\s+بالا"),
        Regex("سوال\\s+[۱-۹1-9]")
    )
    private val NUMBER_TOKEN_REGEX = Regex("\\d+(?:[.,]\\d+)?")

    private val tolerantJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun stripMarkdownFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        val withoutStart = if (firstNewline >= 0) trimmed.substring(firstNewline + 1) else trimmed.removePrefix("```")
        return withoutStart.removeSuffix("```").trim()
    }

    fun validateAndRepair(
        rawJsonText: String,
        originalRamble: String,
        forcedType: ForcedQuestionType
    ): ValidationOutcome {
        val cleaned = stripMarkdownFences(rawJsonText)
        val root: JsonObject = try {
            tolerantJson.parseToJsonElement(cleaned).jsonObject
        } catch (e: Exception) {
            return ValidationOutcome.NeedsRetry(
                reason = "JSON parse error: ${e.message ?: "invalid JSON syntax"}. Return strict raw JSON only."
            )
        }

        val rawLang = root["language"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()
        val language = when (rawLang) {
            "fa", "en", "mixed" -> rawLang
            else -> detectDominantLanguage(originalRamble)
        }

        val input = root["input"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (input.isBlank()) {
            return ValidationOutcome.NeedsRetry("The 'input' field was empty. Provide a complete neutral summary of the ramble.")
        }

        if (wordCount(input) > 1200) {
            return ValidationOutcome.NeedsRetry(
                reason = "Input summary exceeded 1200 words (${wordCount(input)} words).",
                requiresCompression = true,
                rawPayloadJson = cleaned
            )
        }

        val title = root["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { fallbackTitle(originalRamble, language) }

        val rawQuestions = try {
            root["questions"]?.jsonArray
        } catch (_: Exception) {
            null
        }
        if (rawQuestions == null || rawQuestions.isEmpty()) {
            return ValidationOutcome.NeedsRetry("The 'questions' array must contain 1 to 10 questions.")
        }
        if (rawQuestions.size > 10) {
            return ValidationOutcome.NeedsRetry("Returned ${rawQuestions.size} questions; maximum allowed is 10.")
        }

        val repairedKeys = mutableListOf<String>()
        val insertedOtherForKeys = mutableListOf<String>()
        val usedKeys = mutableSetOf<String>()
        val validatedQuestions = mutableListOf<DecisionQuestion>()

        for ((index, element) in rawQuestions.withIndex()) {
            val qObj = try {
                element.jsonObject
            } catch (_: Exception) {
                return ValidationOutcome.NeedsRetry("Question at index $index is not a valid JSON object.")
            }

            val rawType = qObj["type"]?.jsonPrimitive?.contentOrNull
            val parsedType = QuestionType.fromApi(rawType)
                ?: return ValidationOutcome.NeedsRetry("Question #$index has invalid type '$rawType'. Use noul, choice, or score.")

            if (forcedType != ForcedQuestionType.AUTO && parsedType.apiValue != forcedType.promptValue) {
                return ValidationOutcome.NeedsRetry(
                    "User forced question type '${forcedType.promptValue}', but question #$index had type '${parsedType.apiValue}'. Every question must be '${forcedType.promptValue}'."
                )
            }

            val role = QuestionRole.fromApi(qObj["role"]?.jsonPrimitive?.contentOrNull)
            val instructions = qObj["instructions"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (wordCount(instructions) < 3) {
                return ValidationOutcome.NeedsRetry("Question #$index instructions must be a complete question of at least 3 words.")
            }

            if (containsCrossReference(instructions)) {
                return ValidationOutcome.NeedsRetry(
                    "Question #$index ('$instructions') references another question or option. Every question must be independently answerable from the input alone."
                )
            }

            val originalKey = qObj["key"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val sluggedKey = slugifyKey(originalKey.ifBlank { "question_${index + 1}" })
            val finalKey = deduplicateId(sluggedKey, usedKeys)
            if (finalKey != originalKey) {
                repairedKeys.add(finalKey)
            }
            usedKeys.add(finalKey)

            val rationale = qObj["rationale"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val criteriaObj = try {
                qObj["criteria"]?.jsonObject
            } catch (_: Exception) {
                null
            } ?: return ValidationOutcome.NeedsRetry("Question '$finalKey' is missing criteria object.")

            val criteria = when (parsedType) {
                QuestionType.NOUL -> {
                    val tDesc = criteriaObj["true_description"]?.takeUnless { it is JsonNull }
                        ?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val fDesc = criteriaObj["false_description"]?.takeUnless { it is JsonNull }
                        ?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (tDesc.isBlank() || fDesc.isBlank()) {
                        return ValidationOutcome.NeedsRetry(
                            "Noul question '$finalKey' requires both non-empty true_description and false_description."
                        )
                    }
                    if (containsCrossReference(tDesc) || containsCrossReference(fDesc)) {
                        return ValidationOutcome.NeedsRetry(
                            "Noul criteria for '$finalKey' references another question. Keep every question independent."
                        )
                    }
                    QuestionCriteria(
                        trueDescription = tDesc,
                        falseDescription = fDesc
                    )
                }

                QuestionType.CHOICE -> {
                    val rawOpts = try {
                        criteriaObj["options"]?.jsonArray
                    } catch (_: Exception) {
                        null
                    }
                    if (rawOpts == null || rawOpts.isEmpty()) {
                        return ValidationOutcome.NeedsRetry("Choice question '$finalKey' has no options.")
                    }
                    if (rawOpts.size > 8) {
                        return ValidationOutcome.NeedsRetry(
                            "Choice question '$finalKey' has ${rawOpts.size} options; maximum is 8 including 'other'. Consolidate options cleanly."
                        )
                    }
                    val usedOptIds = mutableSetOf<String>()
                    val parsedOptions = mutableListOf<ChoiceOption>()
                    for ((optIdx, optEl) in rawOpts.withIndex()) {
                        val optObj = try {
                            optEl.jsonObject
                        } catch (_: Exception) {
                            return ValidationOutcome.NeedsRetry("Choice option #$optIdx in '$finalKey' is malformed.")
                        }
                        val rawId = optObj["id"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                        val desc = optObj["description"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                        if (desc.isBlank()) {
                            return ValidationOutcome.NeedsRetry("Choice option '$rawId' in '$finalKey' has an empty description.")
                        }
                        if (containsCrossReference(desc)) {
                            return ValidationOutcome.NeedsRetry("Choice option '$rawId' in '$finalKey' references another question.")
                        }
                        val slugId = slugifyKey(rawId.ifBlank { "option_${optIdx + 1}" })
                        val dedupedId = deduplicateId(slugId, usedOptIds)
                        if (dedupedId != rawId) {
                            repairedKeys.add("$finalKey.$dedupedId")
                        }
                        usedOptIds.add(dedupedId)
                        parsedOptions.add(ChoiceOption(id = dedupedId, description = desc))
                    }

                    val hasOther = parsedOptions.any { it.id == "other" }
                    if (!hasOther) {
                        if (parsedOptions.size >= 8) {
                            return ValidationOutcome.NeedsRetry(
                                "Choice question '$finalKey' already has 8 options without an 'other' catch-all. Keep at most 7 options plus 'other'."
                            )
                        }
                        val otherDesc = if (language == "fa") {
                            "هر گزینه یا مسیر دیگری که در گزینه‌های بالا پوشش داده نشده است"
                        } else {
                            "Any other course of action not covered by the options above"
                        }
                        parsedOptions.add(ChoiceOption(id = "other", description = otherDesc))
                        insertedOtherForKeys.add(finalKey)
                    }

                    if (parsedOptions.size < 2) {
                        return ValidationOutcome.NeedsRetry("Choice question '$finalKey' requires at least 2 options.")
                    }

                    QuestionCriteria(options = parsedOptions)
                }

                QuestionType.SCORE -> {
                    val rawLevels = try {
                        criteriaObj["levels"]?.jsonArray
                    } catch (_: Exception) {
                        null
                    }
                    val levels = rawLevels?.mapNotNull {
                        it.jsonPrimitive.contentOrNull?.trim()?.takeIf { s -> s.isNotEmpty() }
                    }?.distinct().orEmpty()

                    if (levels.size < 2 || levels.size > 10) {
                        return ValidationOutcome.NeedsRetry(
                            "Score question '$finalKey' must have 3–5 distinct ordered levels (got ${levels.size})."
                        )
                    }
                    if (levels.any { containsCrossReference(it) }) {
                        return ValidationOutcome.NeedsRetry("Score levels in '$finalKey' reference another question.")
                    }
                    QuestionCriteria(levels = levels)
                }
            }

            validatedQuestions.add(
                DecisionQuestion(
                    key = finalKey,
                    role = role,
                    type = parsedType,
                    instructions = instructions,
                    criteria = criteria,
                    rationale = rationale,
                    confirmTwoLevels = false
                )
            )
        }

        val payload = StructuredPayload(
            language = language,
            title = title,
            input = input,
            questions = validatedQuestions
        )

        val inventedNumbers = findPayloadOnlyNumbers(originalRamble, payload)

        return ValidationOutcome.Valid(
            payload = payload,
            flags = RepairFlags(
                repairedKeys = repairedKeys.distinct(),
                insertedOtherForKeys = insertedOtherForKeys.distinct(),
                inventedNumbers = inventedNumbers
            )
        )
    }

    fun validateBeforeSubmit(
        input: String,
        questions: List<DecisionQuestion>,
        isPersianUi: Boolean
    ): Map<Int, List<String>> {
        val errorMap = mutableMapOf<Int, MutableList<String>>()
        fun addError(idx: Int, msg: String) {
            errorMap.getOrPut(idx) { mutableListOf() }.add(msg)
        }

        if (input.trim().isEmpty()) {
            addError(-1, if (isPersianUi) "متن خلاصه وضعیت نمی‌تواند خالی باشد." else "Situation context cannot be empty.")
        }
        if (questions.isEmpty()) {
            addError(-1, if (isPersianUi) "حداقل یک سوال اضافه کنید." else "Add at least one question.")
        }
        if (questions.size > 10) {
            addError(-1, if (isPersianUi) "حداکثر ۱۰ سوال مجاز است." else "Maximum 10 questions allowed per request.")
        }

        val seenKeys = mutableSetOf<String>()
        questions.forEachIndexed { idx, q ->
            val key = q.key.trim()
            if (!KEY_REGEX.matches(key)) {
                addError(idx, if (isPersianUi) "کلید سوال باید فقط حروف لاتین، عدد، _ یا - باشد." else "Question key must match A-Z, 0-9, _ or - (max 64 chars).")
            } else if (!seenKeys.add(key)) {
                addError(idx, if (isPersianUi) "کلید سوال تکراری است: $key" else "Duplicate question key: $key")
            }

            if (wordCount(q.instructions) < 2) {
                addError(idx, if (isPersianUi) "متن سوال کامل نیست." else "Question text is too short or empty.")
            }

            when (q.type) {
                QuestionType.NOUL -> {
                    if (q.criteria.trueDescription.isNullOrBlank()) {
                        addError(idx, if (isPersianUi) "توضیح «بله یعنی...» را وارد کنید." else "Describe what 'Yes' means.")
                    }
                    if (q.criteria.falseDescription.isNullOrBlank()) {
                        addError(idx, if (isPersianUi) "توضیح «خیر یعنی...» را وارد کنید." else "Describe what 'No' means.")
                    }
                }
                QuestionType.CHOICE -> {
                    val opts = q.criteria.options
                    if (opts.size < 2) {
                        addError(idx, if (isPersianUi) "سوال انتخابی حداقل ۲ گزینه می‌خواهد." else "Choice questions require at least 2 options.")
                    }
                    if (opts.size > 255) {
                        addError(idx, if (isPersianUi) "تعداد گزینه‌ها بیش از حد مجاز است." else "Too many options.")
                    }
                    val optIds = mutableSetOf<String>()
                    opts.forEach { opt ->
                        if (opt.id.isBlank() || !OPTION_ID_REGEX.matches(opt.id)) {
                            addError(idx, if (isPersianUi) "شناسه گزینه نامعتبر است: ${opt.id}" else "Invalid option ID: '${opt.id}' (use lowercase a-z, 0-9, _).")
                        } else if (!optIds.add(opt.id)) {
                            addError(idx, if (isPersianUi) "شناسه گزینه تکراری است: ${opt.id}" else "Duplicate option ID: '${opt.id}'.")
                        }
                        if (opt.description.isBlank()) {
                            addError(idx, if (isPersianUi) "توضیح گزینه «${opt.id}» خالی است." else "Option '${opt.id}' needs a description.")
                        }
                    }
                    if (opts.none { it.id == "other" }) {
                        addError(idx, if (isPersianUi) "گزینه «other» (سایر) را اضافه کنید." else "Include an 'other' catch-all option.")
                    }
                }
                QuestionType.SCORE -> {
                    val levels = q.criteria.levels.map { it.trim() }
                    if (levels.size < 2) {
                        addError(idx, if (isPersianUi) "حداقل ۲ سطح امتیاز لازم است." else "Score requires at least 2 levels (3–5 recommended).")
                    } else if (levels.size == 2 && !q.confirmTwoLevels) {
                        addError(idx, if (isPersianUi) "برای امتیاز ۲ سطحی تیک تایید را بزنید یا سطح سوم اضافه کنید." else "2-level score needs confirmation, or add a 3rd level.")
                    }
                    if (levels.any { it.isBlank() }) {
                        addError(idx, if (isPersianUi) "هیچ سطحی نباید خالی باشد." else "All score levels must have non-empty descriptions.")
                    }
                    if (levels.distinct().size != levels.size) {
                        addError(idx, if (isPersianUi) "سطوح امتیاز نباید تکراری باشند." else "Score levels must be distinct and ordered low → high.")
                    }
                }
            }
        }
        return errorMap
    }

    fun buildDecisionsRequestJson(
        modelId: String,
        input: String,
        questions: List<DecisionQuestion>
    ): JsonObject = buildJsonObject {
        put("model", modelId)
        put("input", input.trim())
        put("questions", buildJsonObject {
            for (q in questions) {
                put(q.key, buildJsonObject {
                    put("type", q.type.apiValue)
                    put("instructions", q.instructions.trim())
                    when (q.type) {
                        QuestionType.CHOICE -> {
                            put("criteria", buildJsonObject {
                                for (opt in q.criteria.options) {
                                    put(opt.id, opt.description.trim())
                                }
                            })
                        }
                        QuestionType.NOUL -> {
                            put("criteria", buildJsonObject {
                                put("true_description", q.criteria.trueDescription.orEmpty().trim())
                                put("false_description", q.criteria.falseDescription.orEmpty().trim())
                            })
                        }
                        QuestionType.SCORE -> {
                            put("criteria", buildJsonArray {
                                for (lvl in q.criteria.levels) {
                                    add(JsonPrimitive(lvl.trim()))
                                }
                            })
                        }
                    }
                })
            }
        })
    }

    fun convertQuestionType(
        question: DecisionQuestion,
        targetType: QuestionType,
        language: String
    ): DecisionQuestion {
        if (question.type == targetType) return question
        val isFa = language == "fa"
        val newCriteria = when (targetType) {
            QuestionType.NOUL -> QuestionCriteria(
                trueDescription = question.criteria.trueDescription?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "این گزاره با توجه به شرایط صادق است" else "The condition clearly holds given the facts",
                falseDescription = question.criteria.falseDescription?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "این گزاره صادق نیست یا شواهد کافی وجود ندارد" else "The condition does not hold or is blocked"
            )
            QuestionType.CHOICE -> {
                val existing = question.criteria.options.takeIf { it.size >= 2 }
                val opts = existing ?: listOf(
                    ChoiceOption(
                        id = "option_a",
                        description = if (isFa) "اقدام به گزینه اول با توجه به شرایط فعلی" else "Proceed with the primary option under current facts"
                    ),
                    ChoiceOption(
                        id = "option_b",
                        description = if (isFa) "توقف یا انتخاب مسیر جایگزین" else "Hold off or take the alternative path"
                    ),
                    ChoiceOption(
                        id = "other",
                        description = if (isFa) "هر مسیر دیگری خارج از گزینه‌های بالا" else "Any other approach not listed above"
                    )
                )
                QuestionCriteria(options = opts)
            }
            QuestionType.SCORE -> {
                val existing = question.criteria.levels.takeIf { it.size >= 3 }
                val levels = existing ?: if (isFa) {
                    listOf(
                        "پایین: اثر یا ریسک ناچیز و کاملاً قابل جبران",
                        "متوسط: اثر قابل توجه اما قابل مدیریت",
                        "بالا: اثر جدی و دشوار برای جبران",
                        "بحرانی: اثر شدید و غیرقابل قبول"
                    )
                } else {
                    listOf(
                        "Low: Minimal impact and easily reversible",
                        "Moderate: Noticeable trade-off but manageable",
                        "High: Significant downside and hard to reverse",
                        "Critical: Severe and unacceptable exposure"
                    )
                }
                QuestionCriteria(levels = levels)
            }
        }
        return question.copy(type = targetType, criteria = newCriteria, confirmTwoLevels = false)
    }

    fun normalizeDigits(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                '٫' -> sb.append('.')
                '٬' -> sb.append(',')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun extractNormalizedNumbers(text: String): Set<String> {
        val normalized = normalizeDigits(text)
        return NUMBER_TOKEN_REGEX.findAll(normalized)
            .map { it.value.replace(",", "").trimEnd('.') }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    fun findPayloadOnlyNumbers(ramble: String, payload: StructuredPayload): List<String> {
        val rambleNums = extractNormalizedNumbers(ramble)
        val payloadText = buildString {
            append(payload.input).append('\n')
            payload.questions.forEach { q ->
                append(q.instructions).append('\n')
                append(q.criteria.trueDescription.orEmpty()).append('\n')
                append(q.criteria.falseDescription.orEmpty()).append('\n')
                q.criteria.options.forEach { append(it.description).append('\n') }
                q.criteria.levels.forEach { append(it).append('\n') }
            }
        }
        val payloadNums = extractNormalizedNumbers(payloadText)
        return payloadNums.filter { num ->
            (num !in rambleNums && num.length >= 2) || (num !in rambleNums && num.contains('.'))
        }.sorted()
    }

    fun slugifyKey(raw: String): String {
        val normalized = normalizeDigits(raw.trim()).lowercase()
        val replaced = normalized.replace(Regex("[^a-z0-9_]+"), "_").trim('_')
        val nonEmpty = if (replaced.isEmpty()) "item" else replaced
        return nonEmpty.take(64)
    }

    fun deduplicateId(candidate: String, existing: Set<String>): String {
        if (candidate !in existing) return candidate
        var n = 2
        while (true) {
            val suffix = "_$n"
            val trimmed = candidate.take(64 - suffix.length) + suffix
            if (trimmed !in existing) return trimmed
            n++
        }
    }

    fun containsCrossReference(text: String): Boolean =
        CROSS_REF_PATTERNS.any { it.containsMatchIn(text) }

    fun wordCount(text: String): Int =
        text.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    fun detectDominantLanguage(text: String): String {
        var persianChars = 0
        var latinChars = 0
        for (ch in text) {
            when {
                ch in '؀'..'ۿ' || ch in 'ݐ'..'ݿ' -> persianChars++
                ch in 'A'..'Z' || ch in 'a'..'z' -> latinChars++
            }
        }
        return when {
            persianChars > 0 && latinChars == 0 -> "fa"
            persianChars > latinChars -> "fa"
            latinChars > 0 && persianChars == 0 -> "en"
            persianChars > 0 && latinChars > 0 -> if (persianChars * 2 >= latinChars) "fa" else "mixed"
            else -> "en"
        }
    }

    private fun fallbackTitle(ramble: String, language: String): String {
        val words = ramble.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(6)
        return if (words.isNotEmpty()) words.joinToString(" ")
        else if (language == "fa") "تصمیم جدید" else "New Decision"
    }
}
