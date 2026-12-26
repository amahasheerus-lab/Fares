package com.amahasheeruslab.hurooffares.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amahasheeruslab.hurooffares.AppModel
import com.amahasheeruslab.hurooffares.Screen
import com.amahasheeruslab.hurooffares.audio.Fx
import com.amahasheeruslab.hurooffares.engine.Activity
import com.amahasheeruslab.hurooffares.engine.Catalog
import com.amahasheeruslab.hurooffares.engine.NameStation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** محطة الاسم: أربع بطاقات تتحول إلى كلمة عربية واحدة متصلة حسب قواعد الخط. */
@Composable
fun NameScreen(model: AppModel) {
    var round by rememberSaveable { mutableIntStateOf(0) }
    androidx.compose.runtime.key(round) { Station(model) { round++ } }
}

@Composable
private fun Station(model: AppModel, again: () -> Unit) {
    var placed by rememberSaveable { mutableIntStateOf(0) }
    var misses by rememberSaveable { mutableIntStateOf(0) }
    val token = rememberToken(model)
    val station = remember { NameStation().apply { restore(placed) } }
    val complete = placed == NameStation.NAME.size
    val trot = remember { Animatable(if (complete) 1f else 0f) }
    val calm = LocalCalm.current
    LaunchedEffect(Unit) { if (placed == 0) model.say("station") }
    LaunchedEffect(complete) { if (complete && !calm) trot.animateTo(1f, tween(2000, easing = FastOutSlowInEasing)) }

    fun pick(id: String) {
        if (station.pick(id)) {
            placed = station.placed
            if (station.isComplete) {
                model.fx(Fx.DONE)
                model.say("name_$id", "fares")
                model.record(token(), "fa", Activity.NAME, misses >= 2)
            } else {
                model.fx(Fx.CARD)
                model.say("name_$id")
            }
        } else {
            misses++
            model.fx(Fx.SOFT)
            station.next?.let { model.say("name_$it") }
        }
    }

    WithSpace(Modifier.safe()) { sp ->
        Column {
            TopBar("اسم فارس", { model.back() }) { if (complete) IconPaper(Icons.again, "مرة أخرى", again) }
            val low = sp.wide && !sp.tablet
            val foal: @Composable (Modifier) -> Unit = { m ->
                Foal(
                    m.graphicsLayer {
                        // يعدو من اليمين إلى مكانه.
                        val k = trot.value
                        if (complete && k < 1f) {
                            translationX = (1 - k) * size.width * 0.9f
                            translationY = -abs(sin(k * 6 * PI)).toFloat() * 16.dp.toPx()
                            rotationZ = sin(k * 6 * PI).toFloat() * 3f
                        }
                    },
                )
            }
            val cards: @Composable () -> Unit = {
                Box(
                    Modifier.widthIn(max = 620.dp).fillMaxWidth().card().heightIn(min = if (low) 104.dp else 124.dp).padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (complete) {
                        Paper({ model.say("fares") }, "فارس، كلمة واحدة متصلة", color = Ink.ivory, edge = Ink.ivory) {
                            Glyph(NameStation.WORD, if (sp.tablet) 104.sp else if (low) 60.sp else 76.sp, Modifier.padding(horizontal = 24.dp), Ink.sea)
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NameStation.NAME.forEachIndexed { i, id ->
                                Box(
                                    Modifier.weight(1f).widthIn(max = 120.dp).heightIn(min = 96.dp)
                                        .card(if (i < placed) Ink.foam else Ink.sand, 20.dp, if (i == placed) Ink.sea else Ink.sandDeep)
                                        .semantics(mergeDescendants = true) {
                                            contentDescription = if (i < placed) "وُضع ${plain(Catalog[id].name)}" else "مكان الحرف ${i + 1}"
                                        },
                                    contentAlignment = Alignment.Center,
                                ) { if (i < placed) Glyph(Catalog[id].glyph, 48.sp) }
                            }
                        }
                    }
                }
                if (!complete) {
                    Row(Modifier.widthIn(max = 620.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NameStation.SHUFFLED.forEach { id ->
                            val used = NameStation.NAME.indexOf(id) < placed
                            val hint = misses >= 2 && id == station.next
                            Paper(
                                { if (!used) pick(id) }, "بطاقة ${plain(Catalog[id].name)}",
                                Modifier.weight(1f).heightIn(min = if (low) 84.dp else 104.dp).graphicsLayer { alpha = if (used) 0.3f else 1f },
                                if (hint) Ink.foam else Ink.ivory, if (hint) Ink.sea else if (used) Color.Transparent else Ink.sandDeep, enabled = !used,
                            ) { Glyph(Catalog[id].glyph, 52.sp) }
                        }
                    }
                } else {
                    Row(Modifier.widthIn(max = 620.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Paper({ model.say("fa_short") }, "صوت قصير فَ", Modifier.weight(1f).heightIn(min = if (low) 76.dp else 92.dp), Ink.foam, Ink.turquoise) { Glyph("فَ", 46.sp) }
                        Paper({ model.say("fa_long") }, "صوت طويل فَا", Modifier.weight(1f).heightIn(min = if (low) 76.dp else 92.dp), Ink.foam, Ink.turquoise) { Glyph("فَا", 46.sp) }
                        Paper({ model.say("fa_forms") }, "شكل الفاء وحدها وفي أول الكلمة", Modifier.weight(1.3f).heightIn(min = if (low) 76.dp else 92.dp), Ink.foam, Ink.turquoise) {
                            // الواصل الصفري يعرض شكل أول الكلمة دون رسم وصلة يدويًا.
                            Glyph("ف ← ف\u200D", if (sp.width < 380.dp) 30.sp else 34.sp)
                        }
                    }
                    if (!low) Text(
                        "المس البطاقات لتسمع الفرق بين فَ القصيرة وفَا الطويلة، وشكل الفاء وحدها وفي أول الكلمة.",
                        Modifier.widthIn(max = 560.dp), style = MaterialTheme.typography.bodyMedium, color = Ink.muted, textAlign = TextAlign.Center,
                    )
                    WideButton("نكتب حرف السين", Icons.next, { model.swap(Screen.Lesson("sin")) })
                }
            }
            if (sp.wide) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Column(
                        Modifier.weight(1.6f).verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (low) 10.dp else 18.dp),
                    ) { cards() }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { foal(Modifier.sizeIn(maxWidth = 380.dp, maxHeight = 380.dp)) }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    foal(Modifier.size(if (sp.tablet) 300.dp else (sp.height * 0.3f).coerceIn(130.dp, 260.dp)))
                    cards()
                }
            }
        }
    }
}
