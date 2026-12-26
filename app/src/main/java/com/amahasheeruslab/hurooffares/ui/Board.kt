package com.amahasheeruslab.hurooffares.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.amahasheeruslab.hurooffares.engine.BoardTransform
import com.amahasheeruslab.hurooffares.engine.Box
import com.amahasheeruslab.hurooffares.engine.DOT_RADIUS
import com.amahasheeruslab.hurooffares.engine.INK_WIDTH
import com.amahasheeruslab.hurooffares.engine.Letter
import com.amahasheeruslab.hurooffares.engine.LetterSession
import com.amahasheeruslab.hurooffares.engine.Pt
import com.amahasheeruslab.hurooffares.engine.SessionEvent
import com.amahasheeruslab.hurooffares.engine.SessionPhase
import com.amahasheeruslab.hurooffares.engine.StrokePath
import com.amahasheeruslab.hurooffares.engine.TraceConfig
import com.amahasheeruslab.hurooffares.engine.bounds
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class Guide { FULL, LIGHT, BODY_ONLY }

/** حالة لوحة حرف واحد. الرسم يقرأ [tick] فلا يُعاد تركيب الواجهة مع كل حركة. */
class BoardState(val letter: Letter, val guide: Guide) {
    val session = LetterSession(letter.tracks, if (guide == Guide.LIGHT) TraceConfig(corridor = 88f, resumeRadius = 115f) else TraceConfig())
    var tick by mutableIntStateOf(0)
        private set
    var phase by mutableStateOf(session.phase)
        private set
    var finger by mutableStateOf<Pt?>(null)
        private set

    /** ضربة العرض ونسبة تقدمها، أو null عند توقف العرض. */
    var demo by mutableStateOf<Pair<Int, Float>?>(null)
    var dotHint by mutableStateOf(false)
    var celebrating by mutableStateOf(false)

    fun touched() {
        tick++
        phase = session.phase
    }

    fun point(p: Pt?) {
        finger = p
    }
}

/** لون الحبر ومادته: أثر الطفل يصبح جزءًا من مشهد الكلمة. */
enum class Material(val base: Color, val deep: Color, val shine: Color) {
    WATER(Color(0xFF3FA7A3), Color(0xFF1F7A8C), Color(0xFFCFE8E4)),
    GRASS(Color(0xFF6FA76B), Color(0xFF4A7F55), Color(0xFFCBE3B8)),
    SAND(Color(0xFFDDB06A), Color(0xFFB98842), Color(0xFFF6E3BC)),
    ROAD(Color(0xFF5B6B7C), Color(0xFF3E4C5C), Color(0xFFF7D98C)),
    SKY(Color(0xFF6FB3D9), Color(0xFF3F84AF), Color(0xFFE6F4FB)),
    NIGHT(Color(0xFF4C5C95), Color(0xFF2F3C70), Color(0xFFF9DF93)),
    PAINT(Color(0xFFE8705A), Color(0xFFC4513F), Color(0xFFFBD3C6)),
    ;

    companion object {
        fun of(id: String) = when (id) {
            "ba", "dad" -> WATER
            "tha", "ha", "dhal", "zay", "ayn", "ghayn", "waw", "fa" -> GRASS
            "jim", "alif", "kha", "dal" -> SAND
            "sin" -> ROAD
            "shin", "sad", "tah", "zah" -> SKY
            "qaf", "nun", "haa" -> NIGHT
            else -> PAINT
        }
    }
}

/** إطار اللوحة: حدود الحرف مع هامش، وبحد أدنى كي لا تتضخم الحروف النحيفة. */
fun boardBox(letter: Letter): Box {
    val b = letter.tracks.bounds(70f)
    val w = max(b.width, 760f)
    val h = max(b.height, 800f)
    val cx = (b.left + b.right) / 2
    val cy = (b.top + b.bottom) / 2
    return Box(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
}

/** أقرب موضع فارغ إلى وسط الحرف تستقر فيه صورة الكلمة دون أن تغطي حبرًا أو نقطة. */
fun restSpot(letter: Letter): Pt {
    val box = boardBox(letter)
    val body = letter.tracks.bounds()
    val mid = Pt((body.left + body.right) / 2, (body.top + body.bottom) / 2)
    val half = INK_WIDTH * SCENE_SIDE / 2
    val samples = letter.tracks.strokes.flatMap { it.samples }
    // أقل مسافة بين حافة الصورة وحافة الحبر أو النقاط.
    fun gap(p: Pt) = min(samples.minOf(p::dist) - INK_WIDTH / 2, letter.tracks.dots.minOfOrNull { p.dist(it.center) - DOT_RADIUS } ?: Float.MAX_VALUE) - half
    var best = mid
    var score = Float.NEGATIVE_INFINITY
    var y = box.top + half
    while (y <= box.bottom - half) {
        var x = box.left + half
        while (x <= box.right - half) {
            val p = Pt(x, y)
            val v = min(gap(p), 0f) * 100f - p.dist(mid)
            if (v > score) {
                score = v
                best = p
            }
            x += 20f
        }
        y += 20f
    }
    return best
}

/** ضلع صورة المشهد بوحدة عرض الحبر. */
private const val SCENE_SIDE = 2.3f

private fun StrokePath.toPath(t: BoardTransform, from: Int = 0, to: Int = lastIndex) = Path().apply {
    for (i in from..to) {
        val p = t.toView(samples[i])
        if (i == from) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
}

private fun Pt.off() = Offset(x, y)

@Composable
fun LetterBoard(
    state: BoardState,
    modifier: Modifier = Modifier,
    picture: Painter? = null,
    interactive: Boolean = true,
    onTouch: () -> Unit = {},
    onEvent: (SessionEvent) -> Unit,
) {
    val calm = LocalCalm.current
    val box = remember(state) { boardBox(state.letter) }
    val material = remember(state) { Material.of(state.letter.id) }
    val loop = rememberInfiniteTransition(label = "board")
    val pulse by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "pulse")
    val flow by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "flow")
    val scene = remember(state) { Animatable(0f) }
    val spot = remember(state) { restSpot(state.letter) }

    LaunchedEffect(state.celebrating) {
        if (!state.celebrating) scene.snapTo(0f)
        else if (calm) scene.snapTo(1f)
        else {
            scene.snapTo(0f)
            scene.animateTo(1f, tween(2200, easing = LinearEasing))
        }
    }

    val name = plain(state.letter.name)
    fun assist() {
        onTouch()
        val e = state.session.assistStep()
        state.touched()
        onEvent(e)
    }

    Canvas(
        modifier
            .fillMaxSize()
            .systemGestureExclusion()
            .semantics {
                contentDescription = "لوحة كتابة حرف $name"
                stateDescription = when (state.phase) {
                    SessionPhase.STROKES -> "رسم الجسم"
                    SessionPhase.DOTS -> "وضع النقاط، ${state.session.dots.count} من ${state.letter.dotCount}"
                    SessionPhase.DONE -> "اكتمل الحرف"
                }
                if (interactive) {
                    onClick("إكمال الخطوة التالية") {
                        assist()
                        true
                    }
                    customActions = listOf(
                        CustomAccessibilityAction("إكمال الخطوة التالية بمساعدة") {
                            assist()
                            true
                        },
                    )
                }
            }
            .pointerInput(state, interactive) {
                if (!interactive) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val t = BoardTransform(size.width.toFloat(), size.height.toFloat(), 0f, box)
                        fun PointerInputChange.board() = t.toBoard(Pt(position.x, position.y))
                        for (c in event.changes) {
                            val s = state.session
                            when {
                                c.changedToDownIgnoreConsumed() -> {
                                    onTouch()
                                    if (state.finger == null) state.point(c.board())
                                    onEvent(s.down(c.id.value, c.board()))
                                }
                                c.changedToUpIgnoreConsumed() -> {
                                    state.point(null)
                                    // يصل إلغاء النظام كرفع مستهلَك.
                                    if (c.isConsumed) s.cancel() else {
                                        // موضع الرفع جزء من الحركة، وقد لا يسبقه حدث تحريك.
                                        val r = s.move(c.id.value, c.board())
                                        if (r != SessionEvent.None) onEvent(r)
                                        onEvent(s.up(c.id.value))
                                    }
                                }
                                c.pressed -> {
                                    var e: SessionEvent = SessionEvent.None
                                    for (h in c.historical) {
                                        val r = s.move(c.id.value, t.toBoard(Pt(h.position.x, h.position.y)))
                                        if (r != SessionEvent.None) e = r
                                    }
                                    val r = s.move(c.id.value, c.board())
                                    if (r != SessionEvent.None) e = r
                                    if (event.changes.size == 1) state.point(c.board())
                                    if (e != SessionEvent.None) onEvent(e)
                                }
                            }
                            c.consume()
                        }
                        state.touched()
                    }
                }
            },
    ) {
        state.tick
        drawBackdrop(material, if (calm) 0f else flow)
        val t = BoardTransform(size.width, size.height, 0f, box)
        val w = INK_WIDTH * t.scale
        val s = state.session
        val full = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)

        s.trackers.forEachIndexed { i, tr ->
            val done = i < s.strokeIndex
            val current = i == s.strokeIndex
            if (!done) drawTrack(tr.path, t, w, state.guide, current)
            if (done) drawInk(tr.path.toPath(t), w, material, flow, calm)
            else if (current && tr.progress > 0) drawInk(tr.path.toPath(t, 0, tr.progress), w, material, flow, calm)
        }
        if (state.phase == SessionPhase.STROKES && state.guide == Guide.FULL && state.demo == null) {
            s.current?.let { drawArrows(it.path, max(it.progress, 0), t) }
        }

        // موضع البداية أو المتابعة يضيء حتى يعود الإصبع.
        if (state.phase == SessionPhase.STROKES && state.finger == null && state.demo == null && interactive) {
            val p = t.toView(s.current!!.resumePoint).off()
            val k = if (calm) 0.5f else pulse
            drawCircle(Ink.sun.copy(alpha = 0.35f), w * (0.62f + 0.22f * k), p)
            drawCircle(Ink.sun, w * 0.4f, p)
            drawCircle(Ink.ivory, w * 0.17f, p)
        }

        // النقاط
        val r = DOT_RADIUS * t.scale
        s.dots.dots.forEachIndexed { i, d ->
            val c = t.toView(d.center).off()
            when {
                s.dots.isFilled(i) -> {
                    drawCircle(Ink.coral, r, c)
                    drawCircle(Color.White.copy(alpha = 0.45f), r * 0.22f, c + Offset(r * 0.32f, -r * 0.36f))
                }
                state.guide == Guide.FULL || state.dotHint -> {
                    val on = state.phase == SessionPhase.DOTS
                    val k = if (on && !calm) pulse else 0.3f
                    drawCircle(Ink.coral.copy(alpha = if (on) 0.18f + 0.2f * k else 0.1f), r * (1f + 0.16f * k), c)
                    drawCircle(
                        Ink.coral.copy(alpha = if (on) 0.9f else 0.35f), r, c,
                        style = Stroke(r * 0.14f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(r * 0.36f, r * 0.3f))),
                    )
                }
            }
        }
        s.dots.misplaced?.let { m ->
            val c = t.toView(m).off()
            drawCircle(Ink.violet.copy(alpha = 0.35f), r * 0.9f, c)
            drawCircle(Ink.violet, r * 0.9f, c, style = Stroke(r * 0.12f))
        }

        state.demo?.let { (i, k) ->
            if (i < s.trackers.size) {
                val path = s.trackers[i].path
                val at = (path.lastIndex * k).toInt().coerceIn(1, path.lastIndex)
                drawPath(path.toPath(t, 0, at), material.base.copy(alpha = 0.55f), style = full)
                drawBrush(t.toView(path.samples[at]).off(), w, material.deep)
            } else {
                s.dots.dots.getOrNull(i - s.trackers.size)?.let { d ->
                    val c = t.toView(d.center).off()
                    drawCircle(Ink.coral.copy(alpha = 0.7f), r * min(1f, k * 1.6f), c)
                    drawBrush(c, w, Ink.coralDeep)
                }
            }
        }

        // المؤشر بجانب الإصبع لا تحته.
        state.finger?.let { drawBrush(t.toView(it).off(), w, if (state.phase == SessionPhase.STROKES) material.deep else Ink.coralDeep) }

        if (state.celebrating && picture != null) drawScene(state.letter, picture, scene.value, t, w, spot)
    }
}

/** أرض المشهد: طبقتان هادئتان من مادة الحرف في أسفل اللوحة، بتباين منخفض لا يزاحم الأثر. */
private fun DrawScope.drawBackdrop(m: Material, flow: Float) {
    for ((n, up) in listOf(0.15f, 0.08f).withIndex()) {
        val y = size.height * (1 - up)
        val amp = size.height * 0.012f
        val p = Path().apply {
            moveTo(0f, size.height)
            var x = 0f
            while (x <= size.width + 8f) {
                val a = (x / size.width * (1.4f + n * 0.8f) + n * 0.4f) * 2 * PI + if (m == Material.WATER) flow * 2 * PI else 0.0
                lineTo(x, y + amp * sin(a).toFloat())
                x += 8f
            }
            lineTo(size.width, size.height)
            close()
        }
        drawPath(p, m.shine.copy(alpha = 0.32f + 0.16f * n))
    }
}

private fun DrawScope.drawTrack(path: StrokePath, t: BoardTransform, w: Float, guide: Guide, current: Boolean) {
    val p = path.toPath(t)
    if (guide == Guide.LIGHT) {
        drawPath(
            p, Ink.navy.copy(alpha = if (current) 0.32f else 0.16f),
            style = Stroke(
                w * 0.1f, cap = StrokeCap.Round,
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(w * 0.05f, w * 0.42f)),
            ),
        )
        return
    }
    drawPath(p, Ink.sandDeep, style = Stroke(w * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(p, if (current) Color(0xFFF7EBD3) else Color(0xFFF1E2C4), style = Stroke(w * 0.94f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawArrows(path: StrokePath, from: Int, t: BoardTransform) {
    val gap = (150f / path.step).toInt()
    var i = from + gap * 2 / 3
    val a = INK_WIDTH * t.scale * 0.2f
    while (i < path.lastIndex - 4) {
        val d = path.tangent(i)
        val c = t.toView(path.samples[i])
        val n = Pt(-d.y, d.x)
        val head = Path().apply {
            moveTo(c.x - d.x * a * 0.5f + n.x * a, c.y - d.y * a * 0.5f + n.y * a)
            lineTo(c.x + d.x * a * 0.6f, c.y + d.y * a * 0.6f)
            lineTo(c.x - d.x * a * 0.5f - n.x * a, c.y - d.y * a * 0.5f - n.y * a)
        }
        drawPath(head, Ink.amber.copy(alpha = 0.75f), style = Stroke(a * 0.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        i += gap
    }
}

/** أثر الطفل: طبقات غواش وحركة خفيفة داخل المادة. */
private fun DrawScope.drawInk(p: Path, w: Float, m: Material, flow: Float, calm: Boolean) {
    fun line(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawPath(p, m.deep, style = line(w))
    drawPath(p, m.base, style = line(w * 0.84f))
    drawPath(p, lerp(m.base, m.shine, 0.28f), style = line(w * 0.46f))
    val shift = if (calm) 0f else flow
    val dash = when (m) {
        Material.ROAD -> floatArrayOf(w * 0.42f, w * 0.38f)
        Material.WATER, Material.SKY -> floatArrayOf(w * 0.5f, w * 1.1f)
        Material.NIGHT -> floatArrayOf(0.1f, w * 0.72f)
        else -> floatArrayOf(w * 0.12f, w * 0.5f)
    }
    val still = m == Material.ROAD || m == Material.NIGHT
    drawPath(
        p, m.shine.copy(alpha = 0.85f),
        style = Stroke(
            w * if (m == Material.NIGHT) 0.13f else 0.09f, cap = StrokeCap.Round,
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(dash, if (still) 0f else -shift * dash.sum()),
        ),
    )
}

/** فرشاة مائلة فوق الإصبع يسارًا ويظهر رأسها عند موضع اللمس. */
private fun DrawScope.drawBrush(at: Offset, w: Float, paint: Color) {
    drawCircle(paint.copy(alpha = 0.25f), w * 0.72f, at)
    rotate(-32f, at) {
        val top = at.y - w * 2.5f
        drawLine(Ink.brown, Offset(at.x, at.y - w * 0.95f), Offset(at.x, top), w * 0.24f, StrokeCap.Round)
        drawLine(Color(0xFFD9DEE2), Offset(at.x, at.y - w * 0.95f), Offset(at.x, at.y - w * 0.72f), w * 0.3f)
        val tip = Path().apply {
            moveTo(at.x - w * 0.17f, at.y - w * 0.74f)
            quadraticTo(at.x - w * 0.26f, at.y - w * 0.3f, at.x, at.y)
            quadraticTo(at.x + w * 0.26f, at.y - w * 0.3f, at.x + w * 0.17f, at.y - w * 0.74f)
            close()
        }
        drawPath(tip, paint)
    }
}

private fun DrawScope.stamp(picture: Painter, center: Offset, side: Float, angle: Float = 0f, sx: Float = 1f, sy: Float = 1f, alpha: Float = 1f) {
    if (side <= 1f) return
    rotate(angle, center) {
        scale(sx, sy, Offset(center.x, center.y + side / 2)) {
            translate(center.x - side / 2, center.y - side / 2) {
                with(picture) { draw(Size(side, side), alpha = alpha) }
            }
        }
    }
}

/**
 * نهاية المشهد: الكلمة تتحرك على الحرف الذي كتبه الطفل ثم تستقر بجانبه، ويظل الحرف مقروءًا.
 * [k] من 0 إلى 1 خلال ثانيتين تقريبًا.
 */
private fun DrawScope.drawScene(letter: Letter, picture: Painter, k: Float, t: BoardTransform, w: Float, spot: Pt) {
    val path = letter.tracks.strokes[0]
    val at = (path.lastIndex * k).toInt().coerceIn(0, path.lastIndex)
    val on = t.toView(path.samples[at])
    val side = w * SCENE_SIDE
    val dir = path.tangent(at)
    val wave = sin(k * 6 * PI).toFloat()
    val body = letter.tracks.bounds()
    val centre = t.toView(spot)
    when (letter.motion) {
        "swim" -> stamp(picture, Offset(on.x, on.y - side * 0.36f + wave * w * 0.06f), side, wave * 5f)
        "drive", "walk" -> {
            // تميل المركبة مع الأثر دون أن تنقلب.
            val lean = (atan2(-dir.y, -dir.x) * 180 / PI).toFloat().let { if (abs(it) > 60f) 0f else it * 0.5f }
            stamp(picture, Offset(on.x, on.y - side * 0.42f - abs(wave) * w * (if (letter.motion == "walk") 0.12f else 0.03f)), side, lean)
        }
        "roll" -> stamp(picture, Offset(on.x, on.y - side * 0.4f), side * 0.86f, -k * 720f)
        "hop" -> stamp(picture, Offset(on.x, on.y - side * 0.4f - abs(sin(k * 5 * PI)).toFloat() * w), side, wave * 4f)
        "fly" -> stamp(picture, Offset(on.x, on.y - side * 0.5f - sin(k * PI).toFloat() * w * 0.8f), side, -10f * cos(k * PI).toFloat())
        "rise" -> {
            val from = t.toView(Pt(spot.x, body.bottom + 120f))
            val e = 1 - (1 - k) * (1 - k)
            stamp(picture, Offset(centre.x, from.y + (centre.y - from.y) * e), side * (0.6f + 0.4f * e), wave * 4f)
        }
        "grow" -> for ((n, f) in listOf(0.2f, 0.5f, 0.8f).withIndex()) {
            val g = ((k - n * 0.2f) / 0.45f).coerceIn(0f, 1f)
            val p = t.toView(path.samples[(path.lastIndex * f).toInt()])
            val sz = side * 0.8f
            stamp(picture, Offset(p.x, p.y - sz * 0.42f), sz, 0f, g, g)
        }
        "wave" -> stamp(picture, centre.off(), side, sin(k * 6 * PI).toFloat() * 16f)
        "open" -> stamp(picture, centre.off(), side, 0f, 0.4f + 0.6f * min(1f, k * 1.6f), 1f)
        else -> {
            val b = min(1f, k * 2.2f)
            val over = 1f + 0.18f * sin(min(1f, k * 1.5f) * 3 * PI).toFloat() * (1 - k)
            stamp(picture, centre.off(), side * b, 0f, over, 2f - over)
        }
    }
}
