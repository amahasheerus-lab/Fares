package com.amahasheeruslab.hurooffares.ui

import android.app.KeyguardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amahasheeruslab.hurooffares.AppModel
import com.amahasheeruslab.hurooffares.BuildConfig
import com.amahasheeruslab.hurooffares.Screen
import com.amahasheeruslab.hurooffares.audio.Fx
import com.amahasheeruslab.hurooffares.engine.Activity
import com.amahasheeruslab.hurooffares.engine.Advice
import com.amahasheeruslab.hurooffares.engine.Catalog
import com.amahasheeruslab.hurooffares.engine.LetterProgress
import com.amahasheeruslab.hurooffares.engine.ParentPin
import com.amahasheeruslab.hurooffares.engine.Tally
import com.amahasheeruslab.hurooffares.engine.advice
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

fun adviceText(a: Advice): String {
    fun n(id: String) = plain(Catalog[id].name)
    return when (a) {
        Advice.Start -> "ابدؤوا بحرف الباء معًا، ثم اسألوا الطفل: أين النقطة؟"
        is Advice.PracticeOnPaper -> "جرّبوا التفريق بين ${Catalog[a.a].glyph} و${Catalog[a.b].glyph} على الورق."
        is Advice.TryLight -> "نجح التتبّع المستقل مرتين في حرف ${n(a.id)}. جرّبوا «دليل أخف»."
        is Advice.Revisit -> "مرّت أيام على حرف ${n(a.id)}. راجعوه دقيقة واحدة."
        is Advice.TryRecognize -> "جرّبوا «أين الحرف؟» مع حرف ${n(a.id)}."
        is Advice.Next -> "الحرف التالي المقترح ${n(a.id)}، والاختيار للطفل."
    }
}

@Composable
fun AdultsScreen(model: AppModel) {
    val today = remember { LocalDate.now().toEpochDay() }
    var gate by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val touched = Catalog.letters.filter { model.book[it.id].touched }
    val section = Modifier.fillMaxWidth().widthIn(max = 720.dp)

    val list = rememberLazyListState()
    val locked = LocalContext.current.getSystemService(KeyguardManager::class.java).isDeviceSecure
    if (!confirm && (!gate || locked)) Box(Modifier.fillMaxSize().safe(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 760.dp), list,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { TopBar("للكبار", { model.back() }) }
            item {
                Column(section.card(Ink.foam).padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Heading("اقتراح اليوم")
                    Text(adviceText(model.book.advice(today)), style = MaterialTheme.typography.bodyLarge)
                }
            }
            item { Heading("ملخص التعلّم على هذا الجهاز") }
            if (touched.isEmpty()) item { Text("يظهر الملخص بعد أول نشاط.", style = MaterialTheme.typography.bodyLarge, color = Ink.muted) }
            items(touched, key = { it.id }) { l -> SummaryRow(l.glyph, plain(l.name), model.book[l.id]) }
            item {
                Text(
                    "«وحده» يعني دون تلميح أو مساعدة. الرسم الحر لا يُقيَّم. الأرقام وصف لما جرى في التطبيق، وليست تشخيصًا لمستوى الطفل.",
                    section, style = MaterialTheme.typography.bodyMedium, color = Ink.muted,
                )
            }
            item {
                Column(section.card().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Heading("الصوت والحركة")
                    Volume("صوت الإرشاد", model.prefs.voice, { model.change(model.prefs.copy(voice = it)) }) { model.say("well_1") }
                    Volume("المؤثرات", model.prefs.effects, { model.change(model.prefs.copy(effects = it)) }) { model.fx(Fx.DONE) }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            .toggleable(model.prefs.calmMotion, role = Role.Switch) { model.change(model.prefs.copy(calmMotion = it)) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("تقليل الحركة", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Switch(model.prefs.calmMotion, null)
                    }
                }
            }
            item {
                Column(section.card().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Heading("الخصوصية والبيانات")
                    Text("كل شيء يبقى على الجهاز. لا حساب ولا إعلانات ولا اتصال بالإنترنت.", style = MaterialTheme.typography.bodyLarge)
                    WideButton("سياسة الخصوصية والتراخيص", Icons.lock, { model.open(Screen.Privacy) }, Modifier.fillMaxWidth(), Ink.ivory, Ink.sandDeep, Ink.navy)
                    WideButton("مسح التقدّم", Icons.erase, { gate = true }, Modifier.fillMaxWidth(), Ink.coralDeep, androidx.compose.ui.graphics.Color(0xFF8A2F20))
                }
            }
            item { Text("الإصدار ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium, color = Ink.muted) }
        }
    }
    if (gate) AdultGate(model, onPass = {
        gate = false
        confirm = true
    }, onCancel = { gate = false })
    if (confirm) ConfirmErase(onErase = {
        model.eraseProgress()
        confirm = false
    }, onCancel = { confirm = false })
}

@Composable
private fun Heading(text: String) = Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)

private val dayFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ar-u-nu-latn"))

@Composable
private fun SummaryRow(glyph: String, name: String, p: LetterProgress) {
    Row(
        Modifier.fillMaxWidth().card(corner = 22.dp).padding(14.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(glyph, 40.sp)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.labelLarge)
            TallyLine("التعرّف بالسمع", p[Activity.RECOGNIZE])
            TallyLine("التتبّع", p[Activity.TRACE])
            TallyLine("بالدليل الأخف", p[Activity.TRACE_LIGHT])
            TallyLine("وضع النقاط", p[Activity.DOTS])
            CountLine("رسم حر", p[Activity.FREE].total)
            CountLine("استماع", p[Activity.LISTEN_ONLY].total)
            CountLine("محطة الاسم", p[Activity.NAME].total)
            Text("آخر مراجعة ${LocalDate.ofEpochDay(p.lastDay).format(dayFormat)}", style = MaterialTheme.typography.bodyMedium, color = Ink.muted)
        }
    }
}

@Composable
private fun TallyLine(label: String, t: Tally) {
    if (t.total > 0) Text("$label: وحده ${t.alone} · بمساعدة ${t.helped}", style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun CountLine(label: String, n: Int) {
    if (n > 0) Text("$label: $n", style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun Volume(label: String, value: Float, onChange: (Float) -> Unit, onTry: () -> Unit) = Column {
    Text(label, style = MaterialTheme.typography.bodyLarge)
    Slider(value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = label }, onValueChangeFinished = onTry, steps = 9)
}

/** سؤال للكبار يملأ الشاشة بدل نافذة منبثقة: لا يبقى شيء خلفه لقارئ الشاشة، ويتسع مع لوحة المفاتيح والخط الكبير. */
@Composable
private fun Question(
    onCancel: () -> Unit,
    title: String,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
) {
    BackHandler(onBack = onCancel)
    Box(Modifier.fillMaxSize().background(Ink.sand).safe(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(16.dp).widthIn(max = 520.dp).card().verticalScroll(rememberScrollState()).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Heading(title)
            text()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                dismissButton()
                confirmButton()
            }
        }
    }
}

/** قفل الجهاز عبر النظام إن وُجد، وإلا رمز محلي يضبطه البالغ. */
@Composable
private fun AdultGate(model: AppModel, onPass: () -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val keyguard = remember { context.getSystemService(KeyguardManager::class.java) }
    if (keyguard.isDeviceSecure) {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == android.app.Activity.RESULT_OK) onPass() else onCancel()
        }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            @Suppress("DEPRECATION")
            val intent = keyguard.createConfirmDeviceCredentialIntent("تأكيد الكبار", "أكّد قفل الجهاز لمتابعة مسح التقدّم.")
            if (intent != null) launcher.launch(intent) else onCancel()
        }
        return
    }
    var entry by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    val creating = !model.hasPin
    Question(
        onCancel, if (creating) "إعداد رمز للكبار" else "رمز الكبار",
        text = {
            Text(
                if (creating) "لا يوجد قفل على هذا الجهاز. اختر رمزًا من 4 إلى 8 أرقام لا يعرفه الطفل. لا يمكن استرجاعه من التطبيق."
                else "أدخل الرمز لمتابعة مسح التقدّم.",
                style = MaterialTheme.typography.bodyLarge,
            )
            PinField("الرمز", entry) { entry = it }
            if (creating) PinField("الرمز مرة أخرى", again) { again = it }
            note?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Ink.coralDeep) }
        },
        confirmButton = {
            TextButton({
                if (creating) when {
                    !ParentPin.valid(entry) -> note = "الرمز من 4 إلى 8 أرقام."
                    entry != again -> note = "الرمزان غير متطابقين."
                    else -> {
                        model.createPin(entry)
                        entry = ""
                        again = ""
                        note = "حُفظ الرمز. أدخله الآن للمتابعة."
                    }
                } else when (val r = model.checkPin(entry)) {
                    is ParentPin.Check.Ok -> onPass()
                    is ParentPin.Check.Wait -> note = "انتظر ${r.seconds} ثانية ثم حاول."
                    else -> {
                        entry = ""
                        note = "الرمز غير صحيح."
                    }
                }
            }) { Text(if (creating) "حفظ الرمز" else "متابعة", style = MaterialTheme.typography.labelLarge) }
        },
        dismissButton = { TextButton(onCancel) { Text("إلغاء", style = MaterialTheme.typography.labelLarge) } },
    )
}

@Composable
private fun PinField(label: String, value: String, onChange: (String) -> Unit) = OutlinedTextField(
    value, { onChange(westernDigits(it).take(8)) }, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
)

/** تقبل الأرقام العربية المشرقية من لوحة المفاتيح. */
fun westernDigits(s: String) = s.mapNotNull { c -> Character.digit(c, 10).takeIf { it >= 0 }?.let { '0' + it } }.joinToString("")

/** تأكيد ثانٍ يحتاج قراءة وكتابة كلمة، فلا يكفي ضغط متكرر من الطفل. */
@Composable
private fun ConfirmErase(onErase: () -> Unit, onCancel: () -> Unit) {
    var word by remember { mutableStateOf("") }
    Question(
        onCancel, "مسح كل التقدّم؟",
        text = {
            Text("لا يمكن التراجع. تبقى الإعدادات والرمز. اكتب كلمة «مسح» للتأكيد.", style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(word, { word = it }, Modifier.fillMaxWidth(), label = { Text("كلمة التأكيد") }, singleLine = true)
        },
        confirmButton = {
            TextButton(onErase, enabled = plain(word).trim() == "مسح") { Text("مسح نهائي", style = MaterialTheme.typography.labelLarge) }
        },
        dismissButton = { TextButton(onCancel) { Text("إبقاء التقدّم", style = MaterialTheme.typography.labelLarge) } },
    )
}

@Composable
fun PrivacyScreen(model: AppModel) {
    val context = LocalContext.current
    val text = remember { context.assets.open("privacy.txt").bufferedReader().use { it.readText() } }
    val licences = remember {
        context.assets.list("licenses").orEmpty().sorted().map { f ->
            f.removeSuffix(".txt") to context.assets.open("licenses/$f").bufferedReader().use { it.readText().removePrefix("\uFEFF") }
        }
    }
    Box(Modifier.fillMaxSize().safe(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 760.dp), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { TopBar("الخصوصية", { model.back() }) }
            items(text.split("\n\n")) { p ->
                if (p.startsWith("# ")) Heading(p.removePrefix("# ")) else Text(p.trim(), style = MaterialTheme.typography.bodyLarge)
            }
            item { Heading("تراخيص") }
            items(licences) { (name, body) ->
                Text(name, style = MaterialTheme.typography.labelLarge)
                Text(body, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, lineHeight = 18.sp), color = Ink.muted)
            }
        }
    }
}
