package com.amahasheeruslab.hurooffares.engine

import kotlin.math.max

/** حالة مجمّعة قابلة للحفظ عبر الدوران، دون أي حركة إصبع. */
data class SessionSnapshot(
    val stroke: Int,
    val current: StrokeSnapshot?,
    val dotMask: Int,
    val dotMistakes: Int,
    val assisted: Boolean,
    val retries: Int,
) {
    fun encode() = listOf(stroke, dotMask, dotMistakes, if (assisted) 1 else 0, retries, current?.encode() ?: "-").joinToString(",")

    companion object {
        /** جسم مكتوب مسبقًا وبقيت نقاطه. */
        fun bodyDone(tracks: LetterTracks) = SessionSnapshot(tracks.strokes.size, null, 0, 0, false, 0)

        fun decode(s: String?): SessionSnapshot? {
            val v = s?.split(',') ?: return null
            if (v.size != 6) return null
            val n = v.take(5).map { it.toIntOrNull() ?: return null }
            val stroke = if (v[5] == "-") null else StrokeSnapshot.decode(v[5]) ?: return null
            return SessionSnapshot(n[0], stroke, n[1], n[2], n[3] == 1, n[4])
        }
    }
}

enum class SessionPhase { STROKES, DOTS, DONE }

sealed interface SessionEvent {
    data object None : SessionEvent
    data class StrokeDone(val index: Int) : SessionEvent
    data class StrokeRetry(val index: Int, val showSlowExample: Boolean) : SessionEvent

    /** وُسِّع المجال وسُجّلت المساعدة. */
    data object Helped : SessionEvent
    data class Dot(val result: DotResult) : SessionEvent
    data object BodyDone : SessionEvent
    data object LetterDone : SessionEvent
}

/** يكتب حرفًا كاملًا: ضربات الجسم بالترتيب ثم النقاط. مؤشر واحد فقط في كل مرة. */
class LetterSession(val tracks: LetterTracks, config: TraceConfig = TraceConfig()) {
    val trackers = tracks.strokes.map { StrokeTracker(it, config) }
    val dots = DotPlacer(tracks.dots)
    var strokeIndex = 0
        private set
    var assisted = false
        private set
    var retries = 0
        private set

    private var pointer: Long? = null

    /** إصبع أنهى ضربة وما زال على الشاشة. */
    private var spent: Long? = null
    private var dotDown: Pt? = null
    private var dotTravel = 0f

    val phase: SessionPhase
        get() = when {
            strokeIndex < trackers.size -> SessionPhase.STROKES
            !dots.isComplete -> SessionPhase.DOTS
            else -> SessionPhase.DONE
        }
    val current: StrokeTracker? get() = trackers.getOrNull(strokeIndex)

    fun markAssisted() {
        assisted = true
    }

    fun down(id: Long, p: Pt): SessionEvent {
        if (pointer != null) return SessionEvent.None // تعدد اللمس: يُتجاهل ما بعد الأول
        pointer = id
        when (phase) {
            SessionPhase.STROKES -> {
                current!!.down(p)
                return helpIfNeeded()
            }
            SessionPhase.DOTS -> {
                dotDown = p
                dotTravel = 0f
            }
            SessionPhase.DONE -> Unit
        }
        return SessionEvent.None
    }

    fun move(id: Long, p: Pt): SessionEvent {
        if (id != pointer || id == spent) return SessionEvent.None
        dotDown?.let {
            dotTravel = max(dotTravel, it.dist(p))
            return SessionEvent.None
        }
        if (phase != SessionPhase.STROKES) return SessionEvent.None
        val t = current!!
        t.move(p)
        return when (t.state) {
            TraceState.DONE -> {
                // تبدأ الضربة التالية بلمسة جديدة فلا يُحتسب استمرار الإصبع.
                spent = pointer
                strokeIndex++
                when (phase) {
                    SessionPhase.DONE -> SessionEvent.LetterDone
                    SessionPhase.DOTS -> SessionEvent.BodyDone
                    SessionPhase.STROKES -> SessionEvent.StrokeDone(strokeIndex - 1)
                }
            }
            TraceState.UNTIDY -> {
                spent = pointer
                retries++
                t.restart()
                if (retries >= 2) {
                    assisted = true
                    t.widen()
                }
                SessionEvent.StrokeRetry(strokeIndex, retries >= 2)
            }
            else -> helpIfNeeded()
        }
    }

    fun up(id: Long): SessionEvent {
        if (id != pointer) return SessionEvent.None
        pointer = null
        if (spent == id) {
            spent = null
            return SessionEvent.None
        }
        val d = dotDown
        if (d != null) {
            val r = dots.tap(d, dotTravel)
            dotDown = null
            if (dots.mistakes >= 2) assisted = true
            return if (r == DotResult.COMPLETE) SessionEvent.LetterDone else SessionEvent.Dot(r)
        }
        current?.up()
        return SessionEvent.None
    }

    /** إلغاء النظام للمؤشر لا يضع نقطة ولا يفقد المكتمل. */
    fun cancel() {
        pointer = null
        spent = null
        dotDown = null
        current?.up()
    }

    /** إكمال خطوة بلمسة واحدة لقارئ الشاشة أو لمن يتعذر عليه الرسم. */
    fun assistStep(): SessionEvent {
        assisted = true
        cancel()
        return when (phase) {
            SessionPhase.STROKES -> {
                strokeIndex++
                when (phase) {
                    SessionPhase.DONE -> SessionEvent.LetterDone
                    SessionPhase.DOTS -> SessionEvent.BodyDone
                    SessionPhase.STROKES -> SessionEvent.StrokeDone(strokeIndex - 1)
                }
            }
            SessionPhase.DOTS -> {
                val r = dots.placeNext()
                if (r == DotResult.COMPLETE) SessionEvent.LetterDone else SessionEvent.Dot(r)
            }
            SessionPhase.DONE -> SessionEvent.None
        }
    }

    fun snapshot() = SessionSnapshot(strokeIndex, current?.snapshot(), dots.filledMask(), dots.mistakes, assisted, retries)

    fun restore(s: SessionSnapshot) {
        cancel()
        strokeIndex = s.stroke.coerceIn(0, trackers.size)
        s.current?.let { current?.restore(it) }
        dots.restore(s.dotMask, s.dotMistakes)
        assisted = s.assisted
        retries = s.retries
    }

    private fun helpIfNeeded(): SessionEvent {
        val t = current ?: return SessionEvent.None
        if (!t.needsHelp) return SessionEvent.None
        assisted = true
        t.widen()
        return SessionEvent.Helped
    }
}
