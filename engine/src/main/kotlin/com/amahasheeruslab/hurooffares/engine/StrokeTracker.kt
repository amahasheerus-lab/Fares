package com.amahasheeruslab.hurooffares.engine

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * حدود التتبع بوحدات اللوحة (الحرف مرسوم في 1000×1000 وعرض القلم 88).
 * قيم معايرة تجريبية، وليست توصية تربوية. راجع docs/tracing-calibration.md.
 */
data class TraceConfig(
    /** نصف عرض الممر المقبول حول خط الوسط. */
    val corridor: Float = 78f,
    /** أقصى تقدّم أمام آخر موضع مقبول يُبحث فيه. يمنع القفز في التقاطعات. */
    val lookAhead: Float = 72f,
    /** رجوع قصير مسموح دون احتسابه خروجًا. */
    val backtrack: Float = 80f,
    /** تسامح بدء الضربة أو استئنافها حول موضع المتابعة. */
    val resumeRadius: Float = 100f,
    /** المسافة المتبقية المقبولة عند نهاية الضربة. */
    val endTolerance: Float = 34f,
    val minCoverage: Float = 0.80f,
    val maxOffRatio: Float = 0.25f,
    /** مسافة خارج الممر دون تقدّم تعني تعثّرًا يستدعي المساعدة. */
    val stumbleDistance: Float = 420f,
) {
    /** ممر أوسع عند التعثر. يُسجَّل استعماله كمساعدة. */
    fun widened() = copy(corridor = corridor * 1.3f, resumeRadius = resumeRadius * 1.35f)
}

/**
 * مقاييس الضربة الجارية كما هي، ليبقى الحكم عليها واحدًا بعد الدوران.
 * [covered] يقول أي أجزاء الحرف كُتبت، ولا يحمل مواضع الإصبع.
 */
data class StrokeSnapshot(
    val progress: Int,
    val covered: String,
    val drawn: Float,
    val off: Float,
    val offSinceProgress: Float,
    val strayTouches: Int,
    val widened: Boolean,
) {
    fun encode() = listOf(progress, covered, drawn, off, offSinceProgress, strayTouches, if (widened) 1 else 0).joinToString(":")

    companion object {
        fun decode(s: String): StrokeSnapshot? {
            val v = s.split(':')
            if (v.size != 7 || v[1].any { it != '0' && it != '1' } || v[6] !in listOf("0", "1")) return null
            val (drawn, off, since) = v.subList(2, 5).map { t -> t.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0f } ?: return null }
            return StrokeSnapshot(v[0].toIntOrNull() ?: return null, v[1], drawn, off, since, v[5].toIntOrNull() ?: return null, v[6] == "1")
        }
    }
}

enum class TraceState { WAITING, TRACING, PAUSED, DONE, UNTIDY }

/** يتابع ضربة واحدة. لا يحفظ حركات الإصبع، بل التقدّم والمقاييس فقط. */
class StrokeTracker(val path: StrokePath, private val base: TraceConfig = TraceConfig()) {
    /** توسعة واحدة فقط مهما تكررت المحاولات، فيبقى للحرف شكله. */
    var widened = false
        private set
    val config: TraceConfig get() = if (widened) wide else base
    private val wide = base.widened()

    /** فهرس آخر عينة مقبولة بالترتيب، أو ‎-1 قبل البداية. */
    var progress = -1
        private set
    var state = TraceState.WAITING
        private set

    private val covered = BooleanArray(path.samples.size)
    private var drawn = 0f
    private var off = 0f
    private var offSinceProgress = 0f
    private var last: Pt? = null
    private var heading = Pt(0f, 0f)
    private var engaged = false
    private var reversed = 0f

    var strayTouches = 0
        private set

    val coverage: Float get() = covered.count { it }.toFloat() / covered.size
    val offRatio: Float get() = if (drawn <= 0f) 0f else off / drawn
    val fraction: Float get() = if (progress < 0) 0f else progress.toFloat() / path.lastIndex
    val resumePoint: Pt get() = path.samples[max(progress, 0)]
    val needsHelp: Boolean get() = offSinceProgress > config.stumbleDistance || strayTouches >= 3

    private fun idx(d: Float) = ceil(d / path.step).toInt()

    fun down(p: Pt) {
        if (state == TraceState.DONE || state == TraceState.UNTIDY) return
        last = p
        heading = Pt(0f, 0f)
        reversed = 0f
        engaged = canEngage(p)
        if (engaged) {
            state = TraceState.TRACING
            if (progress < 0) advance(p, 0)
        } else {
            strayTouches++
        }
    }

    fun move(p: Pt) {
        val from = last ?: return
        if (state == TraceState.DONE || state == TraceState.UNTIDY) return
        val d = from.dist(p)
        if (d == 0f) return
        val n = max(1, ceil(d / path.step).toInt())
        for (i in 1..n) {
            step(from + (p - from) * (i.toFloat() / n), d / n, (p - from) * (1f / d))
            if (state == TraceState.DONE || state == TraceState.UNTIDY) break
        }
        last = p
    }

    /** رفع الإصبع أو إلغاء المؤشر: يبقى الجزء المكتمل ويمكن الاستئناف. */
    fun up() {
        last = null
        engaged = false
        if (state == TraceState.TRACING) state = TraceState.PAUSED
    }

    fun widen() {
        widened = true
        clearStumble()
    }

    fun clearStumble() {
        offSinceProgress = 0f
        strayTouches = 0
    }

    /** إعادة هادئة للضربة نفسها. */
    fun restart() {
        progress = -1
        covered.fill(false)
        drawn = 0f
        off = 0f
        offSinceProgress = 0f
        strayTouches = 0
        last = null
        engaged = false
        state = TraceState.WAITING
    }

    /** استعادة بعد دوران أو إعادة إنشاء. لا تمنح إكمالًا لضربة لم تكتمل. */
    fun restore(s: StrokeSnapshot) {
        restart()
        // لقطة لا تطابق هذا المسار تبدأ الضربة من أولها.
        if (s.covered.length != covered.size) return
        widened = s.widened
        progress = s.progress.coerceIn(-1, path.lastIndex - idx(config.endTolerance) - 1)
        for (i in covered.indices) covered[i] = s.covered[i] == '1'
        drawn = s.drawn
        off = s.off
        offSinceProgress = s.offSinceProgress
        strayTouches = s.strayTouches
        if (progress >= 0) state = TraceState.PAUSED
    }

    fun snapshot() = StrokeSnapshot(
        progress, covered.joinToString("") { if (it) "1" else "0" }, drawn, off, offSinceProgress, strayTouches, widened,
    )

    private fun canEngage(p: Pt): Boolean {
        val at = max(progress, 0)
        val lo = max(0, at - idx(config.backtrack))
        val hi = min(path.lastIndex, at + idx(config.lookAhead))
        return (lo..hi).any { path.samples[it].dist(p) <= config.resumeRadius }
    }

    private fun step(p: Pt, d: Float, dir: Pt) {
        drawn += d
        val mixed = heading * 0.75f + dir * 0.25f
        heading = if (heading.len() == 0f) dir else mixed
        if (!engaged) {
            engaged = canEngage(p)
            if (engaged) state = TraceState.TRACING else {
                miss(d)
                return
            }
        }
        val at = max(progress, 0)
        val lo = max(0, at - idx(config.backtrack))
        val hi = min(path.lastIndex, at + idx(config.lookAhead))
        var best = -1
        var bestDist = Float.MAX_VALUE
        var nearest = Float.MAX_VALUE
        var inside = false
        for (i in lo..hi) {
            val dist = path.samples[i].dist(p)
            if (dist > config.corridor) continue
            inside = true
            nearest = min(nearest, dist)
            // التقدّم يحتاج حركة في اتجاه القلم الصحيح، وأقرب عينة قد تكون خلف آخر تقدّم فلا تُحتسب.
            if (heading.dot(path.tangent(i)) < 0.2f * heading.len()) continue
            if (dist < bestDist) {
                bestDist = dist
                best = i
            }
        }
        if (!inside) {
            miss(d)
            return
        }
        // عند الركن يتساوى طرفا المسار بُعدًا فيحسم الاتجاه. وفي غيره لا يُختار موضع أبعد لمجرد موافقة الاتجاه.
        if (best >= 0 && bestDist <= nearest + path.step * 1.5f) {
            if (best > progress) advance(p, best)
            reversed = 0f
        } else if (heading.dot(path.tangent(at)) < 0f) {
            reversed += d
            if (reversed > config.backtrack) miss(d)
        }
    }

    private fun miss(d: Float) {
        off += d
        offSinceProgress += d
    }

    private fun advance(p: Pt, to: Int) {
        for (i in max(0, progress)..to) {
            if (path.samples[i].dist(p) <= config.corridor * 1.25f) covered[i] = true
        }
        progress = to
        offSinceProgress = 0f
        if (progress >= path.lastIndex - idx(config.endTolerance)) {
            state = if (coverage >= config.minCoverage && offRatio <= config.maxOffRatio) {
                TraceState.DONE
            } else {
                TraceState.UNTIDY
            }
            if (state == TraceState.DONE) progress = path.lastIndex
        }
    }
}
