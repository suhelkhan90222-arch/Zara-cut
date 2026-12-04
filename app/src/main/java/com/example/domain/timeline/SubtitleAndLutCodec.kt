package com.example.domain.timeline

import com.example.core.model.ColorGradingSpec
import com.example.core.model.FilterPreset
import com.example.core.model.MediaKind
import com.example.core.model.TextAnimationType
import com.example.core.model.TextClipStyle
import com.example.core.model.TimelineClip
import java.util.Locale
import java.util.UUID

object SubtitleAndLutCodec {

    private val srtTimeRegex = Regex(
        """(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})"""
    )
    private val assTimeRegex = Regex("""(\d+):(\d{2}):(\d{2})[.](\d{2})""")
    private val assTagRegex = Regex("""\{[^}]*\}""")
    private val htmlTagRegex = Regex("""</?[a-zA-Z][^>]*>""")

    fun parseSubtitles(content: String, fileName: String, trackId: String): Result<List<TimelineClip>> {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Subtitle file is empty."))
        }
        val lowerName = fileName.lowercase(Locale.US)
        val clips = if (lowerName.endsWith(".ass") || lowerName.endsWith(".ssa") || trimmed.contains("[Events]")) {
            parseAssInternal(trimmed, trackId)
        } else {
            parseSrtInternal(trimmed, trackId)
        }
        return if (clips.isEmpty()) {
            Result.failure(IllegalArgumentException("No valid subtitle entries found in $fileName."))
        } else {
            Result.success(clips)
        }
    }

    private fun parseSrtInternal(content: String, trackId: String): List<TimelineClip> {
        val blocks = content.replace("\r\n", "\n").split(Regex("\n\\s*\n"))
        val result = mutableListOf<TimelineClip>()
        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            val timeLineIndex = lines.indexOfFirst { srtTimeRegex.containsMatchIn(it) }
            if (timeLineIndex == -1) continue
            val match = srtTimeRegex.find(lines[timeLineIndex]) ?: continue
            val startMs = hmsToMs(
                match.groupValues[1].toLong(),
                match.groupValues[2].toLong(),
                match.groupValues[3].toLong(),
                match.groupValues[4].padEnd(3, '0').take(3).toLong()
            )
            val endMs = hmsToMs(
                match.groupValues[5].toLong(),
                match.groupValues[6].toLong(),
                match.groupValues[7].toLong(),
                match.groupValues[8].padEnd(3, '0').take(3).toLong()
            )
            val duration = (endMs - startMs).coerceAtLeast(250L)
            val textBody = lines.drop(timeLineIndex + 1)
                .joinToString("\n")
                .replace(htmlTagRegex, "")
                .trim()
            if (textBody.isEmpty()) continue

            result += buildCaptionClip(
                trackId = trackId,
                text = textBody,
                startMs = startMs,
                durationMs = duration
            )
        }
        return result.sortedBy { it.timelineStartMs }
    }

    private fun parseAssInternal(content: String, trackId: String): List<TimelineClip> {
        val lines = content.replace("\r\n", "\n").lines()
        var inEvents = false
        var startCol = 1
        var endCol = 2
        var textCol = 9
        val result = mutableListOf<TimelineClip>()

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.startsWith("[")) {
                inEvents = line.equals("[Events]", ignoreCase = true)
                continue
            }
            if (!inEvents) continue
            if (line.startsWith("Format:", ignoreCase = true)) {
                val cols = line.substringAfter(":").split(",").map { it.trim().lowercase(Locale.US) }
                cols.indexOf("start").takeIf { it >= 0 }?.let { startCol = it }
                cols.indexOf("end").takeIf { it >= 0 }?.let { endCol = it }
                cols.indexOf("text").takeIf { it >= 0 }?.let { textCol = it }
            } else if (line.startsWith("Dialogue:", ignoreCase = true)) {
                val payload = line.substringAfter(":").trimStart()
                val parts = payload.split(",", limit = textCol + 1)
                if (parts.size <= textCol) continue
                val startMs = parseAssTimeMs(parts[startCol].trim()) ?: continue
                val endMs = parseAssTimeMs(parts[endCol].trim()) ?: continue
                val duration = (endMs - startMs).coerceAtLeast(250L)
                val cleanText = parts[textCol]
                    .replace(assTagRegex, "")
                    .replace("\\N", "\n")
                    .replace("\\n", "\n")
                    .trim()
                if (cleanText.isEmpty()) continue
                result += buildCaptionClip(
                    trackId = trackId,
                    text = cleanText,
                    startMs = startMs,
                    durationMs = duration
                )
            }
        }
        return result.sortedBy { it.timelineStartMs }
    }

    fun exportSrt(clips: List<TimelineClip>): String {
        val sorted = selectCaptionOrTextClips(clips)
        return buildString {
            sorted.forEachIndexed { index, clip ->
                val text = clip.textStyle?.text ?: clip.displayName
                appendLine(index + 1)
                appendLine("${formatSrtTime(clip.timelineStartMs)} --> ${formatSrtTime(clip.timelineEndMs)}")
                appendLine(text)
                appendLine()
            }
        }.trimEnd() + "\n"
    }

    fun exportAss(clips: List<TimelineClip>, width: Int = 1080, height: Int = 1920): String {
        val sorted = selectCaptionOrTextClips(clips)
        return buildString {
            appendLine("[Script Info]")
            appendLine("Title: ZaraCut AI Captions")
            appendLine("ScriptType: v4.00+")
            appendLine("PlayResX: $width")
            appendLine("PlayResY: $height")
            appendLine()
            appendLine("[V4+ Styles]")
            appendLine("Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding")
            appendLine("Style: Default,Arial,54,&H00FFFFFF,&H0020D9D2,&H00140B09,&H80000000,-1,0,0,0,100,100,0,0,1,2,1,2,30,30,60,1")
            appendLine()
            appendLine("[Events]")
            appendLine("Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text")
            sorted.forEach { clip ->
                val text = (clip.textStyle?.text ?: clip.displayName).replace("\n", "\\N")
                appendLine("Dialogue: 0,${formatAssTime(clip.timelineStartMs)},${formatAssTime(clip.timelineEndMs)},Default,,0,0,0,,$text")
            }
        }
    }

    fun parseCubeLut(content: String, fileName: String): Result<ColorGradingSpec> {
        val lines = content.replace("\r\n", "\n").lines()
        var title = fileName.substringBeforeLast('.').ifBlank { "Custom LUT" }
        var size3d = 0
        var size1d = 0
        val triplets = mutableListOf<Triple<Float, Float, Float>>()

        for (rawLine in lines) {
            val line = rawLine.substringBefore("#").trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith("TITLE", ignoreCase = true) -> {
                    title = line.substringAfter(" ").trim().trim('"').ifBlank { title }
                }
                line.startsWith("LUT_3D_SIZE", ignoreCase = true) -> {
                    size3d = line.substringAfter(" ").trim().toIntOrNull() ?: 0
                }
                line.startsWith("LUT_1D_SIZE", ignoreCase = true) -> {
                    size1d = line.substringAfter(" ").trim().toIntOrNull() ?: 0
                }
                line.startsWith("DOMAIN_", ignoreCase = true) -> Unit
                else -> {
                    val parts = line.split(Regex("\\s+"))
                    if (parts.size >= 3) {
                        val r = parts[0].toFloatOrNull()
                        val g = parts[1].toFloatOrNull()
                        val b = parts[2].toFloatOrNull()
                        if (r != null && g != null && b != null) {
                            triplets += Triple(r.coerceIn(0f, 1.5f), g.coerceIn(0f, 1.5f), b.coerceIn(0f, 1.5f))
                        }
                    }
                }
            }
        }

        if (triplets.size < 2 || (size3d == 0 && size1d == 0 && triplets.size < 8)) {
            return Result.failure(IllegalArgumentException("Invalid or empty .cube LUT file."))
        }

        val first = triplets.first()
        val last = triplets.last()
        val mid = triplets[triplets.size / 2]

        // Derive normalized per-channel lift/offset and gain from black, mid, and white corners
        val offsetR = (first.first * 0.45f).coerceIn(-0.35f, 0.35f)
        val offsetG = (first.second * 0.45f).coerceIn(-0.35f, 0.35f)
        val offsetB = (first.third * 0.45f).coerceIn(-0.35f, 0.35f)

        val gainR = (((last.first - first.first) + (mid.first / 0.5f)) / 2f).coerceIn(0.55f, 1.55f)
        val gainG = (((last.second - first.second) + (mid.second / 0.5f)) / 2f).coerceIn(0.55f, 1.55f)
        val gainB = (((last.third - first.third) + (mid.third / 0.5f)) / 2f).coerceIn(0.55f, 1.55f)

        return Result.success(
            ColorGradingSpec(
                preset = FilterPreset.CUSTOM_LUT,
                lutName = title,
                lutGainR = gainR,
                lutGainG = gainG,
                lutGainB = gainB,
                lutOffsetR = offsetR,
                lutOffsetG = offsetG,
                lutOffsetB = offsetB
            )
        )
    }

    private fun selectCaptionOrTextClips(clips: List<TimelineClip>): List<TimelineClip> {
        val textClips = clips.filter { it.mediaKind == MediaKind.TEXT }.sortedBy { it.timelineStartMs }
        val captionsOnly = textClips.filter { it.textStyle?.isCaption == true }
        return captionsOnly.ifEmpty { textClips }
    }

    private fun buildCaptionClip(
        trackId: String,
        text: String,
        startMs: Long,
        durationMs: Long
    ): TimelineClip = TimelineClip(
        id = "clip_${UUID.randomUUID().toString().take(8)}",
        trackId = trackId,
        mediaUri = "text://caption",
        displayName = text.replace("\n", " ").take(28),
        mediaKind = MediaKind.TEXT,
        sourceDurationMs = durationMs,
        trimStartMs = 0L,
        trimEndMs = durationMs,
        timelineStartMs = startMs,
        offsetY = 0.28f,
        textStyle = TextClipStyle(
            text = text,
            fontSizeSp = 22f,
            backgroundColorArgb = 0xAA090B14,
            animation = TextAnimationType.KARAOKE,
            isCaption = true
        )
    )

    private fun hmsToMs(h: Long, m: Long, s: Long, ms: Long): Long =
        (((h * 3600L) + (m * 60L) + s) * 1000L) + ms

    private fun parseAssTimeMs(raw: String): Long? {
        val match = assTimeRegex.find(raw) ?: return null
        val h = match.groupValues[1].toLong()
        val m = match.groupValues[2].toLong()
        val s = match.groupValues[3].toLong()
        val cs = match.groupValues[4].toLong()
        return hmsToMs(h, m, s, cs * 10L)
    }

    private fun formatSrtTime(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val hours = clamped / 3_600_000L
        val mins = (clamped % 3_600_000L) / 60_000L
        val secs = (clamped % 60_000L) / 1_000L
        val millis = clamped % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, mins, secs, millis)
    }

    private fun formatAssTime(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val hours = clamped / 3_600_000L
        val mins = (clamped % 3_600_000L) / 60_000L
        val secs = (clamped % 60_000L) / 1_000L
        val cs = (clamped % 1_000L) / 10L
        return String.format(Locale.US, "%d:%02d:%02d.%02d", hours, mins, secs, cs)
    }
}
