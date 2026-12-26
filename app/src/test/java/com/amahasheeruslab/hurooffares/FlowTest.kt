package com.amahasheeruslab.hurooffares

import android.app.KeyguardManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.amahasheeruslab.hurooffares.data.ProgressStore
import com.amahasheeruslab.hurooffares.engine.Activity
import com.amahasheeruslab.hurooffares.engine.Catalog
import com.amahasheeruslab.hurooffares.engine.Pt
import com.amahasheeruslab.hurooffares.engine.Tally
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-w411dp-h891dp-420dpi")
class FlowTest {
    private lateinit var speaker: FakeSpeaker

    init {
        FaresApp.speakerFactory = { FakeSpeaker().also { speaker = it } }
    }

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val model get() = ViewModelProvider(rule.activity)[AppModel::class.java]
    private val ba = Catalog["ba"]
    private fun tap(label: String) {
        rule.onNodeWithContentDescription(label).performClick()
        rule.waitForIdle()
    }

    private fun openBa() = tap("ابدأ بحرف الباء")
    private fun saved() = ProgressStore(rule.activity.noBackupFilesDir).load()

    @Test
    fun `دقيقة الباء كاملة من أول فتح`() {
        openBa()
        assertEquals(listOf("name_ba", "syl_ba", "word_ba"), speaker.said.first())
        rule.trace(ba)
        assertEquals(listOf("dots_1_below"), speaker.said.last())
        rule.dot(ba, ba.tracks.dots[0].center)
        assertEquals(listOf("well_1", "syl_ba", "word_ba"), speaker.said.last())
        assertEquals(Tally(1, 0), saved()["ba"][Activity.TRACE])

        // الاختيار الأول بين ب وس دون صورة مساعدة.
        rule.onAllNodesWithContentDescription("أين الحرف؟")[0].performClick()
        rule.waitForIdle()
        assertEquals(listOf("find_ba"), speaker.said.last())
        rule.onNodeWithContentDescription("حرف السين").assertIsDisplayed()
        tap("حرف الباء")
        assertEquals(Tally(1, 0), saved()["ba"][Activity.RECOGNIZE])
        assertEquals("ba", saved().lastLetter)
    }

    @Test
    fun `الزيارة التالية تفرق بين ب وت مع تبديل المكان`() {
        openBa()
        fun ask() {
            rule.onAllNodesWithContentDescription("أين الحرف؟")[0].performClick()
            rule.waitForIdle()
        }
        fun at(d: String) = rule.onNodeWithContentDescription(d).fetchSemanticsNode().positionInRoot.let { it.x + it.y }
        ask()
        val firstOrder = at("حرف الباء") > at("حرف السين")
        tap("حرف الباء")
        tap("مرة أخرى")
        val secondOrder = at("حرف الباء") > at("حرف التاء")
        assertTrue(firstOrder != secondOrder)
        tap("حرف التاء")
        tap("حرف الباء")
        assertEquals(Tally(1, 1), saved()["ba"][Activity.RECOGNIZE])
    }

    @Test
    fun `الدوران في منتصف الضربة وبعد الإكمال لا يفقد ولا يضاعف`() {
        openBa()
        rule.trace(ba, to = 0.5f)
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        rule.trace(ba, from = 0.47f)
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        rule.dot(ba, ba.tracks.dots[0].center)
        assertEquals(Tally(1, 0), saved()["ba"][Activity.TRACE])
        repeat(2) {
            rule.activityRule.scenario.recreate()
            rule.waitForIdle()
        }
        assertEquals(Tally(1, 0), saved()["ba"][Activity.TRACE])
        rule.onNodeWithContentDescription("مرة أخرى").assertIsDisplayed()
    }

    /** دوران حقيقي يغيّر تخطيط الشاشة، لا إعادة إنشاء في الاتجاه نفسه. */
    @Test
    fun `تغيير الاتجاه يحفظ النشاط الجاري في كل مرحلة`() {
        fun turn(q: String) {
            RuntimeEnvironment.setQualifiers(q)
            rule.activityRule.scenario.recreate()
            rule.waitForIdle()
        }
        val land = "ar-w891dp-h411dp-land-xhdpi"
        val port = "ar-w411dp-h891dp-port-xhdpi"
        turn(port)
        openBa()
        rule.trace(ba, to = 0.5f)
        turn(land)
        rule.trace(ba, from = 0.47f)
        turn(port)
        rule.dot(ba, ba.tracks.dots[0].center)
        assertEquals(Tally(1, 0), saved()["ba"][Activity.TRACE])
        turn(land)
        assertEquals(Tally(1, 0), saved()["ba"][Activity.TRACE])
        // خطأ واحد قبل الدوران يبقى محسوبًا بعده.
        rule.onAllNodesWithContentDescription("أين الحرف؟")[0].performClick()
        rule.waitForIdle()
        tap("حرف السين")
        turn(port)
        tap("حرف الباء")
        assertEquals(Tally(0, 1), saved()["ba"][Activity.RECOGNIZE])
    }

    @Test
    fun `الدوران لا يغسل ضربة خرجت بعيدا عن الحرف`() {
        val line = ba.tracks.strokes[0].samples
        val out = (0..60).map { line[29] + Pt(0f, -it * 7f) }
        openBa()
        rule.drag(ba, line.take(30) + out + out.reversed())
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        rule.drag(ba, line.drop(27))
        assertFalse("لم يكتمل الجسم", speaker.said.last() == listOf("dots_1_below"))
        rule.trace(ba)
        assertEquals(listOf("dots_1_below"), speaker.said.last())
        rule.dot(ba, ba.tracks.dots[0].center)
        assertEquals("سُجّلت المساعدة", Tally(0, 1), saved()["ba"][Activity.TRACE])
    }

    @Test
    fun `سحبة تذهب وتعود إلى النقطة لا تكملها`() {
        openBa()
        rule.trace(ba)
        val c = ba.tracks.dots[0].center
        val out = (0..12).map { c + Pt(-it * 20f, 0f) }
        rule.drag(ba, out + out.reversed())
        assertEquals(Tally(), saved()["ba"][Activity.TRACE])
        rule.dot(ba, c)
        assertEquals(Tally(1, 0), saved()["ba"][Activity.TRACE])
    }

    @Test
    fun `إلغاء النظام للمس يحفظ الجزء ولا يضع نقطة`() {
        openBa()
        rule.trace(ba, to = 0.5f, cancel = true)
        rule.trace(ba, from = 0.47f)
        assertEquals(listOf("dots_1_below"), speaker.said.last())
        assertEquals(Tally(), saved()["ba"][Activity.TRACE])
    }

    @Test
    fun `نقطة فوق الباء تصحح بالصوت ولا تكمل`() {
        openBa()
        rule.trace(ba)
        rule.dot(ba, Pt(500f, 330f))
        assertEquals(listOf("dots_1_below"), speaker.said.last())
        assertEquals(Tally(), saved()["ba"][Activity.TRACE])
        rule.dot(ba, ba.tracks.dots[0].center)
        assertEquals(1, saved()["ba"][Activity.TRACE].total)
    }

    @Test
    fun `قارئ الشاشة يكمل الحرف بإجراء اللوحة ويسجل كمساعدة`() {
        openBa()
        repeat(2) {
            rule.board(ba).performSemanticsAction(SemanticsActions.OnClick)
            rule.waitForIdle()
        }
        assertEquals(Tally(0, 1), saved()["ba"][Activity.TRACE])
    }

    @Test
    fun `المسار السمعي يحفظ كاستماع لا كتتبع`() {
        openBa()
        tap("نسمع")
        tap("اسم الحرف بَاء")
        tap("كلمة بَطَّة")
        tap("كلمة بَطَّة")
        assertEquals(1, saved()["ba"][Activity.LISTEN_ONLY].total)
        assertEquals(0, saved()["ba"][Activity.TRACE].total)
    }

    @Test
    fun `تمرين النقاط يدور على عائلة الباء`() {
        openBa()
        fun open() {
            rule.onAllNodesWithContentDescription("نضع النقاط")[0].performClick()
            rule.waitForIdle()
        }
        open()
        rule.dot(ba, ba.tracks.dots[0].center)
        assertEquals(Tally(1, 0), saved()["ba"][Activity.DOTS])
        tap("مرة أخرى")
        val ta = Catalog["ta"]
        rule.dot(ta, ta.tracks.dots[0].center)
        rule.dot(ta, ta.tracks.dots[0].center)
        assertEquals(listOf("dot_same"), speaker.said.last())
        assertEquals(0, saved()["ta"][Activity.DOTS].total)
        rule.dot(ta, ta.tracks.dots[1].center)
        assertEquals(1, saved()["ta"][Activity.DOTS].total)
    }

    @Test
    fun `تلميح النقاط يبقى بعد الدوران والضغطة الثانية تضع النقطة`() {
        openBa()
        rule.onAllNodesWithContentDescription("نضع النقاط")[0].performClick()
        rule.waitForIdle()
        tap("ساعدني في هذه الخطوة")
        assertEquals(listOf("dots_1_below"), speaker.said.last())
        assertEquals(Tally(), saved()["ba"][Activity.DOTS])
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        tap("ساعدني في هذه الخطوة")
        assertEquals(Tally(0, 1), saved()["ba"][Activity.DOTS])
    }

    @Test
    fun `استراحة بعد ثلاثة أنشطة ولا شيء يبدأ وحده`() {
        openBa()
        repeat(3) {
            rule.writeLetter(ba)
            tap("مرة أخرى")
        }
        rule.onNodeWithText("نستريح قليلًا؟").assertIsDisplayed()
        assertEquals(listOf("rest"), speaker.said.last())
        rule.onNodeWithContentDescription("نُكمل اللعب").performClick()
        rule.waitForIdle()
        rule.onAllNodesWithContentDescription("نُكمل اللعب").assertCountEquals(0)
        assertEquals(3, saved()["ba"][Activity.TRACE].total)
    }

    @Test
    fun `محطة الاسم تعرض كلمة واحدة متصلة`() {
        tap("اسم فارس")
        tap("بطاقة سين")
        assertEquals(listOf("name_fa"), speaker.said.last())
        for (n in listOf("فاء", "ألف", "راء", "سين")) tap("بطاقة $n")
        assertEquals(listOf("name_sin", "fares"), speaker.said.last())
        rule.onNodeWithContentDescription("فارس، كلمة واحدة متصلة").assertIsDisplayed()
        assertEquals(1, saved()["fa"][Activity.NAME].total)
    }

    @Test
    fun `الخروج يوقف الصوت والرجوع يعود للرئيسية`() {
        openBa()
        val before = speaker.hushed
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        assertTrue(speaker.hushed > before)
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        tap("رجوع")
        rule.onNodeWithContentDescription("ابدأ بحرف الباء").assertIsDisplayed()
    }

    @Test
    fun `الرسم الحر لا يكتب في ملف ويبقى بعد الدوران`() {
        openBa()
        tap("مساحة حرة")
        rule.onNodeWithContentDescription("مساحة رسم حرة لحرف الباء").performTouchInput {
            down(center)
            moveBy(androidx.compose.ui.geometry.Offset(120f, 60f))
            moveBy(androidx.compose.ui.geometry.Offset(60f, 90f))
            up()
        }
        rule.waitForIdle()
        assertEquals(1, model.freeInk.size)
        val files = rule.activity.dataDir.walk().filter { it.isFile && it.extension != "xml" }.map { it.name }.toSet()
        assertTrue("$files", files.none { "ink" in it || "draw" in it })
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        assertEquals(1, model.freeInk.size)
        tap("انتهيت من الرسم")
        assertEquals(Tally(1, 0), saved()["ba"][Activity.FREE])
    }

    private fun toErase() {
        rule.onNodeWithContentDescription("للكبار، اضغط مطوّلًا").performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("مسح التقدّم"))
        tap("مسح التقدّم")
        rule.waitForIdle()
    }

    @Test
    fun `المسح يحتاج رمزا ثم كلمة تأكيد`() {
        openBa()
        rule.writeLetter(ba)
        tap("رجوع")
        rule.onNodeWithContentDescription("للكبار، اضغط مطوّلًا").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("اقتراح اليوم").assertDoesNotExist()
        toErase()
        val fields = rule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("48٢١")
        fields[1].performTextInput("4821")
        rule.onNodeWithText("حفظ الرمز").performClick()
        rule.waitForIdle()
        val pin = rule.onNode(hasSetTextAction())
        repeat(3) {
            pin.performTextReplacement("0000")
            rule.onNodeWithText("متابعة").performClick()
            rule.waitForIdle()
        }
        pin.performTextReplacement("4821")
        rule.onNodeWithText("متابعة").performClick()
        rule.waitForIdle()
        // بعد ثلاثة أخطاء ينتظر حتى مع الرمز الصحيح.
        rule.onNode(hasText("انتظر", substring = true)).assertIsDisplayed()
        assertEquals(1, saved()["ba"][Activity.TRACE].total)
    }

    @Test
    fun `المسح بعد التأكيدين يفرغ الملف`() {
        openBa()
        rule.writeLetter(ba)
        tap("رجوع")
        rule.runOnUiThread { model.createPin("4821") }
        toErase()
        rule.onNode(hasSetTextAction()).performTextInput("4821")
        rule.onNodeWithText("متابعة").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("مسح نهائي").assertIsNotEnabled()
        rule.onNode(hasSetTextAction()).performTextInput("مسح")
        rule.onNodeWithText("مسح نهائي").performClick()
        rule.waitForIdle()
        assertFalse(saved()["ba"].touched)
    }

    @Test
    fun `مع قفل الجهاز تستعمل واجهة النظام`() {
        shadowOf(RuntimeEnvironment.getApplication().getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
        toErase()
        rule.onNodeWithText("إعداد رمز للكبار").assertDoesNotExist()
        rule.onNodeWithText("مسح نهائي").assertDoesNotExist()
    }

    @Test
    fun `أهداف اللمس الأساسية 64dp والوصول للحرف بنقرتين`() {
        fun check(label: String) = rule.onAllNodes(hasContentDescription(label) and hasClickAction())[0]
            .assertHeightIsAtLeast(63.5.dp).assertWidthIsAtLeast(56.dp)
        check("ابدأ بحرف الباء")
        check("كل الحروف")
        check("اسم فارس")
        tap("كل الحروف")
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("حرف الياء. جديد"))
        tap("حرف الياء. جديد")
        rule.board(Catalog["ya"]).assertIsDisplayed()
        for (s in listOf("رجوع", "نكتب مع الدليل", "دليل أخف", "مساحة حرة", "نسمع", "أين الحرف؟", "شاهد القلم ببطء", "ساعدني في هذه الخطوة")) check(s)
    }

    @Test
    fun `كل الحروف تكتب باللمس من الواجهة`() {
        for (l in Catalog.letters) {
            rule.runOnUiThread {
                model.rested()
                model.open(Screen.Home)
                model.open(Screen.Lesson(l.id))
            }
            rule.waitForIdle()
            rule.writeLetter(l)
            assertEquals(l.id, Tally(1, 0), saved()[l.id][Activity.TRACE])
            assertEquals(l.id, "word_${l.id}", speaker.said.last().last())
        }
    }
}
