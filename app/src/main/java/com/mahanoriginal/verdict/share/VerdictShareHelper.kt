package com.mahanoriginal.verdict.share

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.mahanoriginal.verdict.domain.CombinedVerdictSummary
import com.mahanoriginal.verdict.domain.QuestionType
import com.mahanoriginal.verdict.domain.SemanticTone
import com.mahanoriginal.verdict.domain.VerdictInterpreter
import com.mahanoriginal.verdict.domain.VerdictRecord
import java.io.File
import java.io.FileOutputStream

object VerdictShareHelper {

    fun buildTextSummary(
        record: VerdictRecord,
        summary: CombinedVerdictSummary,
        isFa: Boolean
    ): String = buildString {
        appendLine("VERDICT — ${record.title}")
        appendLine()
        appendLine(
            if (isFa) "جمع‌بندی: ${summary.headline} (اطمینان مدل: ${VerdictInterpreter.pct(summary.confidence)})"
            else "Verdict: ${summary.headline} (Confidence: ${VerdictInterpreter.pct(summary.confidence)})"
        )
        appendLine(summary.interpretationLine)
        if (summary.gateNotes.isNotEmpty()) {
            appendLine()
            summary.gateNotes.forEach { appendLine("• $it") }
        }
        appendLine()
        summary.questionInterpretations.forEachIndexed { i, item ->
            appendLine("${i + 1}. ${item.question.instructions}")
            when (item.answer.type) {
                QuestionType.NOUL -> {
                    val p = item.answer.noul ?: 0.5
                    appendLine("   -> ${item.label} (Yes ${VerdictInterpreter.pct(p)} / No ${VerdictInterpreter.pct(1.0 - p)})")
                }
                QuestionType.CHOICE -> {
                    item.answer.probabilities.entries.sortedByDescending { it.value }.take(4).forEach { (id, prob) ->
                        appendLine("   - ${VerdictInterpreter.formatOptionName(id, item.question)}: ${VerdictInterpreter.pct(prob)}")
                    }
                }
                QuestionType.SCORE -> {
                    appendLine("   -> ${item.headline} (${item.label})")
                    item.nearestLevelText?.let { appendLine("   $it") }
                }
            }
        }
        appendLine()
        append("Model: ${record.response.modelUsed} • Verdict App")
    }

    fun copySummaryToClipboard(context: Context, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("Verdict Summary", text))
    }

    fun shareText(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share Verdict"))
    }

    fun shareVerdictCardImage(
        context: Context,
        record: VerdictRecord,
        summary: CombinedVerdictSummary
    ) {
        val bmp = renderVerdictCardBitmap(record, summary)
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "verdict_${record.id}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
        bmp.recycle()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Verdict Card"))
    }

    private fun renderVerdictCardBitmap(
        record: VerdictRecord,
        summary: CombinedVerdictSummary
    ): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val ink = Color.parseColor("#0D0F0C")
        val cardBg = Color.parseColor("#1E221D")
        val borderCol = Color.parseColor("#2C322B")
        val bone = Color.parseColor("#F2EFE6")
        val secondary = Color.parseColor("#A8ADA2")
        val muted = Color.parseColor("#747B70")
        val lime = Color.parseColor("#C6F135")
        val amber = Color.parseColor("#FFB84D")
        val coral = Color.parseColor("#FF6B57")
        val teal = Color.parseColor("#39D0B2")
        val track = Color.parseColor("#2A2F29")

        val accent = when (summary.tone) {
            SemanticTone.LIME_WIN -> lime
            SemanticTone.TEAL_POSITIVE -> teal
            SemanticTone.AMBER_CAUTION -> amber
            SemanticTone.CORAL_NEGATIVE -> coral
            SemanticTone.NEUTRAL -> bone
        }

        canvas.drawColor(ink)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val padding = 72f

        paint.color = lime
        paint.textSize = 36f
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        paint.letterSpacing = 0.14f
        canvas.drawText("VERDICT", padding, 112f, paint)

        paint.color = muted
        paint.textSize = 24f
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        paint.letterSpacing = 0.04f
        canvas.drawText("RAMBLE. REVIEW. DECIDE.", padding, 152f, paint)

        val heroRect = RectF(padding, 196f, width - padding, 560f)
        paint.color = cardBg
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(heroRect, 40f, 40f, paint)
        paint.color = accent
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        canvas.drawRoundRect(heroRect, 40f, 40f, paint)
        paint.style = Paint.Style.FILL

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondary; textSize = 30f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        drawMultiline(canvas, record.title, titlePaint, (width - padding * 2 - 80).toInt(), padding + 40f, 236f, 2)

        val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bone; textSize = 54f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        drawMultiline(canvas, summary.headline, headlinePaint, (width - padding * 2 - 80).toInt(), padding + 40f, 326f, 2)

        paint.color = accent
        paint.textSize = 30f
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        canvas.drawText("CONFIDENCE ${VerdictInterpreter.pct(summary.confidence)}", padding + 40f, 514f, paint)

        var y = 620f
        val barWidth = width - padding * 2
        summary.questionInterpretations.take(4).forEach { item ->
            val qPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bone; textSize = 28f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val qHeight = drawMultiline(canvas, item.question.instructions, qPaint, barWidth.toInt(), padding, y, 2)
            y += qHeight + 16f

            val ratio = when (item.answer.type) {
                QuestionType.NOUL -> (item.answer.noul ?: 0.5).toFloat()
                QuestionType.CHOICE -> (item.answer.probabilities.values.maxOrNull() ?: item.answer.confidence).toFloat()
                QuestionType.SCORE -> (item.normalizedScore ?: item.answer.confidence).toFloat()
            }.coerceIn(0f, 1f)

            paint.color = track
            canvas.drawRoundRect(RectF(padding, y, padding + barWidth, y + 26f), 13f, 13f, paint)
            paint.color = when (item.tone) {
                SemanticTone.LIME_WIN -> lime
                SemanticTone.TEAL_POSITIVE -> teal
                SemanticTone.AMBER_CAUTION -> amber
                SemanticTone.CORAL_NEGATIVE -> coral
                SemanticTone.NEUTRAL -> bone
            }
            canvas.drawRoundRect(RectF(padding, y, padding + maxOf(26f, barWidth * ratio), y + 26f), 13f, 13f, paint)
            y += 56f

            paint.color = secondary
            paint.textSize = 24f
            paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            canvas.drawText("${item.headline}  •  ${item.label}", padding, y, paint)
            y += 46f

            paint.color = borderCol
            canvas.drawLine(padding, y - 14f, width - padding, y - 14f, paint)
        }

        paint.color = muted
        paint.textSize = 22f
        canvas.drawText("Model: ${record.response.modelUsed}  •  Probability judgment, not guarantee", padding, height - 64f, paint)

        return bitmap
    }

    private fun drawMultiline(canvas: Canvas, text: String, paint: TextPaint, maxWidth: Int, x: Float, y: Float, maxLines: Int): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth.coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(maxLines)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }
}
