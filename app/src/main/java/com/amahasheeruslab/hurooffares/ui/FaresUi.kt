package com.amahasheeruslab.hurooffares.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amahasheeruslab.hurooffares.AppModel
import com.amahasheeruslab.hurooffares.R
import com.amahasheeruslab.hurooffares.Screen
import com.amahasheeruslab.hurooffares.engine.Activity
import com.amahasheeruslab.hurooffares.engine.Catalog
import com.amahasheeruslab.hurooffares.engine.LetterProgress
import kotlinx.coroutines.delay

@Composable
fun FaresUi(model: AppModel) {
    FaresTheme(model.prefs.calmMotion) {
        BackHandler(model.stack.size > 1) { model.back() }
        Box(Modifier.fillMaxSize().background(Ink.sand)) {
            Crossfade(model.screen, animationSpec = if (LocalCalm.current) snap() else tween(220), label = "screen") { s ->
                when (s) {
                    Screen.Home -> HomeScreen(model)
                    Screen.Library -> LibraryScreen(model)
                    Screen.Name -> NameScreen(model)
                    Screen.Adults -> AdultsScreen(model)
                    Screen.Privacy -> PrivacyScreen(model)
                    is Screen.Lesson -> LessonScreen(model, Catalog[s.letter])
                }
            }
        }
    }
}

/** هوامش شريط الحالة والفتحات وأزرار النظام. */
@Composable
fun Modifier.safe() = windowInsetsPadding(WindowInsets.safeDrawing)

/** المهر فارس بطبقات مستقلة: ذيل ورأس يتحركان بهدوء. */
@Composable
fun Foal(modifier: Modifier = Modifier, lively: Boolean = true) {
    val calm = LocalCalm.current || !lively
    val loop = rememberInfiniteTransition(label = "foal")
    val nod by loop.animateFloat(-1f, 1f, infiniteRepeatable(tween(1900), RepeatMode.Reverse), label = "nod")
    val swish by loop.animateFloat(-1f, 1f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "swish")
    val n = if (calm) 0f else nod
    val s = if (calm) 0f else swish
    Box(modifier.aspectRatio(1f)) {
        val fill = Modifier.fillMaxSize()
        Image(painterResource(R.drawable.fares_tail), null, fill.graphicsLayer {
            transformOrigin = TransformOrigin(0.78f, 0.58f)
            rotationZ = s * 7f
        })
        Image(painterResource(R.drawable.fares_body), null, fill)
        Image(painterResource(R.drawable.fares_head), null, fill.graphicsLayer {
            transformOrigin = TransformOrigin(0.47f, 0.5f)
            rotationZ = n * 2.6f
        })
        Image(painterResource(R.drawable.fares_scarf), null, fill)
    }
}

@Composable
fun HomeScreen(model: AppModel) {
    val last = Catalog.find(model.book.lastLetter)
    val target = last ?: Catalog["ba"]
    val order = Catalog.letters
    val from = order.indexOf(target)
    Box(Modifier.fillMaxSize()) {
        Image(painterResource(R.drawable.studio), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        WithSpace(Modifier.safe()) { sp ->
            val start: @Composable (Modifier) -> Unit = { m ->
                Paper(
                    { model.open(Screen.Lesson(target.id)) },
                    if (last == null) "ابدأ بحرف ${target.theName()}" else "تابع حرف ${target.theName()}",
                    m, Ink.sea, Ink.seaDeep, 36.dp,
                ) {
                    Row(
                        Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Glyph(target.glyph, 64.sp, color = Color.White)
                        Text(
                            if (last == null) "هيّا نكتب" else "نُكمل",
                            style = MaterialTheme.typography.headlineMedium, color = Color.White,
                        )
                        Icon(Icons.next, null, Modifier.size(38.dp), tint = Ink.sun)
                    }
                }
            }
            val low = sp.wide && sp.height < 420.dp
            val few = if (sp.short >= 400.dp) 5 else 4
            val mini: @Composable (Modifier) -> Unit = { m ->
                Column(m, verticalArrangement = Arrangement.spacedBy(if (low) 10.dp else 12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (k in 1..few) {
                            val l = order[(from + k) % order.size]
                            Paper({ model.open(Screen.Lesson(l.id)) }, "حرف ${l.theName()}", Modifier.weight(1f).height(if (low) 64.dp else 72.dp), corner = 20.dp) {
                                Glyph(l.glyph, if (low) 30.sp else 34.sp)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SideButton("كل الحروف", Icons.grid, Modifier.weight(1f)) { model.open(Screen.Library) }
                        SideButton("اسم فارس", Icons.pencil, Modifier.weight(1f)) { model.open(Screen.Name) }
                    }
                }
            }
            if (sp.wide) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = if (low) 2.dp else 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier.weight(1.15f).verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = if (low) 4.dp else 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (low) 8.dp else 14.dp),
                    ) {
                        Title()
                        start(Modifier.heightIn(min = if (low) 84.dp else 104.dp))
                        mini(Modifier.widthIn(max = 480.dp))
                    }
                    FoalButton(model, Modifier.weight(0.85f).fillMaxHeight().padding(top = 60.dp))
                }
            } else {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(if (sp.height > 700.dp) 56.dp else 12.dp))
                    // باب الكبار في الزاوية المقابلة، فينحاز العنوان إلى اليمين على الشاشات القصيرة.
                    Title(if (sp.height > 700.dp) Modifier else Modifier.align(Alignment.Start))
                    FoalButton(model, Modifier.weight(1f))
                    start(Modifier.heightIn(min = 104.dp))
                    Spacer(Modifier.height(20.dp))
                    mini(Modifier.widthIn(max = 560.dp))
                    Spacer(Modifier.height(8.dp))
                }
            }
            AdultsDoor(Modifier.align(Alignment.TopEnd).padding(10.dp)) { model.open(Screen.Adults) }
        }
    }
}

@Composable
private fun Title(modifier: Modifier = Modifier) = Text(
    "حروف فارس",
    modifier.semantics { heading() },
    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 34.sp, lineHeight = 46.sp),
)

@Composable
private fun FoalButton(model: AppModel, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.BottomCenter) {
        Paper(
            { model.say("hello") }, "المهر فارس يسلّم عليك",
            Modifier.fillMaxHeight().widthIn(max = 460.dp).aspectRatio(1f, matchHeightConstraintsFirst = true),
            color = Color.Transparent, edge = Color.Transparent,
        ) { Foal(Modifier.fillMaxSize()) }
    }
}

@Composable
private fun SideButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) =
    Paper(onClick, text, modifier.heightIn(min = 64.dp)) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, null, Modifier.size(28.dp), tint = Ink.sea)
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }

/** باب الكبار: ضغطة مطوّلة، والنقرة القصيرة تشرح ذلك فقط. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AdultsDoor(modifier: Modifier, onOpen: () -> Unit) {
    var hint by remember { mutableStateOf(false) }
    LaunchedEffect(hint) {
        if (hint) {
            delay(2500)
            hint = false
        }
    }
    Row(
        modifier
            .card(Ink.ivory.copy(alpha = 0.92f), 20.dp)
            .combinedClickable(
                role = Role.Button, onClickLabel = "شرح", onLongClickLabel = "فتح قسم الكبار",
                onLongClick = onOpen, onClick = { hint = true },
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp)
            .semantics(mergeDescendants = true) { contentDescription = "للكبار، اضغط مطوّلًا" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.lock, null, Modifier.size(22.dp), tint = Ink.muted)
        Text(if (hint) "اضغط مطوّلًا" else "للكبار", style = MaterialTheme.typography.bodyLarge, color = Ink.muted)
    }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconPaper(Icons.back, "رجوع", onBack)
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        trailing()
    }
}

@Composable
fun LibraryScreen(model: AppModel) {
    val big = LocalDensity.current.fontScale > 1.3f
    WithSpace(Modifier.safe()) { sp ->
        Column {
            TopBar("كل الحروف", { model.back() }) {
                if (sp.width < 380.dp || big) IconPaper(Icons.pencil, "اسم فارس", { model.open(Screen.Name) }, tint = Ink.sea)
                else SideButton("اسم فارس", Icons.pencil, Modifier) { model.open(Screen.Name) }
            }
            LazyVerticalGrid(
                GridCells.Adaptive(if (sp.tablet) 132.dp else if (big) 104.dp else 80.dp),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(Catalog.letters, key = { it.id }) { l ->
                    val p = model.book[l.id]
                    Paper({ model.open(Screen.Lesson(l.id)) }, "حرف ${l.theName()}. ${marksText(p)}", corner = 22.dp) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Glyph(l.glyph, if (sp.tablet) 58.sp else 40.sp)
                            Marks(p)
                        }
                    }
                }
            }
        }
    }
}

private fun LetterProgress.wrote() = this[Activity.TRACE].total + this[Activity.TRACE_LIGHT].total + this[Activity.FREE].total > 0

private fun marksText(p: LetterProgress) = listOfNotNull(
    "كتبته".takeIf { p.wrote() },
    "عرفته بالسمع".takeIf { p[Activity.RECOGNIZE].total > 0 },
    "وضعت نقاطه".takeIf { p[Activity.DOTS].total > 0 },
).joinToString("، ").ifEmpty { "جديد" }

/** علامات بأشكال مختلفة، لا بالألوان وحدها. */
@Composable
private fun Marks(p: LetterProgress) = Row(Modifier.height(22.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
    val m = Modifier.size(19.dp)
    if (p.wrote()) Icon(Icons.pencil, null, m, tint = Ink.sea)
    if (p[Activity.RECOGNIZE].total > 0) Icon(Icons.ear, null, m, tint = Ink.coralDeep)
    if (p[Activity.DOTS].total > 0) Icon(Icons.dots, null, m, tint = Ink.leafDeep)
}

/** اقتراح استراحة بعد ثلاثة أنشطة. الاختيار للطفل ولا شيء يبدأ وحده. */
@Composable
fun RestCard(onGo: () -> Unit, onHome: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Ink.navy.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(20.dp).widthIn(max = 440.dp).card().verticalScroll(rememberScrollState()).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Foal(Modifier.size(150.dp))
            Text("نستريح قليلًا؟", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            WideButton("إلى البيت", Icons.rest, onHome, Modifier.fillMaxWidth())
            WideButton("نُكمل اللعب", Icons.next, onGo, Modifier.fillMaxWidth(), Ink.ivory, Ink.sandDeep, Ink.navy)
        }
    }
}
