package com.amahasheeruslab.hurooffares.engine

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** نقطة في لوحة الحرف المنطقية (0..1000) والمحور y إلى الأسفل. */
data class Pt(val x: Float, val y: Float) {
    operator fun plus(o: Pt) = Pt(x + o.x, y + o.y)
    operator fun minus(o: Pt) = Pt(x - o.x, y - o.y)
    operator fun times(k: Float) = Pt(x * k, y * k)
    fun dot(o: Pt) = x * o.x + y * o.y
    fun len() = hypot(x, y)
    fun dist(o: Pt) = hypot(x - o.x, y - o.y)
}

data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
}

/**
 * مسار وسط لضربة واحدة بعينات متساوية المسافة.
 * الأركان الحادة ناتجة من مقاطع منفصلة تشترك في نقطة.
 */
class StrokePath private constructor(val samples: List<Pt>, val step: Float) {
    val lastIndex get() = samples.lastIndex
    val length: Float get() = lastIndex * step

    /** اتجاه الحركة عند العينة، من العينة إلى التي تليها. */
    private val tangents: List<Pt> = samples.indices.map { i ->
        val a = samples[min(i, samples.lastIndex - 1)]
        val b = samples[min(i, samples.lastIndex - 1) + 1]
        val d = b - a
        val l = d.len()
        if (l == 0f) Pt(0f, 0f) else d * (1f / l)
    }

    fun tangent(i: Int): Pt = tangents[i.coerceIn(0, lastIndex)]

    companion object {
        const val STEP = 8f

        /** "x,y x,y | x,y x,y" حيث | ركن حاد. */
        fun parse(text: String, step: Float = STEP): StrokePath {
            val dense = ArrayList<Pt>()
            for (part in text.split('|')) {
                val pts = part.trim().split(Regex("\\s+")).map {
                    val (x, y) = it.split(',')
                    Pt(x.toFloat(), y.toFloat())
                }
                val curve = catmullRom(pts)
                dense += if (dense.isEmpty()) curve else curve.drop(1)
            }
            return StrokePath(resample(dense, step), step)
        }

        private fun catmullRom(p: List<Pt>, perSpan: Int = 32): List<Pt> {
            require(p.size >= 2)
            val q = listOf(p[0] * 2f - p[1]) + p + listOf(p.last() * 2f - p[p.size - 2])
            val out = arrayListOf(p[0])
            for (i in 1 until q.size - 2) {
                val w = q.subList(i - 1, i + 3)
                val t = FloatArray(4)
                for (k in 1..3) t[k] = t[k - 1] + max(1e-4f, sqrt(w[k - 1].dist(w[k])))
                for (s in 1..perSpan) {
                    val u = t[1] + (t[2] - t[1]) * s / perSpan
                    fun mix(a: Pt, b: Pt, ta: Float, tb: Float) =
                        a * ((tb - u) / (tb - ta)) + b * ((u - ta) / (tb - ta))
                    val a1 = mix(w[0], w[1], t[0], t[1])
                    val a2 = mix(w[1], w[2], t[1], t[2])
                    val a3 = mix(w[2], w[3], t[2], t[3])
                    out += mix(mix(a1, a2, t[0], t[2]), mix(a2, a3, t[1], t[3]), t[1], t[2])
                }
            }
            return out
        }

        internal fun resample(p: List<Pt>, step: Float): List<Pt> {
            val total = p.zipWithNext { a, b -> a.dist(b) }.sum()
            val n = max(2, (total / step).toInt())
            val gap = total / n
            val out = arrayListOf(p[0])
            var acc = 0f
            var target = gap
            for (i in 1 until p.size) {
                val d = p[i - 1].dist(p[i])
                while (d > 0f && acc + d >= target && out.size < n) {
                    val k = (target - acc) / d
                    out += p[i - 1] + (p[i] - p[i - 1]) * k
                    target += gap
                }
                acc += d
            }
            out += p.last()
            return out
        }
    }
}

/**
 * تحويل واحد يستخدمه الرسم والتقاط اللمس معًا: تناسب موحّد وتوسيط داخل الهوامش.
 * لا يتأثر باتجاه الواجهة RTL ولا يعكس الحرف.
 */
class BoardTransform(viewWidth: Float, viewHeight: Float, padding: Float, content: Box) {
    val scale: Float
    private val dx: Float
    private val dy: Float

    init {
        val w = max(1f, viewWidth - 2 * padding)
        val h = max(1f, viewHeight - 2 * padding)
        scale = min(w / content.width, h / content.height)
        dx = (viewWidth - content.width * scale) / 2 - content.left * scale
        dy = (viewHeight - content.height * scale) / 2 - content.top * scale
    }

    fun toView(p: Pt) = Pt(p.x * scale + dx, p.y * scale + dy)
    fun toBoard(p: Pt) = Pt((p.x - dx) / scale, (p.y - dy) / scale)
}
