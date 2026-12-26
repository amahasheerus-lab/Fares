package com.amahasheeruslab.hurooffares.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amahasheeruslab.hurooffares.AppModel
import com.amahasheeruslab.hurooffares.Screen
import com.amahasheeruslab.hurooffares.audio.Fx
import com.amahasheeruslab.hurooffares.engine.Activity
import com.amahasheeruslab.hurooffares.engine.Catalog
import com.amahasheeruslab.hurooffares.engine.DotResult
import com.amahasheeruslab.hurooffares.engine.Letter
import com.amahasheeruslab.hurooffares.engine.SessionEvent
import com.amahasheeruslab.hurooffares.engine.SessionPhase
import com.amahasheeruslab.hurooffares.engine.SessionSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class Stage(val label: String, val icon: ImageVector) {
    TRACE("نكتب مع الدليل", Icons.brush),
    LIGHT("دليل أخف", Icons.dashes),
    FREE("مساحة حرة", Icons.free),
    SOUNDS("نسمع", Icons.speaker),
    FIND("أين الحرف؟", Icons.ear),
    DOTS("نضع النقاط", Icons.dots),
}

fun Letter.stages() = Stage.entries.filter { it != Stage.DOTS || dotFamily.isNotEmpty() }

fun Letter.dotsClip() = "dots_${dotCount}_${dotZone!!.name.lowercase()}"

@Composable
fun LessonScreen(model: AppModel, letter: Letter) {
    var stage by rememberSaveable(letter.id) { mutableStateOf(Stage.TRACE) }
    var round by rememberSaveable(letter.id) { mutableIntStateOf(0) }
    var done by rememberSaveable(letter.id, stage, round) { mutableStateOf(false) }
    var dotTurn by rememberSaveable(letter.id) { mutableIntStateOf(-1) }
    var rest by remember { mutableStateOf(false) }
    var afterRest by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun proceed(action: () -> Unit) {
        if (model.restDue) {
            rest = true
            afterRest = action
            model.say("rest")
        } else action()
    }

    fun go(s: Stage) {
        model.speaker.hush()
        if (s == Stage.DOTS) dotTurn++
        stage = s
        round++
    }

    val nextLetter = Catalog.letters[(Catalog.letters.indexOf(letter) + 1) % Catalog.letters.size]
    val finish: (Activity, Boolean, Long, String) -> Unit = { a, helped, token, id ->
        model.record(token, id, a, helped)
        done = true
    }

    WithSpace(Modifier.safe()) { sp ->
        // يبدأ تمرين النقاط بحرف الدرس ثم يدور على عائلته.
        val target = letter.dotFamily.let { f ->
            if (stage != Stage.DOTS || f.isEmpty()) letter else Catalog[f[(f.indexOf(letter.id) + maxOf(dotTurn, 0)) % f.size]]
        }
        // في الوضع الرأسي صف سفلي واحد: أدوات المساعدة أثناء النشاط ثم أزرار المتابعة بعده.
        val foot = if (sp.wide) 0.dp else 82.dp
        val header: @Composable (Modifier) -> Unit = { m -> LessonCard(model, target, stage, done, m) }
        val actions: @Composable (Modifier) -> Unit = { m ->
            AnimatedVisibility(done, m, enter = fadeIn(), exit = fadeOut()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!sp.wide) IconPaper(Icons.again, "مرة أخرى", { proceed { go(stage) } })
                    val step = when (stage) {
                        Stage.TRACE, Stage.SOUNDS -> Stage.FIND
                        Stage.LIGHT -> Stage.FREE
                        Stage.FIND -> Stage.DOTS.takeIf { letter.dotFamily.isNotEmpty() }
                        else -> null
                    }
                    if (step != null) WideButton(step.label, step.icon, { proceed { go(step) } }, Modifier.weight(1f))
                    else WideButton("حرف ${nextLetter.theName()}", Icons.next, { proceed { model.swap(Screen.Lesson(nextLetter.id)) } }, Modifier.weight(1f))
                    if (!sp.wide) IconPaper(Icons.home, "إلى البيت", { model.open(Screen.Home) })
                }
            }
        }
        val body: @Composable (Modifier) -> Unit = { m ->
            Box(m) {
                androidx.compose.runtime.key(letter.id, stage, round) {
                    when (stage) {
                        Stage.TRACE, Stage.LIGHT -> TraceStage(model, letter, stage, round, done, foot) { helped, token ->
                            finish(if (stage == Stage.TRACE) Activity.TRACE else Activity.TRACE_LIGHT, helped, token, letter.id)
                        }
                        Stage.FREE -> FreeStage(model, letter, foot) { finish(Activity.FREE, false, it, letter.id) }
                        Stage.SOUNDS -> SoundsStage(model, letter, sp, if (done) foot else 0.dp) { finish(Activity.LISTEN_ONLY, false, it, letter.id) }
                        Stage.FIND -> FindStage(model, letter, done, sp.wide, foot) { helped, token -> finish(Activity.RECOGNIZE, helped, token, letter.id) }
                        Stage.DOTS -> {
                            DotsStage(model, target, done, foot) { helped, token -> finish(Activity.DOTS, helped, token, target.id) }
                        }
                    }
                }
            }
        }
        // النشاط يُستدعى من موضع واحد في الوضعين. حالته المحفوظة مرتبطة بموضعه، فلو تفرّع لضاع نصف الحرف عند الدوران.
        val gap = Arrangement.spacedBy(if (sp.wide) 12.dp else 10.dp)
        Row(
            Modifier.fillMaxSize().padding(horizontal = if (sp.wide) 10.dp else 12.dp, vertical = if (sp.wide) 10.dp else 8.dp),
            horizontalArrangement = gap,
        ) {
            if (sp.wide) Column(
                Modifier.width(if (sp.tablet) 300.dp else 236.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = gap,
            ) {
                Row(horizontalArrangement = gap) {
                    IconPaper(Icons.back, "رجوع", { model.back() })
                    if (done) {
                        IconPaper(Icons.again, "مرة أخرى", { proceed { go(stage) } })
                        IconPaper(Icons.home, "إلى البيت", { model.open(Screen.Home) })
                    }
                }
                header(Modifier.fillMaxWidth())
                actions(Modifier.fillMaxWidth())
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = gap) {
                if (!sp.wide) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconPaper(Icons.back, "رجوع", { model.back() })
                    header(Modifier.weight(1f))
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    body(Modifier.fillMaxSize())
                    if (!sp.wide) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(72.dp), contentAlignment = Alignment.Center) {
                        actions(Modifier.fillMaxWidth())
                    }
                }
                if (!sp.wide) StageBar(letter, stage, 0, Modifier.fillMaxWidth()) { go(it) }
            }
            if (sp.wide) StageBar(letter, stage, if (sp.height < 440.dp) 2 else 1, Modifier.fillMaxHeight()) { go(it) }
        }
        if (rest) RestCard(
            onGo = {
                rest = false
                model.rested()
                afterRest?.invoke()
            },
            onHome = {
                model.rested()
                model.open(Screen.Home)
            },
        )
    }
}

/** صورة الكلمة واسم الحرف. تختفي الإجابة أثناء «أين الحرف؟» و«ضع النقاط». */
@Composable
private fun LessonCard(model: AppModel, letter: Letter, stage: Stage, done: Boolean, modifier: Modifier) {
    val quiz = stage == Stage.FIND || stage == Stage.DOTS
    if (quiz && !done) {
        Row(modifier.card().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Foal(Modifier.size(72.dp))
            Text(if (stage == Stage.FIND) "اسمع واختر" else "ضع النقاط", style = MaterialTheme.typography.titleLarge)
        }
        return
    }
    Paper(
        { model.say("name_${letter.id}", "syl_${letter.id}", "word_${letter.id}") },
        "اسمع: ${letter.name}، ${letter.word}", modifier, corner = 26.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Picture(letter.id, Modifier.size(76.dp))
            Column(Modifier.weight(1f)) {
                if (done) WordText(letter, 34.sp) else Text(letter.name, style = MaterialTheme.typography.headlineMedium)
            }
            Icon(Icons.speaker, null, Modifier.size(30.dp), tint = Ink.sea)
        }
    }
}

@Composable
private fun StageBar(letter: Letter, now: Stage, columns: Int, modifier: Modifier, onPick: (Stage) -> Unit) {
    val chip: @Composable (Stage, Modifier) -> Unit = { s, m ->
        val on = s == now
        Box(
            m.clip(RoundedCornerShape(20.dp))
                .background(if (on) Ink.foam else Ink.ivory)
                .border(if (on) 3.dp else 1.5.dp, if (on) Ink.sea else Ink.sandDeep, RoundedCornerShape(20.dp))
                .clickable(role = Role.Tab) { onPick(s) }
                .semantics {
                    contentDescription = s.label
                    selected = on
                },
            contentAlignment = Alignment.Center,
        ) { Icon(s.icon, null, Modifier.size(32.dp), tint = if (on) Ink.sea else Ink.navy) }
    }
    if (columns > 0) {
        val stages = letter.stages()
        val rows = (stages.size + columns - 1) / columns
        Row(modifier.verticalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            stages.chunked(rows).forEach { part ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { part.forEach { chip(it, Modifier.size(64.dp)) } }
            }
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            letter.stages().forEach { chip(it, Modifier.weight(1f).height(64.dp)) }
        }
    }
}

/** رقم النشاط محفوظ عبر الدوران، ويصدر مرة واحدة لكل محاولة. */
@Composable
fun rememberToken(model: AppModel): () -> Long {
    var token by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { if (token == 0L) token = model.issueToken() }
    return { if (token == 0L) model.issueToken().also { token = it } else token }
}

@Composable
private fun rememberBoard(letter: Letter, guide: Guide, start: SessionSnapshot? = null): BoardState = rememberSaveable(
    saver = Saver<BoardState, String>(
        // ظهور التلميح يحدد عمل الضغطة التالية على «ساعدني»، فيُحفظ كما هو.
        save = { (if (it.dotHint) "1" else "0") + it.session.snapshot().encode() },
        restore = { text ->
            BoardState(letter, guide).apply {
                SessionSnapshot.decode(text.drop(1))?.let {
                    session.restore(it)
                    dotHint = text[0] == '1'
                }
                touched()
            }
        },
    ),
) { BoardState(letter, guide).apply { start?.let(session::restore); touched() } }

@Composable
private fun TraceStage(model: AppModel, letter: Letter, stage: Stage, round: Int, done: Boolean, foot: Dp, onDone: (Boolean, Long) -> Unit) {
    val board = rememberBoard(letter, if (stage == Stage.TRACE) Guide.FULL else Guide.LIGHT)
    val token = rememberToken(model)
    val scope = rememberCoroutineScope()
    var show by remember { mutableStateOf<Job?>(null) }

    fun demo(slow: Boolean, all: Boolean, after: () -> Unit = {}) {
        show?.cancel()
        show = scope.launch {
            try {
                val strokes = letter.tracks.strokes
                val first = if (all) 0 else board.session.strokeIndex
                for (i in first until strokes.size + letter.dotCount) {
                    if (!all && i > board.session.strokeIndex) break
                    val ms = if (i < strokes.size) (strokes[i].length / (if (slow) 0.36f else 0.62f)).toInt() else 480
                    Animatable(0f).animateTo(1f, tween(ms, delayMillis = 160, easing = LinearEasing)) { board.demo = i to value }
                }
                after()
            } finally {
                board.demo = null
            }
        }
    }

    LaunchedEffect(Unit) {
        board.celebrating = done
        if (done || board.session.let { it.strokeIndex > 0 || (it.current?.progress ?: -1) >= 0 }) return@LaunchedEffect
        if (stage == Stage.TRACE) {
            if (round == 0) model.say("name_${letter.id}", "syl_${letter.id}", "word_${letter.id}")
            demo(slow = false, all = true) { model.say("your_turn") }
        } else model.say("name_${letter.id}", "your_turn")
    }

    val handle: (SessionEvent) -> Unit = { e ->
        when (e) {
            is SessionEvent.StrokeDone -> {
                model.fx(Fx.DROP)
                model.say("continue_here")
            }
            SessionEvent.BodyDone -> {
                model.fx(Fx.DROP)
                model.say(letter.dotsClip())
            }
            is SessionEvent.Dot -> when (e.result) {
                DotResult.PLACED -> model.fx(Fx.DROP)
                DotResult.DUPLICATE -> model.say("dot_same")
                DotResult.WRONG_SIDE, DotResult.MISS -> {
                    board.dotHint = true
                    model.say(letter.dotsClip())
                }
                else -> Unit
            }
            is SessionEvent.StrokeRetry -> {
                model.say("calm")
                if (e.showSlowExample) demo(slow = true, all = false)
            }
            SessionEvent.Helped -> {
                model.say("watch")
                demo(slow = true, all = false)
            }
            SessionEvent.LetterDone -> {
                model.fx(Fx.DONE)
                board.celebrating = true
                model.say("well_${1 + round % 3}", "syl_${letter.id}", "word_${letter.id}")
                onDone(board.session.assisted, token())
            }
            SessionEvent.None -> Unit
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(bottom = foot).card()) {
            LetterBoard(
                board, picture = picturePainter(letter.id), interactive = !done,
                onTouch = {
                    show?.cancel()
                    show = null
                },
                onEvent = handle,
            )
        }
        if (!done) Helpers(
            foot,
            onWatch = {
                board.session.markAssisted()
                model.say("watch")
                demo(slow = true, all = true)
            },
            onHelp = {
                show?.cancel()
                val e = board.session.assistStep()
                board.touched()
                handle(e)
            },
        )
    }
}

/** تلميح وإكمال بمساعدة، متاحان دائمًا ويُسجَّلان كمساعدة. */
@Composable
fun BoxScope.Helpers(foot: Dp, onWatch: (() -> Unit)?, onHelp: () -> Unit) {
    Tools(foot) {
        if (onWatch != null) IconPaper(Icons.brush, "شاهد القلم ببطء", onWatch, tint = Ink.sea)
        IconPaper(Icons.hand, "ساعدني في هذه الخطوة", onHelp, tint = Ink.coralDeep)
    }
}

/** أدوات النشاط: صف أسفل اللوحة ومعه فارس في الوضع الرأسي، وعمود داخل اللوحة في الوضع العريض. */
@Composable
fun BoxScope.Tools(foot: Dp, content: @Composable () -> Unit) {
    if (foot > 0.dp) {
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(72.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
            Spacer(Modifier.weight(1f))
            Foal(Modifier.size(72.dp))
        }
    } else {
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

@Composable
private fun DotsStage(model: AppModel, target: Letter, done: Boolean, foot: Dp, onDone: (Boolean, Long) -> Unit) {
    val board = rememberBoard(target, Guide.BODY_ONLY, SessionSnapshot.bodyDone(target.tracks))
    val token = rememberToken(model)
    val ask = { model.say("put_dots", "name_${target.id}") }
    LaunchedEffect(Unit) { if (!done) ask() }

    val handle: (SessionEvent) -> Unit = { e ->
        when (e) {
            is SessionEvent.Dot -> when (e.result) {
                DotResult.PLACED -> model.fx(Fx.DROP)
                DotResult.DUPLICATE -> model.say("dot_same")
                DotResult.WRONG_SIDE, DotResult.MISS -> {
                    model.fx(Fx.SOFT)
                    model.say(target.dotsClip())
                    if (board.session.dots.mistakes >= 2) board.dotHint = true
                }
                else -> Unit
            }
            SessionEvent.LetterDone -> {
                model.fx(Fx.DONE)
                board.celebrating = true
                model.say(target.dotsClip(), "name_${target.id}")
                onDone(board.session.assisted, token())
            }
            else -> Unit
        }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AskButton("ضع نقاط ${target.theName()}", ask)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Box(Modifier.fillMaxSize().padding(bottom = foot).card()) {
                LetterBoard(board, picture = picturePainter(target.id), interactive = !done, onEvent = handle)
            }
            if (!done) Helpers(
                foot,
                onWatch = null,
                onHelp = {
                    if (!board.dotHint) {
                        board.dotHint = true
                        board.session.markAssisted()
                        model.say(target.dotsClip())
                    } else {
                        val e = board.session.assistStep()
                        board.touched()
                        handle(e)
                    }
                },
            )
        }
    }
}

/** زر السؤال: يعيد السماع عند اللمس. */
@Composable
fun AskButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    WideButton(text, Icons.speaker, onClick, modifier.fillMaxWidth(), Ink.sun, Ink.amber, Ink.navy)
