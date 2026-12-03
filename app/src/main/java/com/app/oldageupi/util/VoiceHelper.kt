package com.app.oldageupi.util

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.app.oldageupi.data.AppLang
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

class VoiceHelper(context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var isReady = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sequenceCounter = AtomicInteger(0)

    private var pendingText: String? = null
    private var pendingLang: AppLang = AppLang.EN
    private var pendingSeq: Int = -1
    private var pendingOnDone: (() -> Unit)? = null

    private var activeCallbacks = mutableMapOf<String, Pair<Int, (() -> Unit)?>>()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.setSpeechRate(0.9f)
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    finishUtterance(utteranceId)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    finishUtterance(utteranceId)
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    finishUtterance(utteranceId)
                }
            })
            isReady = true
            pendingText?.let { text ->
                val seq = pendingSeq
                val lang = pendingLang
                val cb = pendingOnDone
                pendingText = null
                pendingOnDone = null
                if (seq == sequenceCounter.get()) {
                    dispatchSpeak(text, lang, seq, cb)
                }
            }
        } else {
            // Never block the UI if TTS engine fails to initialize
            pendingOnDone?.let { cb -> mainHandler.post { cb() } }
            pendingText = null
            pendingOnDone = null
        }
    }

    fun speak(
        text: String,
        lang: AppLang,
        voiceEnabled: Boolean,
        onComplete: (() -> Unit)? = null
    ) {
        if (!voiceEnabled || text.isBlank()) {
            onComplete?.let { mainHandler.post { it() } }
            return
        }

        val seq = sequenceCounter.incrementAndGet()
        mainHandler.removeCallbacksAndMessages(null)

        if (!isReady) {
            pendingText = text
            pendingLang = lang
            pendingSeq = seq
            pendingOnDone = onComplete
            // 4s init safety watchdog so UI never locks waiting for TTS init on emulators
            mainHandler.postDelayed({
                if (!isReady && sequenceCounter.get() == seq) {
                    pendingText = null
                    pendingOnDone = null
                    onComplete?.invoke()
                }
            }, 4000L)
            return
        }

        dispatchSpeak(text, lang, seq, onComplete)
    }

    private fun dispatchSpeak(
        text: String,
        lang: AppLang,
        seq: Int,
        onComplete: (() -> Unit)?
    ) {
        val targetLocale = if (lang == AppLang.HI) {
            Locale.forLanguageTag("hi-IN")
        } else {
            Locale.forLanguageTag("en-IN")
        }
        val res = tts?.setLanguage(targetLocale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.language = Locale.US
        }

        val utteranceId = "sp_$seq"
        activeCallbacks[utteranceId] = seq to onComplete

        val speakResult = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (speakResult == TextToSpeech.ERROR) {
            finishUtterance(utteranceId)
            return
        }

        // 20s watchdog matching spec
        mainHandler.postDelayed({
            if (sequenceCounter.get() == seq && activeCallbacks.containsKey(utteranceId)) {
                finishUtterance(utteranceId)
            }
        }, 20_000L)
    }

    private fun finishUtterance(utteranceId: String?) {
        if (utteranceId == null) return
        mainHandler.post {
            val entry = activeCallbacks.remove(utteranceId) ?: return@post
            if (entry.first == sequenceCounter.get()) {
                entry.second?.invoke()
            }
        }
    }

    fun stopSpeaking() {
        sequenceCounter.incrementAndGet()
        pendingText = null
        pendingOnDone = null
        activeCallbacks.clear()
        mainHandler.removeCallbacksAndMessages(null)
        tts?.stop()
    }

    fun shutdown() {
        stopSpeaking()
        tts?.shutdown()
        tts = null
        isReady = false
    }
}
