package com.example.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ElapsedTimeFormatter {

    fun formatElapsedHhMmSs(
        activationEpochMillis: Long,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): String {
        if (activationEpochMillis <= 0L) return "00:00:00"
        val elapsedMillis = (nowEpochMillis - activationEpochMillis).coerceAtLeast(0L)
        val totalSeconds = elapsedMillis / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatDate(epochMillis: Long): String {
        if (epochMillis <= 0L) return "--"
        val formatter = SimpleDateFormat("dd MMM yyyy", Locale.US)
        return formatter.format(Date(epochMillis))
    }

    fun formatTime(epochMillis: Long): String {
        if (epochMillis <= 0L) return "--:--:--"
        val formatter = SimpleDateFormat("HH:mm:ss", Locale.US)
        return formatter.format(Date(epochMillis))
    }

    fun formatDateTime(epochMillis: Long): String {
        if (epochMillis <= 0L) return "Not connected yet"
        val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.US)
        return formatter.format(Date(epochMillis))
    }
}
