package com.mahanoriginal.verdict

import android.app.Application
import com.mahanoriginal.verdict.data.QuotaTracker
import com.mahanoriginal.verdict.data.SecurePrefs
import com.mahanoriginal.verdict.data.VerdictRepository
import com.mahanoriginal.verdict.data.db.VerdictDatabase
import com.mahanoriginal.verdict.data.network.ConnectionTester
import com.mahanoriginal.verdict.data.network.GeminiDecisionsClient
import com.mahanoriginal.verdict.data.network.GeminiStructuringClient
import com.mahanoriginal.verdict.data.network.GeminiTranscribeClient
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class VerdictApplication : Application() {

    lateinit var repository: VerdictRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val httpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()

        val securePrefs = SecurePrefs(this)
        val quotaTracker = QuotaTracker(this)
        val db = VerdictDatabase.getInstance(this)
        val structuringClient = GeminiStructuringClient(httpClient)
        val decisionsClient = GeminiDecisionsClient(httpClient)
        val transcribeClient = GeminiTranscribeClient(httpClient)
        val connectionTester = ConnectionTester(httpClient, decisionsClient)

        repository = VerdictRepository(
            context = this,
            securePrefs = securePrefs,
            quotaTracker = quotaTracker,
            verdictDao = db.verdictDao(),
            structuringClient = structuringClient,
            decisionsClient = decisionsClient,
            transcribeClient = transcribeClient,
            connectionTester = connectionTester
        )
    }
}
