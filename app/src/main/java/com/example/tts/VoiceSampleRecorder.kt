package com.example.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class VoiceSampleRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var currentOutputFile: File? = null

    fun startRecording(): Result<File> {
        stopPlayback()
        stopRecording()
        return runCatching {
            val dir = File(context.filesDir, "cloned_voices").apply { if (!exists()) mkdirs() }
            val outFile = File(dir, "rec_${System.currentTimeMillis()}.m4a")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(24_000)
                setMaxDuration(35_000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            currentOutputFile = outFile
            outFile
        }.onFailure {
            stopRecording()
        }
    }

    fun stopRecording(): File? {
        val active = recorder ?: return currentOutputFile
        recorder = null
        val file = currentOutputFile
        val ok = runCatching {
            active.stop()
        }.isSuccess
        runCatching { active.reset() }
        runCatching { active.release() }
        return if (ok && file != null && file.exists() && file.length() > 128L) {
            file
        } else {
            file?.delete()
            null
        }
    }

    fun playSample(file: File, onFinished: () -> Unit, onError: (String) -> Unit) {
        stopPlayback()
        if (!file.exists() || file.length() == 0L) {
            onError("No se encontró el archivo de audio.")
            return
        }
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                    onFinished()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    onError("No se pudo reproducir la muestra de audio.")
                    true
                }
                prepare()
                start()
            }
            player = mp
        }.onFailure {
            stopPlayback()
            onError("Formato de audio no compatible para vista previa.")
        }
    }

    fun stopPlayback() {
        val active = player ?: return
        player = null
        runCatching { if (active.isPlaying) active.stop() }
        runCatching { active.reset() }
        runCatching { active.release() }
    }

    fun release() {
        stopRecording()
        stopPlayback()
    }
}
