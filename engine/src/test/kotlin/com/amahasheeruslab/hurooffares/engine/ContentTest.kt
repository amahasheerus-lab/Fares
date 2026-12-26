package com.amahasheeruslab.hurooffares.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ContentTest {
    private val all = Catalog.letters

    @Test
    fun `ثمانية وعشرون حرفا بالترتيب`() {
        assertEquals("ابتثجحخدذرزسشصضطظعغفقكلمنهوي", all.joinToString("") { it.glyph })
        assertEquals(6, Catalog.earlySix.map { Catalog[it] }.size)
    }

    @Test
    fun `عدد النقاط ومناطقها`() {
        val expect = mapOf(
            "ba" to (1 to DotZone.BELOW), "ta" to (2 to DotZone.ABOVE), "tha" to (3 to DotZone.ABOVE),
            "jim" to (1 to DotZone.INSIDE), "kha" to (1 to DotZone.ABOVE), "dhal" to (1 to DotZone.ABOVE),
            "zay" to (1 to DotZone.ABOVE), "shin" to (3 to DotZone.ABOVE), "dad" to (1 to DotZone.ABOVE),
            "zah" to (1 to DotZone.ABOVE), "ghayn" to (1 to DotZone.ABOVE), "fa" to (1 to DotZone.ABOVE),
            "qaf" to (2 to DotZone.ABOVE), "nun" to (1 to DotZone.ABOVE), "ya" to (2 to DotZone.BELOW),
        )
        for (l in all) {
            assertEquals(l.id, expect[l.id]?.first ?: 0, l.dotCount)
            assertEquals(l.id, expect[l.id]?.second, l.dotZone)
            assertTrue(l.id, l.tracks.dots.all { it.zone == l.dotZone })
        }
    }

    @Test
    fun `نقطة الجيم داخل التجويف لا تحت الحرف`() {
        val t = Catalog["jim"].tracks
        val y = t.dots.single().center.y
        val s = t.strokes.single().samples
        assertTrue(y > s.minOf { it.y } && y < s.maxOf { it.y })
    }

    @Test
    fun `بداية القلم في الموضع التعليمي`() {
        // الحوض يبدأ من اليمين، والعمود من أعلى، ورأس الجيم من اليسار.
        fun s(id: String, i: Int = 0) = Catalog[id].tracks.strokes[i].samples
        for (id in listOf("ba", "ta", "tha", "nun", "sin", "shin", "ya", "lam", "ra", "zay")) {
            assertTrue(id, s(id).first().x > s(id).last().x)
        }
        for (id in listOf("alif", "lam", "kaf")) assertTrue(id, s(id).first().y < s(id)[20].y)
        for (id in listOf("jim", "ha", "kha")) assertTrue(id, s(id)[20].x > s(id).first().x)
        assertEquals(2, Catalog["kaf"].tracks.strokes.size)
        assertEquals(2, Catalog["tah"].tracks.strokes.size)
        assertTrue(s("tah", 1).first().y < s("tah", 1).last().y)
        for (id in all.map { it.id } - setOf("kaf", "tah", "zah")) assertEquals(id, 1, Catalog[id].tracks.strokes.size)
    }

    @Test
    fun `الألف ليست أصوات الهمزة والمد منفصل`() {
        assertTrue(Catalog["alif"].syllables.isEmpty())
        assertEquals("بَا", Catalog["alif"].wordSyllable)
        for (l in all - Catalog["alif"]) assertEquals(l.id, 3, l.syllables.size)
        assertNotNull(Catalog["waw"].longWord)
        assertNotNull(Catalog["ya"].longWord)
        assertNull(Catalog["ba"].longWord)
        for (l in all - Catalog["alif"]) {
            assertEquals(l.id, l.glyph[0], l.wordSyllable[0])
            // حركة المقطع مطابقة لأول حركة في الكلمة.
            val inWord = l.word.first { it in "\u064E\u064F\u0650" }
            assertTrue(l.id, inWord in l.wordSyllable || l.id == "tah")
        }
    }

    @Test
    fun `الخيارات من حروف موجودة ومختلفة`() {
        for (l in all) {
            val ids = listOf(l.far, l.near) + l.trio + l.dotFamily
            assertTrue(l.id, ids.all { Catalog.find(it) != null })
            assertTrue(l.id, l.id !in listOf(l.far, l.near) + l.trio && l.trio.toSet().size == 2)
            if (l.dotFamily.isNotEmpty()) assertTrue(l.id, l.id in l.dotFamily && l.dotCount > 0)
            // حاء وهاء متقاربتان سمعًا فلا نجمعهما في سؤال.
            if (l.id == "ha") assertFalse("haa" in ids)
            if (l.id == "haa") assertFalse("ha" in ids)
        }
        assertEquals("sin", Catalog["ba"].far)
        assertEquals("ta", Catalog["ba"].near)
    }

    @Test
    fun `موضع الإجابة يتبدل في كل زيارة`() {
        for (l in all) for (level in 0..2) {
            val a = ListenGame.question(l, level, 4)
            val b = ListenGame.question(l, level, 5)
            assertTrue(a.answerPosition != b.answerPosition)
            assertEquals(if (level == 2) 3 else 2, a.options.toSet().size)
        }
    }

    @Test
    fun `العينات متساوية المسافة`() {
        for (l in all) for (s in l.tracks.strokes) {
            val gaps = s.samples.zipWithNext { a, b -> a.dist(b) }
            // الركن الحاد يقصّر المسافة المستقيمة عنده فقط.
            assertTrue(l.id, gaps.count { abs(it - s.step) > 1.2f } <= 4)
        }
    }

    @Test
    fun `التحويل وعكسه متطابقان ولا يعكسان الحرف`() {
        val t = BoardTransform(411f, 700f, 16f, Box(0f, 0f, 1000f, 1000f))
        val p = Pt(123f, 877f)
        assertTrue(t.toBoard(t.toView(p)).dist(p) < 0.01f)
        assertTrue(t.toView(Pt(900f, 0f)).x > t.toView(Pt(100f, 0f)).x)
        assertEquals((411f - 32f) / 1000f, t.scale, 1e-6f)
    }

    @Test
    fun `محطة الاسم بالترتيب فقط`() {
        val n = NameStation()
        assertFalse(n.pick("alif"))
        assertTrue(NameStation.NAME.all(n::pick))
        assertTrue(n.isComplete)
        assertFalse(n.pick("fa"))
        assertEquals("فارس", NameStation.NAME.joinToString("") { Catalog[it].glyph })
        assertEquals("فارس", NameStation.WORD.filter { it !in '\u064B'..'\u0652' })
        assertFalse(Catalog["alif"].joinsNext || Catalog["ra"].joinsNext)
    }
}
