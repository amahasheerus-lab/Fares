package com.amahasheeruslab.hurooffares.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amahasheeruslab.hurooffares.AppModel
import com.amahasheeruslab.hurooffares.audio.Fx
import com.amahasheeruslab.hurooffares.engine.Activity
import com.amahasheeruslab.hurooffares.engine.BoardTransform
import com.amahasheeruslab.hurooffares.engine.Catalog
import com.amahasheeruslab.hurooffares.engine.DOT_RADIUS
import com.amahasheeruslab.hurooffares.engine.INK_WIDTH
import com.amahasheeruslab.hurooffares.engine.Letter
import com.amahasheeruslab.hurooffares.engine.ListenGame
import com.amahasheeruslab.hurooffares.engine.Pt
import kotlinx.coroutines.launch

/** رسم حر دون تقييم. المثال بجانبه للمقارنة، ولا يُحفظ الرسم في ملف. */
@Composable
fun FreeStage(model: AppModel, letter: Letter, foot: Dp, onDone: (Long) -> Unit) {
    val token = rememberToken(model)
    var finished by rememberSaveable { mutableStateOf(false) }
    var example by rememberSaveable { mutableStateOf(false) }
    val lines = model.freeInk
    val box = remember(letter) { boardBox(letter) }
    val material = Material.of(letter.id)
    LaunchedEffect(Unit) {
        if (!finished && model.freeOwner != token()) {
            lines.clear()
            model.freeOwner = token()
            model.say("free", "name_${letter.id}")
        }
    }
    Box(Modifier.fillMaxSize()) {
        Canvas(
            Modifier.fillMaxSize().padding(bottom = foot).card().systemGestureExclusion()
                .semantics { contentDescription = "مساحة رسم حرة لحرف ${letter.theName()}" }
                .pointerInput(letter) {
                    awaitEachGesture {
                        val t = BoardTransform(size.width.toFloat(), size.height.toFloat(), 0f, box)
                        fun at(o: Offset) = t.toBoard(Pt(o.x, o.y))
                        val first = awaitFirstDown()
                        val at = lines.size
                        lines += listOf(at(first.position))
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                            if (at >= lines.size) break
                            if (c.pressed) lines[at] += (c.historical.map { at(it.position) } + at(c.position))
                            c.consume()
                            if (!c.pressed) break
                        }
                    }
                },
        ) {
            val t = BoardTransform(size.width, size.height, 0f, box)
            val w = INK_WIDTH * t.scale
            for (line in lines) {
                val p = line.map(t::toView)
                if (p.size == 1 || p.maxOf { it.dist(p[0]) } < w * 0.35f) {
                    drawCircle(material.base, DOT_RADIUS * t.scale, Offset(p[0].x, p[0].y))
                } else {
                    val path = Path().apply {
                        moveTo(p[0].x, p[0].y)
                        for (i in 1 until p.size) {
                            val m = (p[i - 1] + p[i]) * 0.5f
                            quadraticTo(p[i - 1].x, p[i - 1].y, m.x, m.y)
                        }
                        lineTo(p.last().x, p.last().y)
                    }
                    drawPath(path, material.deep, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(path, material.base, style = Stroke(w * 0.82f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
        if (example || finished) {
            Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(112.dp).card(Ink.foam, 20.dp), contentAlignment = Alignment.Center) {
                MiniLetter(letter, Modifier.size(100.dp))
            }
        }
        if (!finished) Tools(foot) {
            IconPaper(Icons.brush, if (example) "أخفِ المثال" else "أظهر المثال", { example = !example }, tint = Ink.sea)
            IconPaper(Icons.erase, "امسح الرسم", { lines.clear() })
        }
        if (!finished) IconPaper(
            Icons.check, "انتهيت من الرسم",
            {
                finished = true
                model.fx(Fx.DONE)
                model.say("compare")
                onDone(token())
            },
            Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = foot + 10.dp), size = 72.dp, color = Ink.sea, edge = Ink.seaDeep, tint = Ink.ivory,
        )
    }
}

/** الحرف كما يُكتب بالمسارات نفسها، لا بخط طباعي. */
@Composable
fun MiniLetter(letter: Letter, modifier: Modifier = Modifier) {
    val box = remember(letter) { boardBox(letter) }
    Canvas(modifier) {
        val t = BoardTransform(size.width, size.height, 0f, box)
        val w = INK_WIDTH * t.scale
        for (s in letter.tracks.strokes) {
            val path = Path()
            s.samples.forEachIndexed { i, p -> t.toView(p).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
            drawPath(path, Ink.navy, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        for (d in letter.tracks.dots) t.toView(d.center).let { drawCircle(Ink.navy, DOT_RADIUS * t.scale, Offset(it.x, it.y)) }
    }
}

/** سماع الاسم والمقطع والحركات والمد والكلمة منفصلة. هذا هو المسار البديل لمن لا يرسم. */
@Composable
fun SoundsStage(model: AppModel, letter: Letter, space: Space, foot: Dp, onDone: (Long) -> Unit) {
    val token = rememberToken(model)
    var heard by rememberSaveable { mutableStateOf("") }
    fun hear(key: String, vararg clips: String) {
        model.say(*clips)
        if (key !in heard.split(' ')) {
            heard = "$heard $key".trim()
            if (heard.split(' ').containsAll(listOf("name", "word"))) onDone(token())
        }
    }
    LaunchedEffect(Unit) { if (heard.isEmpty()) model.say("name_${letter.id}") }

    val big = if (space.tablet) 54.sp else 38.sp
    Column(
        Modifier.fillMaxSize().padding(bottom = foot).card().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SoundRow("اسم الحرف") {
            SoundCard("اسم الحرف ${letter.name}", { hear("name", "name_${letter.id}") }, Modifier.weight(1f)) { Glyph(letter.name, big) }
        }
        if (letter.syllables.isNotEmpty()) SoundRow("صوته مع الحركات") {
            letter.syllables.forEachIndexed { i, s ->
                SoundCard("صوت $s", { hear("syl$i", "syl_${letter.id}_${"aiu"[i]}") }, Modifier.weight(1f)) { Glyph(s, big) }
            }
        }
        SoundRow(if (letter.syllables.isEmpty()) "الألف تمدّ الصوت" else "في الكلمة") {
            SoundCard("مقطع ${letter.wordSyllable}", { hear("syl", "syl_${letter.id}") }, Modifier.weight(0.8f)) { Glyph(letter.wordSyllable, big) }
            SoundCard("كلمة ${letter.word}", { hear("word", "word_${letter.id}") }, Modifier.weight(1.6f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Picture(letter.id, Modifier.size(56.dp))
                    WordText(letter, big * 0.86f)
                }
            }
        }
        if (letter.longWord != null) SoundRow("صوت المدّ") {
            SoundCard("مدّ ${letter.longSyllable} في ${letter.longWord}", { hear("long", "long_${letter.id}") }, Modifier.weight(1f)) {
                Glyph("${letter.longSyllable}   ${letter.longWord}", big)
            }
        }
    }
}

@Composable
private fun SoundRow(title: String, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = Ink.muted)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun SoundCard(label: String, onClick: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) =
    Paper(onClick, label, modifier.heightIn(min = 84.dp), Ink.foam, Ink.turquoise) { content() }

/** اختيار سمعي دون صورة مساعدة. */
@Composable
fun FindStage(model: AppModel, letter: Letter, done: Boolean, wide: Boolean, foot: Dp, onDone: (Boolean, Long) -> Unit) {
    val token = rememberToken(model)
    val level = rememberSaveable { ListenGame.level(model.book[letter.id][Activity.RECOGNIZE].alone) }
    val turn = rememberSaveable { model.book[letter.id][Activity.RECOGNIZE].total }
    val question = remember { ListenGame.question(letter, level, turn) }
    var wrong by rememberSaveable { mutableIntStateOf(0) }
    var hinted by rememberSaveable { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    var shaken by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val calm = LocalCalm.current
    val ask = { model.say("find_${letter.id}") }
    LaunchedEffect(Unit) { if (!done) ask() }

    fun pick(id: String) {
        if (done) return
        if (id == letter.id) {
            model.fx(Fx.DONE)
            model.say("well_${1 + turn % 2}", "name_${letter.id}", "word_${letter.id}")
            onDone(hinted || wrong > 0, token())
        } else {
            wrong++
            if (wrong >= 2) hinted = true
            model.fx(Fx.SOFT)
            model.say("name_$id", "find_${letter.id}")
            shaken = id
            if (!calm) scope.launch {
                shake.snapTo(14f)
                shake.animateTo(0f, spring(dampingRatio = 0.25f, stiffness = 500f))
            }
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AskButton("أين حرف ${letter.theName()}؟", ask, Modifier.weight(1f))
            if (!done) IconPaper(Icons.hand, "تلميح", {
                hinted = true
                model.say("look", "find_${letter.id}")
            }, tint = Ink.coralDeep)
        }
        val card: @Composable (String, Modifier) -> Unit = { id, m ->
            val l = Catalog[id]
            val right = id == letter.id
            val glow = right && (hinted || done)
            Paper(
                { pick(id) }, "حرف ${l.theName()}",
                m.graphicsLayer {
                    if (id == shaken) translationX = shake.value.dp.toPx()
                    alpha = if (done && !right) 0.5f else 1f
                },
                if (glow) Ink.foam else Ink.ivory, if (glow) Ink.sea else if (done) Color.Transparent else Ink.sandDeep, 32.dp,
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    MiniLetter(l, Modifier.fillMaxSize(0.86f).sizeIn(maxWidth = 320.dp, maxHeight = 320.dp))
                    if (glow) Icon(if (done) Icons.check else Icons.hand, null, Modifier.align(Alignment.TopStart).padding(12.dp).size(34.dp), tint = Ink.sea)
                }
            }
        }
        // الهاتف الرأسي يكدّس البطاقات فتكبر الحروف، والوضع العريض يصفّها.
        val area = Modifier.weight(1f).fillMaxWidth().padding(bottom = if (wide) 5.dp else foot)
        if (wide) Row(area, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            question.options.forEach { card(it, Modifier.weight(1f).fillMaxHeight()) }
        } else Column(area, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            question.options.forEach { card(it, Modifier.weight(1f).fillMaxWidth()) }
        }
    }
}
