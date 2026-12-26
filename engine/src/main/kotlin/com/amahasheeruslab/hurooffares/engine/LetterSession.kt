package com.amahasheeruslab.hurooffares.engine

/** حالة مجمّعة قابلة للحفظ عبر الدوران، دون أي حركة إصبع. */
data class SessionSnapshot(val stroke: Int, val progress: Int, val dotMask: Int, val assisted: Boolean, val retries: Int) {
    fun encode() = listOf(stroke, progress, dotMask, if (assisted) 1 else 0, retries).joinToString(",")

    companion object {
        fun decode(s: String?): SessionSnapshot? {
            val v = s?.split(',')?.map { it.toIntOrNull() ?: return null } ?: return null
            return if (v.size == 5) SessionSnapshot(v[0], v[1], v[2], v[3] == 1, v[4]) else null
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
    private var dotLast: Pt? = null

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
                dotLast = p
            }
            SessionPhase.DONE -> Unit
        }
        return SessionEvent.None
    }

    fun move(id: Long, p: Pt): SessionEvent {
        if (id != pointer || id == spent) return SessionEvent.None
        if (dotDown != null) {
            dotLast = p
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
            val r = dots.tap(d, dotLast ?: d)
            dotDown = null
            dotLast = null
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
        dotLast = null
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

    fun snapshot() = SessionSnapshot(strokeIndex, current?.progress ?: -1, dots.filledMask(), assisted, retries)

    fun restore(s: SessionSnapshot) {
        cancel()
        strokeIndex = s.stroke.coerceIn(0, trackers.size)
        current?.restore(s.progress)
        dots.restore(s.dotMask)
        assisted = s.assisted
        retries = s.retries
    }

    private fun helpIfNeeded(): SessionEvent {
        val t = current ?: return SessionEvent.None
        if (!t.needsHelp) return SessionEvent.None
        val first = !assisted
        assisted = true
        if (first) t.widen() else t.clearStumble()
        return SessionEvent.Helped
    }
}
