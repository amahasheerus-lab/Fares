package com.amahasheeruslab.hurooffares.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** كل حالة قبول ورفض على كل حرف من الثمانية والعشرين. */
@RunWith(Parameterized::class)
class AllLettersTest(private val id: String) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun ids() = Catalog.letters.map { it.id }
    }

    private val tracks = Catalog[id].tracks
    private fun fresh() = Finger(LetterSession(tracks))

    @Test
    fun `المسار الصحيح ثم النقاط يكمل الحرف دون مساعدة`() {
        val f = fresh()
        f.body()
        assertEquals(if (tracks.dots.isEmpty()) SessionPhase.DONE else SessionPhase.DOTS, f.session.phase)
        f.dots()
        assertEquals(SessionPhase.DONE, f.session.phase)
        assertFalse(f.session.assisted)
        assertEquals(1, f.events.count { it is SessionEvent.LetterDone })
    }

    @Test
    fun `تذبذب خفيف مقبول`() {
        val f = fresh()
        f.body { it.wobbly(30f) }
        f.dots()
        assertEquals(SessionPhase.DONE, f.session.phase)
        assertFalse(f.session.assisted)
    }

    @Test
    fun `الاتجاه العكسي لا يكمل أي ضربة`() {
        val s = LetterSession(tracks)
        Finger(s).draw(tracks.strokes[0].samples.reversed())
        assertEquals(0, s.strokeIndex)
        assertTrue("تقدم ${s.current!!.fraction}", s.current!!.fraction < 0.35f)
    }

    @Test
    fun `ارتعاش في المكان لا يدفع التقدم`() {
        val p = tracks.strokes[0].samples
        val f = fresh()
        val at = p[12]
        f.draw(p.take(13) + (0..120).map { at + Pt(if (it % 2 == 0) 9f else -9f, if (it % 3 == 0) 7f else -7f) })
        assertTrue("${f.session.current!!.progress}", f.session.current!!.progress <= 16)
    }

    @Test
    fun `الخربشة لا تكمل الحرف`() {
        val f = fresh()
        val all = tracks.strokes.flatMap { it.samples }
        val cx = all.map { it.x }.average().toFloat()
        val cy = all.map { it.y }.average().toFloat()
        repeat(3) { f.draw(scribble(cx, cy, 330f - it * 60, 6)) }
        assertNotEquals(SessionPhase.DONE, f.session.phase)
        assertFalse(f.events.any { it is SessionEvent.LetterDone })
    }

    @Test
    fun `لمس النهاية فقط لا يحسب`() {
        val f = fresh()
        f.tap(tracks.strokes[0].samples.last())
        assertEquals(0, f.session.strokeIndex)
        assertTrue(f.session.current!!.fraction < 0.05f)
    }

    @Test
    fun `رفع الإصبع والقفز إلى الطرف الآخر لا يصل بينهما`() {
        val p = tracks.strokes[0].samples
        val f = fresh()
        f.draw(p.take(p.size / 5))
        val before = f.session.current!!.progress
        f.draw(p.takeLast(p.size / 6))
        assertEquals(0, f.session.strokeIndex)
        assertTrue(f.session.current!!.fraction < 0.5f)
        assertTrue(f.session.current!!.progress >= before)
    }

    @Test
    fun `سحب مباشر من البداية إلى النهاية لا يكفي في الحروف المنحنية`() {
        val p = tracks.strokes[0]
        val straight = p.samples.first().dist(p.samples.last())
        if (straight > p.length * 0.8f) return
        val f = fresh()
        f.draw((0..40).map { p.samples.first() + (p.samples.last() - p.samples.first()) * (it / 40f) })
        assertEquals(0, f.session.strokeIndex)
    }

    @Test
    fun `الاستئناف بعد رفع الإصبع مرتين`() {
        val f = fresh()
        tracks.strokes.forEach { s ->
            val p = s.samples
            f.draw(p.subList(0, p.size / 3))
            val kept = f.session.current!!.progress
            assertTrue(kept > 0)
            f.draw(p.subList(p.size / 3 - 3, 2 * p.size / 3))
            assertTrue(f.session.current!!.progress > kept)
            f.draw(p.subList(2 * p.size / 3 - 4, p.size))
        }
        f.dots()
        assertEquals(SessionPhase.DONE, f.session.phase)
        assertFalse(f.session.assisted)
    }

    @Test
    fun `النقطة نفسها لا تحسب مرتين والناقصة لا تكمل`() {
        if (tracks.dots.isEmpty()) return
        val f = fresh()
        f.body()
        repeat(5) { f.tap(tracks.dots[0].center + Pt(4f * it, -3f)) }
        assertEquals(1, f.session.dots.count)
        assertEquals(tracks.dots.size == 1, f.session.phase == SessionPhase.DONE)
    }

    @Test
    fun `النقاط بأي ترتيب والزائدة لا تغير شيئا`() {
        if (tracks.dots.isEmpty()) return
        val d = DotPlacer(tracks.dots)
        tracks.dots.reversed().forEachIndexed { i, s ->
            assertEquals(if (i == tracks.dots.lastIndex) DotResult.COMPLETE else DotResult.PLACED, d.tap(s.center))
        }
        assertEquals(DotResult.EXTRA, d.tap(tracks.dots[0].center))
        assertEquals(tracks.dots.size, d.count)
    }

    @Test
    fun `نقطة في الجهة المعاكسة مرفوضة ثم تصحح`() {
        val dot = tracks.dots.firstOrNull() ?: return
        val d = DotPlacer(tracks.dots)
        val wrong = when (dot.zone) {
            DotZone.ABOVE -> Pt(dot.center.x, dot.center.y + 640f)
            DotZone.BELOW -> Pt(dot.center.x, dot.center.y - 640f)
            DotZone.INSIDE -> Pt(dot.center.x, dot.center.y + 370f)
        }
        assertEquals(DotResult.WRONG_SIDE, d.tap(wrong))
        assertEquals(wrong, d.misplaced)
        assertEquals(0, d.count)
        d.tap(dot.center)
        assertEquals(null, d.misplaced)
        assertEquals(1, d.count)
    }

    @Test
    fun `النتيجة نفسها على هاتف صغير وتابلت وبعد الدوران`() {
        val sizes = listOf(320f to 420f, 640f to 300f, 1080f to 1500f, 2200f to 1300f)
        for ((w, h) in sizes) {
            val t = BoardTransform(w, h, 24f, tracks.bounds())
            val f = Finger(LetterSession(tracks), t)
            f.body { it.wobbly(24f) }
            f.dots()
            assertEquals("$w×$h", SessionPhase.DONE, f.session.phase)
        }
    }

    @Test
    fun `الدوران في منتصف الضربة يحفظ التقدم ولا يمنح إكمالا`() {
        val p = tracks.strokes[0].samples
        val a = Finger(LetterSession(tracks))
        a.draw(p.take(p.size / 2))
        val snap = SessionSnapshot.decode(a.session.snapshot().encode())!!
        val b = LetterSession(tracks).apply { restore(snap) }
        assertEquals(a.session.current!!.progress, b.current!!.progress)
        assertEquals(0, b.strokeIndex)
        val f = Finger(b)
        f.draw(p.drop(p.size / 2 - 2))
        assertEquals(1, b.strokeIndex)
    }

    @Test
    fun `البديل باللمس يكمل الحرف كمساعدة`() {
        val s = LetterSession(tracks)
        var n = 0
        while (s.phase != SessionPhase.DONE && n++ < 10) s.assistStep()
        assertEquals(SessionPhase.DONE, s.phase)
        assertTrue(s.assisted)
        assertEquals(tracks.strokes.size + tracks.dots.size, n)
    }

    @Test
    fun `الرسم داخل اللوحة وكل النقاط بعيدة عن بعضها`() {
        val b = tracks.bounds()
        assertTrue("$b", b.left >= 0 && b.top >= 0 && b.right <= 1000 && b.bottom <= 1000)
        for (i in tracks.dots.indices) for (j in 0 until i) {
            assertTrue(tracks.dots[i].center.dist(tracks.dots[j].center) >= 140f)
        }
    }
}
