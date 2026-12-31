package app.dizarkadasim

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Telefonun Türkçe sesi. Ses yoksa akış yine ilerler, yalnız sessiz kalır. */
class Ses(c: Context) {
    private val ana = Handler(Looper.getMainLooper())
    private var hazir = false
    private var bekleyen: Pair<String, (() -> Unit)?>? = null
    private var sira = 0
    private var bitince: (() -> Unit)? = null
    var turkce = true; private set
    var degisti: (() -> Unit)? = null
    private var kapandi = false
    private val t: TextToSpeech = TextToSpeech(c.applicationContext) { s -> ana.post { kur(s == TextToSpeech.SUCCESS) } }

    private fun kur(oldu: Boolean) {
        if (kapandi) return
        turkce = oldu && t.setLanguage(Locale("tr", "TR")) >= TextToSpeech.LANG_AVAILABLE
        t.setSpeechRate(0.92f)
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { ana.post { bitti(id) } }
            @Deprecated("") override fun onError(id: String?) { ana.post { bitti(id) } }
        })
        hazir = true; degisti?.invoke()
        bekleyen?.let { soyle(it.first, it.second) }; bekleyen = null
    }

    private fun bitti(id: String?) { if (id == "$sira") { val b = bitince; bitince = null; b?.invoke() } }

    fun soyle(m: String, sonra: (() -> Unit)? = null) {
        if (!hazir) { bekleyen = m to sonra; return }
        sira++; bitince = sonra
        val benim = sira
        if (!turkce || t.speak(m, TextToSpeech.QUEUE_FLUSH, null, "$benim") != TextToSpeech.SUCCESS) ana.postDelayed({ bitti("$benim") }, 1500)
        else ana.postDelayed({ bitti("$benim") }, 4000L + m.length * 130L) // motor haber vermezse takılma
    }

    fun sus() { sira++; bitince = null; bekleyen = null; if (hazir) t.stop() }
    fun kapat() { sus(); kapandi = true; degisti = null; ana.removeCallbacksAndMessages(null); t.shutdown() }
}
