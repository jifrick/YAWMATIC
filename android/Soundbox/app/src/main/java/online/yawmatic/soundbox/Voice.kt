package online.yawmatic.soundbox

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.UUID
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

class Voice(context: Context, private val report: (String) -> Unit) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var closed = false
    private var failed = false
    private val pending = ArrayDeque<Triple<Long, Boolean, Long>>()
    var ready by mutableStateOf(false)
        private set
    private val changes = SharedPreferences.OnSharedPreferenceChangeListener { settings, key ->
        if (key == "enabled" && !settings.getBoolean(key, true)) {
            pending.clear()
            engine?.stop()
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(changes)
        engine = TextToSpeech(context.applicationContext) { status ->
            handler.post { if (!closed) initialize(status) }
        }
        handler.postDelayed({
            if (!ready && !closed) {
                failed = true
                pending.clear()
                report("Voice engine unavailable. Check Android speech settings.")
            }
        }, 15000)
    }

    private fun initialize(status: Int) {
        val tts = engine ?: return
        if (status != TextToSpeech.SUCCESS) {
            failed = true
            pending.clear()
            report("No working speech engine. Check Android speech settings.")
            return
        }
        tts.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {}
            @Deprecated("TTS callback")
            override fun onError(id: String?) {
                handler.post { if (!closed) report("Playback failed. Test your offline voice.") }
            }
        })
        failed = false
        ready = true
        while (pending.isNotEmpty()) {
            val (amount, test, time) = pending.removeFirst()
            if (SystemClock.elapsedRealtime() - time < 15000) speak(amount, test)
        }
    }

    private fun voices(lang: String) = engine?.voices.orEmpty()
        .filter { it.locale.language == lang && !it.isNetworkConnectionRequired &&
            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
        .sortedWith(compareBy({ it.locale.country != "IN" }, { it.name }))

    fun names(lang: String) = if (ready) voices(lang).map { it.name } else emptyList()

    fun speak(amount: Long, test: Boolean = false) {
        if (closed || (!test && !prefs.getBoolean("enabled", true))) return
        if (failed) { report("Voice engine unavailable. Reopen after installing a voice."); return }
        if (!ready) {
            if (pending.size < 32) pending.add(Triple(amount, test, SystemClock.elapsedRealtime()))
            return
        }
        val lang = prefs.getString("language", "en") ?: "en"
        val selected = prefs.getString("voice", "")
        val offline = voices(lang)
        val voice = offline.firstOrNull { it.name == selected } ?: offline.firstOrNull()
        val tts = engine ?: return
        if (voice == null || tts.setVoice(voice) != TextToSpeech.SUCCESS || tts.voice?.name != voice.name) {
            report("Install an offline voice for this language, then retry.")
            return
        }
        val volume = prefs.getFloat("volume", 1f).coerceIn(0f, 1f)
        if (volume == 0f) { report("Announcement volume is zero."); return }
        val options = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume) }
        val result = tts.speak(announceText(amount, lang, test), TextToSpeech.QUEUE_ADD, options,
            UUID.randomUUID().toString())
        report(if (result == TextToSpeech.SUCCESS) "" else "Could not start speech. Check the voice settings.")
    }

    fun close() {
        closed = true
        prefs.unregisterOnSharedPreferenceChangeListener(changes)
        handler.removeCallbacksAndMessages(null)
        pending.clear()
        engine?.stop()
        engine?.shutdown()
        engine = null
    }
}
