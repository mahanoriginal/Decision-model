package com.mahanoriginal.verdict.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "verdicts")
data class VerdictEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val createdAtMillis: Long,
    val title: String,
    val language: String,
    val rawRamble: String,
    val structuredInput: String,
    val questionsJson: String,
    val responseJson: String,
    val mainVerdictHeadline: String,
    val mainConfidence: Double,
    val questionCount: Int,
    val topProbability: Double,
    val isCloseCall: Boolean
)
