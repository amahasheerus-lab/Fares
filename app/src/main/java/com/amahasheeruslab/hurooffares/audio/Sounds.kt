package com.amahasheeruslab.hurooffares.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import com.amahasheeruslab.hurooffares.R
import java.io.IOException

enum class Fx(val res: Int) {
    DROP(R.raw.fx_drop), DONE(R.raw.fx_done), SOFT(R.raw.fx_soft), CARD(R.raw.fx_card)
}

/** ما تحتاجه الواجهات من الصوت. يُستبدل بمسجّل في الاختبارات. */
interface Speaker {
    /** يوقف ما يُقال الآن ثم يقول المقاطع بالترتيب، فلا يتراكب صوتان. */
    fun say(vararg keys: String)
    fun hush()
    fun effect(fx: Fx)
    fun volumes(voice: Float, effects: Float)
    fun release()
}

/** ملفات محلية فقط من assets/voice. لا يعتمد على محرك نطق النظام. */
class LocalSpeaker(private val context: Context) : Speaker {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attrs)
        .setOnAudioFocusChangeListener { if (it < 0) hush() }
        .build()
    private val pool = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(attrs).build()
    private val fxIds = Fx.entries.associateWith { pool.load(context, it.res, 1) }

    private var player: MediaPlayer? = null
    private var queue = ArrayDeque<String>()
    private var voice = 1f
    private var effects = 0.6f

    override fun volumes(voice: Float, effects: Float) {
        this.voice = voice
        this.effects = effects
        player?.setVolume(voice, voice)
    }

    override fun say(vararg keys: String) {
        stopPlayer()
        queue = ArrayDeque(keys.toList())
        if (voice > 0f && audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) next() else queue.clear()
    }

    private fun next() {
        val key = queue.removeFirstOrNull()
        if (key == null) {
            audio.abandonAudioFocusRequest(focus)
            return
        }
        val p = MediaPlayer()
        try {
            context.assets.openFd("voice/$key.ogg").use { p.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            p.setAudioAttributes(attrs)
            p.setVolume(voice, voice)
            p.setOnCompletionListener { finished(it) }
            p.setOnErrorListener { mp, _, _ ->
                finished(mp)
                true
            }
            p.setOnPreparedListener { if (it === player) it.start() }
            player = p
            p.prepareAsync()
        } catch (e: IOException) {
            Log.w("Fares", "voice clip missing: $key", e)
            p.release()
            next()
        }
    }

    private fun finished(p: MediaPlayer) {
        if (p !== player) return
        stopPlayer()
        next()
    }

    private fun stopPlayer() {
        player?.run {
            setOnCompletionListener(null)
            setOnPreparedListener(null)
            release()
        }
        player = null
    }

    override fun hush() {
        queue.clear()
        stopPlayer()
        audio.abandonAudioFocusRequest(focus)
    }

    override fun effect(fx: Fx) {
        if (effects > 0f) pool.play(fxIds.getValue(fx), effects, effects, 1, 0, 1f)
    }

    override fun release() {
        hush()
        pool.release()
    }
}
