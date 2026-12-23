// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import java.util.ArrayDeque
import java.util.Locale

/**
 * Android text-to-speech with a start-up queue and duplicate suppression.
 *
 * Every state is guarded by one lock: the engine reports "ready" on another thread than the one that calls say().
 * Words that wait for the engine are kept only briefly and only the newest few (an old warning read out half a minute late is worse than none).
 * When the engine fails to start it is tried again (3 times, 2 s apart); when it still fails [failed] is true and [onFailed] is called once,
 * so the screen can tell the pilot that nothing will be spoken.
 */
class Speaker(context: Context) : Announcer {

    private val appContext = context.applicationContext
    private val lock = Any()
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private var attempts = 0
    private var closed = false
    private val pendingText = ArrayDeque<String>()
    private val pendingUrgent = ArrayDeque<Boolean>()
    private val pendingAt = ArrayDeque<Long>()
    @Volatile var muted = false
    private var lastText = ""
    private var lastTime = 0L
    private var locale: Locale = Locale.getDefault()
    /** The result of the last setLanguage: TextToSpeech.LANG_AVAILABLE or better means the voice exists. */
    @Volatile var languageResult: Int = TextToSpeech.LANG_AVAILABLE
    /** True when the speech engine could not be started (after the retries) or died: nothing can be spoken. */
    @Volatile var failed = false
        private set
    /** Called once, on the main thread, when [failed] becomes true. */
    @Volatile var onFailed: (() -> Unit)? = null

    init {
        start()
    }

    private fun start() {
        synchronized(lock) {
            if (closed) return
            attempts++
            val created = try {
                TextToSpeech(appContext) { status -> onInit(status) }
            } catch (e: Exception) {
                null
            }
            tts = created
            if (created == null) giveUpOrRetry()
        }
    }

    private fun onInit(status: Int) {
        synchronized(lock) {
            val engine = tts
            if (closed) return
            if (status != TextToSpeech.SUCCESS || engine == null) {
                giveUpOrRetry()
                return
            }
            languageResult = engine.setLanguage(locale)
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            ready = true
            failed = false
            val now = SystemClock.elapsedRealtime()
            while (pendingText.isNotEmpty()) {
                val text = pendingText.removeFirst()
                val urgent = pendingUrgent.removeFirst()
                val at = pendingAt.removeFirst()
                if (now - at <= MAX_WAIT_MS) speakNow(text, urgent)
            }
        }
    }

    /** Called with the lock held. */
    private fun giveUpOrRetry() {
        ready = false
        try { tts?.shutdown() } catch (e: Exception) { }
        tts = null
        if (attempts < MAX_ATTEMPTS) {
            main.postDelayed({ start() }, RETRY_MS)
            return
        }
        pendingText.clear(); pendingUrgent.clear(); pendingAt.clear()
        if (!failed) {
            failed = true
            val cb = onFailed
            if (cb != null) main.post { cb() }
        }
    }

    /** The language the voice speaks. */
    fun setLanguage(l: Locale) {
        synchronized(lock) {
            locale = l
            val engine = tts
            if (ready && engine != null) languageResult = engine.setLanguage(l)
        }
    }

    /** False when Android has no voice for the chosen language (install it in Settings, Text-to-speech). */
    fun languageOk(): Boolean = languageResult >= TextToSpeech.LANG_AVAILABLE

    override fun say(text: String, urgent: Boolean) {
        if (muted) return
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            if (closed || failed) return
            if (text == lastText && now - lastTime < 700) return   // same words twice in a row
            lastText = text
            lastTime = now
            if (!ready) {
                while (pendingText.size >= MAX_PENDING) { pendingText.removeFirst(); pendingUrgent.removeFirst(); pendingAt.removeFirst() }
                pendingText.addLast(text)
                pendingUrgent.addLast(urgent)
                pendingAt.addLast(now)
                return
            }
            speakNow(text, urgent)
        }
    }

    /** Called with the lock held. A refused call (the engine died) starts the engine again once. */
    private fun speakNow(text: String, urgent: Boolean) {
        val mode = if (urgent) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        val result = try {
            tts?.speak(text, mode, null, "ax12-" + text.hashCode()) ?: TextToSpeech.ERROR
        } catch (e: Exception) {
            TextToSpeech.ERROR
        }
        if (result == TextToSpeech.ERROR && ready) {
            ready = false
            attempts = 0
            pendingText.addLast(text); pendingUrgent.addLast(urgent); pendingAt.addLast(SystemClock.elapsedRealtime())
            giveUpOrRetry()
        }
    }

    fun shutdown() {
        synchronized(lock) {
            closed = true
            main.removeCallbacksAndMessages(null)
            try { tts?.stop() } catch (e: Exception) { }
            try { tts?.shutdown() } catch (e: Exception) { }
            tts = null
            ready = false
        }
    }

    private companion object {
        const val MAX_ATTEMPTS = 3
        const val RETRY_MS = 2000L
        const val MAX_PENDING = 5
        const val MAX_WAIT_MS = 10_000L
    }
}
