package com.example.core.common

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
    fun formatDurationMs(durationMs: Long): String {
        val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatTimecodeWithFrames(durationMs: Long, fps: Int): String {
        val clampedMs = durationMs.coerceAtLeast(0L)
        val safeFps = fps.coerceAtLeast(1)
        val totalSeconds = clampedMs / 1000L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        val hours = totalSeconds / 3600L
        val frame = (((clampedMs % 1000L) * safeFps) / 1000L).toInt().coerceIn(0, safeFps - 1)
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d:%02d", hours, minutes, seconds, frame)
        } else {
            String.format(Locale.US, "%02d:%02d:%02d", minutes, seconds, frame)
        }
    }

    fun formatTimestamp(epochMs: Long): String {
        val diff = System.currentTimeMillis() - epochMs
        return when {
            diff < 60_000L -> "Just now"
            diff < 3_600_000L -> "${diff / 60_000L}m ago"
            diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
            else -> SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(epochMs))
        }
    }
}
