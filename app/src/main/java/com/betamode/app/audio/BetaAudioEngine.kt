package com.betamode.app.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.speech.tts.TextToSpeech
import android.util.Log
import com.betamode.app.data.BetaModePrefs
import com.betamode.app.data.VoiceClipType
import java.util.Locale

class BetaAudioEngine(
    private val context: Context,
    private val prefs: BetaModePrefs,
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ttsReady = false
    private var pendingSpeech: String? = null

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            updateTtsLocale(prefs.languageTag)
            pendingSpeech?.let {
                pendingSpeech = null
                speakTextOnly(it)
            }
        }
    }

    fun updateTtsLocale(langTag: String) {
        val candidates = when (langTag) {
            "en" -> listOf(Locale("en", "IN"), Locale.US, Locale.UK, Locale.ENGLISH)
            "bn" -> listOf(Locale("bn", "IN"), Locale("bn", "BD"), Locale("bn"))
            "gu" -> listOf(Locale("gu", "IN"), Locale("gu"))
            "kn" -> listOf(Locale("kn", "IN"), Locale("kn"))
            "mr" -> listOf(Locale("mr", "IN"), Locale("mr"))
            "ta" -> listOf(Locale("ta", "IN"), Locale("ta"))
            "te" -> listOf(Locale("te", "IN"), Locale("te"))
            else -> listOf(Locale("hi", "IN"), Locale("hi"))
        }
        var applied = false
        for (loc in candidates) {
            val res = tts?.setLanguage(loc) ?: TextToSpeech.LANG_NOT_SUPPORTED
            if (res >= TextToSpeech.LANG_AVAILABLE) {
                Log.d("BetaModeAudio", "TTS locale set to $loc (res=$res) for tag=$langTag")
                applied = true
                break
            } else {
                Log.w("BetaModeAudio", "TTS locale unavailable: $loc (res=$res) for tag=$langTag")
            }
        }
        if (!applied) {
            val fallbackRes = tts?.setLanguage(Locale("hi", "IN"))
            Log.w("BetaModeAudio", "TTS fell back to hi-IN (res=$fallbackRes) for missing tag=$langTag")
        }
        tts?.setSpeechRate(0.90f)
    }

    fun startRecording(type: VoiceClipType): Result<Unit> = runCatching {
        stopRecording()
        stopPlayback()
        val outFile = prefs.clipFile(type)
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        rec.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(16000)
            setAudioEncodingBitRate(48000)
            setOutputFile(outFile.absolutePath)
            prepare()
            start()
        }
        recorder = rec
    }

    fun stopRecording(): Boolean {
        val rec = recorder ?: return false
        recorder = null
        return try {
            rec.stop()
            true
        } catch (_: RuntimeException) {
            false
        } finally {
            rec.release()
        }
    }

    fun playClipOrSpeak(type: VoiceClipType, fallbackText: String) {
        stopPlayback()
        if (prefs.hasRecordedClip(type)) {
            val file = prefs.clipFile(type)
            try {
                val mp = MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    setOnCompletionListener {
                        it.release()
                        if (player === it) player = null
                    }
                    prepare()
                    start()
                }
                player = mp
                return
            } catch (_: Exception) {
                // Fall back to local TTS cleanly if audio file fails
            }
        }
        speakTextOnly(fallbackText)
    }

    fun speakTextOnly(text: String) {
        if (text.isBlank()) return
        if (!ttsReady) {
            pendingSpeech = text
            return
        }
        updateTtsLocale(prefs.languageTag)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "bm_cue_${System.currentTimeMillis()}")
    }

    fun stopPlayback() {
        player?.let {
            try {
                if (it.isPlaying) it.stop()
            } catch (_: Exception) {
            } finally {
                it.release()
            }
        }
        player = null
        tts?.stop()
    }

    fun release() {
        stopRecording()
        stopPlayback()
        tts?.shutdown()
        tts = null
    }
}

