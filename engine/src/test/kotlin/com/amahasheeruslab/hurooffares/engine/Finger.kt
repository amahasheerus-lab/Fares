package com.amahasheeruslab.hurooffares.engine

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** إصبع مصطنع يقود الجلسة عبر تحويل الشاشة نفسه المستخدم في الرسم. */
class Finger(val session: LetterSession, private val t: BoardTransform? = null) {
    val events = ArrayList<SessionEvent>()
    private fun via(p: Pt) = if (t == null) p else t.toBoard(t.toView(p))

    fun draw(points: List<Pt>, id: Long = 1) {
        events += session.down(id, via(points.first()))
        points.drop(1).forEach { events += session.move(id, via(it)) }
        events += session.up(id)
    }

    fun tap(p: Pt) = draw(listOf(p))
    fun body(shape: (StrokePath) -> List<Pt> = { it.samples }) = session.tracks.strokes.forEach { draw(shape(it)) }
    fun dots() = session.tracks.dots.forEach { tap(it.center) }
}

/** تذبذب يد طفل حول خط الوسط. */
fun StrokePath.wobbly(amplitude: Float, wave: Float = 170f): List<Pt> = samples.mapIndexed { i, p ->
    val d = tangent(i)
    val k = amplitude * sin(2 * PI * i * step / wave).toFloat()
    p + Pt(-d.y, d.x) * k
}

fun scribble(cx: Float, cy: Float, r: Float, turns: Int) = (0..turns * 24).map {
    val a = 2 * PI * it / 24
    Pt(cx + r * cos(a).toFloat() * (1 - 0.2f * (it % 5) / 5f), cy + r * sin(a * 1.31).toFloat())
}
