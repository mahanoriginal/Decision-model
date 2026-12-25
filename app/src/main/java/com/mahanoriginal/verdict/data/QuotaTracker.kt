package com.mahanoriginal.verdict.data

import android.content.Context
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class DailyQuotaSnapshot(
    val pacificDate: String,
    val structuringUsed: Int,
    val structuringLimit: Int = 500,
    val decisionsUsed: Int,
    val decisionsLimit: Int = 10_000,
    val transcribeUsed: Int,
    val transcribeLimit: Int = 300
)

class QuotaTracker(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val pacificZone = ZoneId.of("America/Los_Angeles")
    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    private fun currentPacificDay(): String =
        ZonedDateTime.now(pacificZone).format(dateFormatter)

    @Synchronized
    private fun ensureCurrentDay(): String {
        val today = currentPacificDay()
        val storedDay = prefs.getString(KEY_DAY, null)
        if (storedDay != today) {
            prefs.edit()
                .putString(KEY_DAY, today)
                .putInt(KEY_STRUCTURING, 0)
                .putInt(KEY_DECISIONS, 0)
                .putInt(KEY_TRANSCRIBE, 0)
                .apply()
        }
        return today
    }

    @Synchronized
    fun recordStructuringCall() {
        ensureCurrentDay()
        prefs.edit().putInt(KEY_STRUCTURING, prefs.getInt(KEY_STRUCTURING, 0) + 1).apply()
    }

    @Synchronized
    fun recordDecisionCall() {
        ensureCurrentDay()
        prefs.edit().putInt(KEY_DECISIONS, prefs.getInt(KEY_DECISIONS, 0) + 1).apply()
    }

    @Synchronized
    fun recordTranscribeCall() {
        ensureCurrentDay()
        prefs.edit().putInt(KEY_TRANSCRIBE, prefs.getInt(KEY_TRANSCRIBE, 0) + 1).apply()
    }

    @Synchronized
    fun snapshot(): DailyQuotaSnapshot {
        val day = ensureCurrentDay()
        return DailyQuotaSnapshot(
            pacificDate = day,
            structuringUsed = prefs.getInt(KEY_STRUCTURING, 0),
            decisionsUsed = prefs.getInt(KEY_DECISIONS, 0),
            transcribeUsed = prefs.getInt(KEY_TRANSCRIBE, 0)
        )
    }

    companion object {
        private const val PREFS_NAME = "verdict_daily_quotas"
        private const val KEY_DAY = "pacific_day"
        private const val KEY_STRUCTURING = "structuring_count"
        private const val KEY_DECISIONS = "decisions_count"
        private const val KEY_TRANSCRIBE = "transcribe_count"
    }
}
