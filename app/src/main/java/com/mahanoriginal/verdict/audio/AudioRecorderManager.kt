package com.mahanoriginal.verdict.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import kotlin.math.min

class AudioRecorderManager(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var isPausedState: Boolean = false

    fun startRecording(): File {
        stopAndReleaseSilently()
        val cacheDir = File(context.cacheDir, "audio_cache").apply { mkdirs() }
        val file = File(cacheDir, "ramble_${System.currentTimeMillis()}.m4a")
        outputFile = file

        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(16000)
            setAudioChannels(1)
            setAudioEncodingBitRate(48000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        isPausedState = false
        return file
    }

    fun pauseRecording() {
        if (!isPausedState) {
            try { recorder?.pause(); isPausedState = true } catch (_: Exception) {}
        }
    }

    fun resumeRecording() {
        if (isPausedState) {
            try { recorder?.resume(); isPausedState = false } catch (_: Exception) {}
        }
    }

    fun readNormalizedAmplitude(): Float {
        if (isPausedState) return 0f
        val raw = try { recorder?.maxAmplitude ?: 0 } catch (_: Exception) { 0 }
        return min(1f, (raw / 18000f).coerceIn(0f, 1f))
    }

    fun stopRecording(): File? {
        val file = outputFile
        try { recorder?.stop() } catch (_: Exception) {} finally { stopAndReleaseSilently() }
        return file?.takeIf { it.exists() && it.length() > 0L }
    }

    fun cancelRecording() {
        val file = outputFile
        stopAndReleaseSilently()
        try { file?.delete() } catch (_: Exception) {}
        outputFile = null
    }

    private fun stopAndReleaseSilently() {
        try { recorder?.reset(); recorder?.release() } catch (_: Exception) {}
        recorder = null
        isPausedState = false
    }
}
