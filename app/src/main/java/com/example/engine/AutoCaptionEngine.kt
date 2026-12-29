package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

data class WordTimestamp(
    val word: String,
    val startMs: Long,
    val endMs: Long
)

data class CaptionItem(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<WordTimestamp> = emptyList()
)

enum class CaptionAnimation {
    WORD_HIGHLIGHT,
    POP_IN,
    TYPEWRITER,
    CLASSIC
}

enum class CaptionFont(val displayName: String) {
    BOLD("Bold"),
    MONTSERRAT("Montserrat"),
    POPPINS("Poppins")
}

data class CaptionStyleConfig(
    val font: CaptionFont = CaptionFont.BOLD,
    val textColor: Color = Color.White,
    val highlightColor: Color = Color(0xFFFFD700), // Gold highlight
    val backgroundColor: Color = Color(0xAA000000), // Semi-transparent black box
    val showBackground: Boolean = true,
    val animation: CaptionAnimation = CaptionAnimation.WORD_HIGHLIGHT,
    val fontSizeSp: Float = 22f,
    val position: String = "Bottom", // "Top", "Center", "Bottom"
    val outlineEnabled: Boolean = false,
    val outlineColor: Color = Color.Black,
    val outlineWidthPx: Float = 4f
)

object AutoCaptionEngine {

    private val ENGLISH_TEMPLATES = listOf(
        "Welcome to StoryForge video studio",
        "Edit this draft subtitle to match your clip",
        "Customize timing, font, and color style",
        "Add keyframes or adjust animation presets",
        "Export burned-in subtitles or an SRT file",
        "Replace this placeholder line with real dialogue",
        "Tap any caption row to jump to its timestamp",
        "Offline draft template — no speech-to-text used"
    )

    private val URDU_ROMAN_TEMPLATES = listOf(
        "StoryForge me aapka khushamdeed",
        "Apni video ke mutabiq yeh draft text tabdeel karein",
        "Timing, font aur rang apni pasand se set karein",
        "Keyframe ya animation style apply karein",
        "Video ke sath captions ya SRT file export karein",
        "Asli dialogue likhne ke liye is line ko edit karein",
        "Timestamp par jane ke liye caption par tap karein",
        "Offline draft template — speech-to-text nahi chala"
    )

    private val PASHTO_TEMPLATES = listOf(
        "StoryForge ta harkaale wayo",
        "Da khpali video mutabiq da draft matan badal krai",
        "Wakh, font aw rang pa khpala khwakha set krai",
        "Keyframe ya animation style warkrai",
        "Captions ya SRT file export krai",
        "Da asli khabaro dapara da line edit krai",
        "Da timestamp dapara pa caption tap krai",
        "Offline draft template — speech-to-text nashwa"
    )

    /**
     * Honest flag indicating [generateCaptions] currently produces timed offline draft templates
     * (no on-device or cloud speech-to-text transcription is executed yet).
     */
    const val IS_TEMPLATE_DRAFT_MODE: Boolean = true

    /**
     * Generates timed offline draft caption templates aligned to [durationMs] for manual editing.
     * Executes immediately without simulated transcription delays.
     */
    suspend fun generateCaptions(
        context: Context,
        videoUri: Uri?,
        durationMs: Long,
        language: String = "English",
        onProgress: (Int) -> Unit
    ): List<CaptionItem> = withContext(Dispatchers.Default) {
        val totalDuration = if (durationMs <= 0) 15000L else durationMs
        val phraseDurationMs = 2800L
        val pauseDurationMs = 400L
        val chunkTotal = phraseDurationMs + pauseDurationMs

        val captionCount = ((totalDuration + chunkTotal - 1) / chunkTotal).toInt().coerceIn(1, 40)

        val templates = when (language.lowercase()) {
            "urdu roman", "urdu", "roman urdu" -> URDU_ROMAN_TEMPLATES
            "pashto", "pushto" -> PASHTO_TEMPLATES
            else -> ENGLISH_TEMPLATES
        }

        onProgress(100)

        val result = mutableListOf<CaptionItem>()
        var currentStart = 200L

        for (i in 0 until captionCount) {
            if (currentStart >= totalDuration) break

            val templateText = templates[i % templates.size]
            val end = (currentStart + phraseDurationMs).coerceAtMost(totalDuration)
            val wordsList = templateText.split(" ").filter { it.isNotBlank() }

            val wordCount = wordsList.size.coerceAtLeast(1)
            val wordDuration = (end - currentStart) / wordCount

            val wordTimestamps = wordsList.mapIndexed { index, word ->
                val wStart = currentStart + (index * wordDuration)
                val wEnd = if (index == wordCount - 1) end else wStart + wordDuration
                WordTimestamp(word = word, startMs = wStart, endMs = wEnd)
            }

            result.add(
                CaptionItem(
                    id = UUID.randomUUID().toString(),
                    startMs = currentStart,
                    endMs = end,
                    text = templateText,
                    words = wordTimestamps
                )
            )

            currentStart = end + pauseDurationMs
        }

        result
    }

    /**
     * Formats captions into standard SRT (SubRip) format text
     */
    fun formatToSrt(captions: List<CaptionItem>): String {
        val sb = StringBuilder()
        captions.sortedBy { it.startMs }.forEachIndexed { index, item ->
            sb.append("${index + 1}\n")
            sb.append("${formatSrtTime(item.startMs)} --> ${formatSrtTime(item.endMs)}\n")
            sb.append("${item.text.trim()}\n\n")
        }
        return sb.toString()
    }

    private fun formatSrtTime(ms: Long): String {
        val totalSeconds = ms / 1000
        val millis = ms % 1000
        val seconds = totalSeconds % 60
        val minutes = (totalSeconds / 60) % 60
        val hours = totalSeconds / 3600
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }

    /**
     * Parses standard SubRip (.srt) text into timed [CaptionItem] objects with word timestamps.
     */
    fun parseSrt(rawSrt: String): List<CaptionItem> {
        if (rawSrt.isBlank()) return emptyList()
        val normalized = rawSrt.replace("\r\n", "\n").replace("\r", "\n").trim()
        val blocks = normalized.split(Regex("\n\\s*\n"))
        val result = mutableListOf<CaptionItem>()
        val timeRegex = Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})""")

        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            val timingLineIdx = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
            if (timingLineIdx < 0) continue
            val match = timeRegex.find(lines[timingLineIdx]) ?: continue
            val startMs = parseSrtTimeParts(
                match.groupValues[1],
                match.groupValues[2],
                match.groupValues[3],
                match.groupValues[4]
            )
            val endMs = parseSrtTimeParts(
                match.groupValues[5],
                match.groupValues[6],
                match.groupValues[7],
                match.groupValues[8]
            ).coerceAtLeast(startMs + 200L)
            val textLines = lines.drop(timingLineIdx + 1)
            val captionText = textLines.joinToString(" ").trim()
            if (captionText.isBlank()) continue
            result.add(
                CaptionItem(
                    id = UUID.randomUUID().toString(),
                    startMs = startMs,
                    endMs = endMs,
                    text = captionText,
                    words = rebuildWordsForText(captionText, startMs, endMs)
                )
            )
        }
        return result.sortedBy { it.startMs }
    }

    private fun parseSrtTimeParts(h: String, m: String, s: String, ms: String): Long {
        val hours = h.toLongOrNull() ?: 0L
        val mins = m.toLongOrNull() ?: 0L
        val secs = s.toLongOrNull() ?: 0L
        val paddedMs = ms.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
        return (hours * 3600L + mins * 60L + secs) * 1000L + paddedMs
    }

    fun rebuildWordsForText(text: String, startMs: Long, endMs: Long): List<WordTimestamp> {
        val safeStart = startMs.coerceAtLeast(0L)
        val safeEnd = endMs.coerceAtLeast(safeStart + 100L)
        val wordsList = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (wordsList.isEmpty()) return emptyList()
        val totalDur = (safeEnd - safeStart).coerceAtLeast(wordsList.size.toLong())
        val perWord = totalDur / wordsList.size
        return wordsList.mapIndexed { idx, w ->
            val ws = safeStart + idx * perWord
            val we = if (idx == wordsList.lastIndex) safeEnd else ws + perWord
            WordTimestamp(word = w, startMs = ws, endMs = we)
        }
    }

    fun splitCaptionSegment(
        captions: List<CaptionItem>,
        targetId: String,
        splitAtMs: Long? = null
    ): List<CaptionItem> {
        val idx = captions.indexOfFirst { it.id == targetId }
        if (idx < 0) return captions
        val target = captions[idx]
        val dur = target.endMs - target.startMs
        if (dur < 400L) return captions

        val splitPoint = (splitAtMs ?: (target.startMs + dur / 2L))
            .coerceIn(target.startMs + 200L, target.endMs - 200L)

        val wordsList = target.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val (leftText, rightText) = if (wordsList.size >= 2) {
            val midWord = (wordsList.size / 2).coerceIn(1, wordsList.size - 1)
            wordsList.subList(0, midWord).joinToString(" ") to
                wordsList.subList(midWord, wordsList.size).joinToString(" ")
        } else {
            target.text to target.text
        }

        val left = target.copy(
            endMs = splitPoint,
            text = leftText,
            words = rebuildWordsForText(leftText, target.startMs, splitPoint)
        )
        val right = CaptionItem(
            id = UUID.randomUUID().toString(),
            startMs = splitPoint,
            endMs = target.endMs,
            text = rightText,
            words = rebuildWordsForText(rightText, splitPoint, target.endMs)
        )
        val mutable = captions.toMutableList()
        mutable[idx] = left
        mutable.add(idx + 1, right)
        return mutable
    }

    fun mergeCaptionWithNext(
        captions: List<CaptionItem>,
        targetId: String
    ): List<CaptionItem> {
        val sorted = captions.sortedBy { it.startMs }
        val idx = sorted.indexOfFirst { it.id == targetId }
        if (idx < 0 || idx >= sorted.lastIndex) return captions
        val first = sorted[idx]
        val next = sorted[idx + 1]
        val mergedText = listOf(first.text.trim(), next.text.trim()).filter { it.isNotEmpty() }.joinToString(" ")
        val mergedStart = minOf(first.startMs, next.startMs)
        val mergedEnd = maxOf(first.endMs, next.endMs)
        val merged = first.copy(
            startMs = mergedStart,
            endMs = mergedEnd,
            text = mergedText,
            words = rebuildWordsForText(mergedText, mergedStart, mergedEnd)
        )
        val out = sorted.toMutableList()
        out[idx] = merged
        out.removeAt(idx + 1)
        return out
    }

    fun updateCaptionTiming(
        captions: List<CaptionItem>,
        targetId: String,
        newStartMs: Long,
        newEndMs: Long,
        maxDurationMs: Long = Long.MAX_VALUE
    ): List<CaptionItem> {
        return captions.map { item ->
            if (item.id != targetId) item
            else {
                val safeStart = newStartMs.coerceIn(0L, (maxDurationMs - 200L).coerceAtLeast(0L))
                val safeEnd = newEndMs.coerceIn(safeStart + 200L, maxDurationMs.coerceAtLeast(safeStart + 200L))
                item.copy(
                    startMs = safeStart,
                    endMs = safeEnd,
                    words = rebuildWordsForText(item.text, safeStart, safeEnd)
                )
            }
        }.sortedBy { it.startMs }
    }

    /**
     * Exports SRT file to Downloads/StoryForge folder
     */
    suspend fun exportSrtFile(
        context: Context,
        captions: List<CaptionItem>,
        baseFileName: String = "StoryForge_Subtitles"
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val srtContent = formatToSrt(captions)
            val fileName = "${baseFileName}_${System.currentTimeMillis()}.srt"

            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/x-subrip")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/StoryForge")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }

            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Files.getContentUri("external")
            }

            val uri = context.contentResolver.insert(collection, contentValues)
            uri?.let { destUri ->
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    out.write(srtContent.toByteArray(Charsets.UTF_8))
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    context.contentResolver.update(destUri, contentValues, null, null)
                }
            }
            uri
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Computes a compact cache key representing the visual state of captions at [currentMs].
     * Returns null when no caption is active so callers can reuse the shared 1x1 empty bitmap.
     */
    fun captionCacheKey(
        captions: List<CaptionItem>,
        currentMs: Long,
        style: CaptionStyleConfig,
        width: Int,
        height: Int
    ): Any? {
        val active = captions.firstOrNull { currentMs in it.startMs..it.endMs } ?: return null
        val animToken = when (style.animation) {
            CaptionAnimation.WORD_HIGHLIGHT -> {
                val words = active.words
                words.indexOfFirst { currentMs in it.startMs..it.endMs }
            }
            CaptionAnimation.POP_IN -> {
                val progress = ((currentMs - active.startMs).toFloat() / 250f).coerceIn(0f, 1f)
                (progress * 20f).toInt()
            }
            CaptionAnimation.TYPEWRITER -> {
                val totalDuration = (active.endMs - active.startMs).coerceAtLeast(1L)
                val charProgress = ((currentMs - active.startMs).toFloat() / totalDuration).coerceIn(0f, 1f)
                (active.text.length * charProgress).toInt().coerceIn(0, active.text.length)
            }
            CaptionAnimation.CLASSIC -> 0
        }
        return listOf(active.id, active.text, animToken, style, width, height)
    }

    /**
     * Renders high-quality burning bitmap overlay of active captions for Media3 Transformer.
     * Reuses a tiny 1x1 transparent bitmap on inactive frames and scales typography to [width]x[height].
     */
    fun renderCaptionBitmap(
        captions: List<CaptionItem>,
        currentMs: Long,
        style: CaptionStyleConfig,
        width: Int = 1080,
        height: Int = 1920
    ): Bitmap {
        val safeWidth = width.coerceAtLeast(2)
        val safeHeight = height.coerceAtLeast(2)
        val activeCaption = captions.firstOrNull { currentMs in it.startMs..it.endMs }
            ?: return EmptyOverlayBitmapHolder.get()

        val bitmap = Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = (minOf(safeWidth, safeHeight) / 1080f).coerceIn(0.35f, 2f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.textColor.toArgb()
            textSize = when (style.font) {
                CaptionFont.BOLD -> 58f
                CaptionFont.MONTSERRAT -> 54f
                CaptionFont.POPPINS -> 52f
            } * scale
            typeface = when (style.font) {
                CaptionFont.BOLD -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                CaptionFont.MONTSERRAT -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                CaptionFont.POPPINS -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            textAlign = Paint.Align.CENTER
            setShadowLayer(8f * scale, 0f, 4f * scale, android.graphics.Color.BLACK)
        }

        val highlightPaint = Paint(paint).apply {
            color = style.highlightColor.toArgb()
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.backgroundColor.toArgb()
            this.style = Paint.Style.FILL
        }

        val targetY = when (style.position) {
            "Top" -> safeHeight * 0.18f
            "Center" -> safeHeight * 0.50f
            else -> safeHeight * 0.82f
        }

        val text = activeCaption.text
        val words = if (activeCaption.words.isNotEmpty()) activeCaption.words else {
            text.split(" ").map { WordTimestamp(it, activeCaption.startMs, activeCaption.endMs) }
        }

        // Draw background box if enabled
        if (style.showBackground) {
            val textWidth = paint.measureText(text)
            val paddingH = 36f * scale
            val paddingV = 20f * scale
            val boxRect = RectF(
                (safeWidth / 2f) - (textWidth / 2f) - paddingH,
                targetY - paint.textSize - paddingV,
                (safeWidth / 2f) + (textWidth / 2f) + paddingH,
                targetY + paddingV
            )
            canvas.drawRoundRect(boxRect, 20f * scale, 20f * scale, bgPaint)
        }

        val outlinePaint = if (style.outlineEnabled && style.outlineWidthPx > 0.2f) {
            Paint(paint).apply {
                this.style = Paint.Style.STROKE
                strokeWidth = style.outlineWidthPx * 2f * scale
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = style.outlineColor.toArgb()
                clearShadowLayer()
            }
        } else {
            null
        }

        // Draw text with selected animation effect
        when (style.animation) {
            CaptionAnimation.WORD_HIGHLIGHT -> {
                var currentX = (safeWidth / 2f) - (paint.measureText(text) / 2f)
                words.forEach { wordItem ->
                    val isCurrent = currentMs in wordItem.startMs..wordItem.endMs
                    val wordWithSpace = "${wordItem.word} "
                    val wordPaint = if (isCurrent) highlightPaint else paint
                    val wordCx = currentX + (paint.measureText(wordItem.word) / 2f)
                    outlinePaint?.let { canvas.drawText(wordItem.word, wordCx, targetY, it) }
                    canvas.drawText(wordItem.word, wordCx, targetY, wordPaint)
                    currentX += paint.measureText(wordWithSpace)
                }
            }
            CaptionAnimation.POP_IN -> {
                val progress = ((currentMs - activeCaption.startMs).toFloat() / 250f).coerceIn(0f, 1f)
                val popScale = 0.8f + (0.2f * progress)
                canvas.save()
                canvas.scale(popScale, popScale, safeWidth / 2f, targetY)
                outlinePaint?.let { canvas.drawText(text, safeWidth / 2f, targetY, it) }
                canvas.drawText(text, safeWidth / 2f, targetY, highlightPaint)
                canvas.restore()
            }
            CaptionAnimation.TYPEWRITER -> {
                val totalDuration = (activeCaption.endMs - activeCaption.startMs).coerceAtLeast(1)
                val charProgress = ((currentMs - activeCaption.startMs).toFloat() / totalDuration).coerceIn(0f, 1f)
                val charCount = (text.length * charProgress).toInt().coerceIn(0, text.length)
                val visibleText = text.substring(0, charCount)
                outlinePaint?.let { canvas.drawText(visibleText, safeWidth / 2f, targetY, it) }
                canvas.drawText(visibleText, safeWidth / 2f, targetY, highlightPaint)
            }
            CaptionAnimation.CLASSIC -> {
                outlinePaint?.let { canvas.drawText(text, safeWidth / 2f, targetY, it) }
                canvas.drawText(text, safeWidth / 2f, targetY, paint)
            }
        }

        return bitmap
    }
}
