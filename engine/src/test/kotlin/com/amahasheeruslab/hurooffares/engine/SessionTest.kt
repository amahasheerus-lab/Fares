package com.amahasheeruslab.hurooffares.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTest {
    private val ba = Catalog["ba"].tracks
    private val line = ba.strokes[0].samples

    @Test
    fun `إصبع ثان لا يتدخل في الرسم`() {
        val s = LetterSession(ba)
        s.down(1, line[0])
        for (i in 1..40) {
            s.move(1, line[i])
            s.down(2, line.last())
            s.move(2, line[line.size - i])
            s.up(2)
        }
        val at = s.current!!.progress
        assertTrue("$at", at in 38..42)
        for (i in 41..line.lastIndex) s.move(1, line[i])
        assertEquals(SessionPhase.DOTS, s.phase)
        assertFalse(s.assisted)
    }

    @Test
    fun `إلغاء المؤشر يحفظ الجزء المكتمل ولا يضع نقطة`() {
        val s = LetterSession(ba)
        s.down(1, line[0])
        for (i in 1..30) s.move(1, line[i])
        val at = s.current!!.progress
        s.cancel()
        assertEquals(TraceState.PAUSED, s.current!!.state)
        assertEquals(at, s.current!!.progress)
        s.down(7, line[at])
        for (i in at..line.lastIndex) s.move(7, line[i])
        s.up(7)
        s.down(8, ba.dots[0].center)
        s.cancel()
        assertEquals(0, s.dots.count)
        assertEquals(SessionPhase.DOTS, s.phase)
    }

    @Test
    fun `استمرار الإصبع بعد نهاية الجسم لا يصنع نقطة`() {
        val s = LetterSession(ba)
        s.down(1, line[0])
        line.drop(1).forEach { s.move(1, it) }
        s.move(1, ba.dots[0].center)
        s.up(1)
        assertEquals(0, s.dots.count)
        s.down(1, ba.dots[0].center)
        assertEquals(SessionEvent.LetterDone, s.up(1))
    }

    @Test
    fun `رجوع قصير لا يعاقب`() {
        val s = LetterSession(ba)
        s.down(1, line[0])
        for (i in 1..50) s.move(1, line[i])
        for (i in 50 downTo 44) s.move(1, line[i])
        for (i in 44..line.lastIndex) s.move(1, line[i])
        assertEquals(SessionPhase.DOTS, s.phase)
        assertFalse(s.assisted)
    }

    @Test
    fun `أحداث متباعدة لحركة سريعة تكمل المسار`() {
        val s = LetterSession(ba)
        s.down(1, line[0])
        for (i in 6..line.lastIndex step 6) s.move(1, line[i])
        s.move(1, line.last())
        assertEquals(SessionPhase.DOTS, s.phase)
    }

    @Test
    fun `التعثر يوسع المجال ويسجل المساعدة`() {
        val s = LetterSession(ba)
        val f = Finger(s)
        repeat(3) { f.tap(Pt(500f, 100f)) }
        assertTrue(f.events.contains(SessionEvent.Helped))
        assertTrue(s.assisted)
        assertTrue(s.current!!.config.corridor > TraceConfig().corridor)
        f.body()
        f.dots()
        assertEquals(SessionPhase.DONE, s.phase)
    }

    @Test
    fun `خروج يزيد على ربع الرسم يعيد الضربة بهدوء ثم يعرض المثال البطيء`() {
        val s = LetterSession(ba)
        fun messy() = line.take(30) + (0..90).map { line[30] + Pt(0f, -it * 5f) } +
            (90 downTo 0).map { line[30] + Pt(0f, -it * 5f) } + line.drop(30)
        val f = Finger(s)
        f.draw(messy())
        assertTrue(f.events.any { it == SessionEvent.StrokeRetry(0, false) || it == SessionEvent.Helped })
        assertEquals(0, s.strokeIndex)
        f.draw(messy())
        assertTrue(s.assisted)
        f.body()
        assertEquals(1, s.strokeIndex)
    }

    @Test
    fun `سحبة طويلة ليست نقطة`() {
        val d = DotPlacer(ba.dots)
        val c = ba.dots[0].center
        assertEquals(DotResult.NOT_A_DOT, d.tap(c, 220f))
        assertEquals(DotResult.COMPLETE, d.tap(c, 24f))
    }

    @Test
    fun `لا تقبل التاء لمستين في الموضع نفسه`() {
        val dots = Catalog["ta"].tracks.dots
        val d = DotPlacer(dots)
        assertEquals(DotResult.PLACED, d.tap(dots[1].center))
        assertEquals(DotResult.DUPLICATE, d.tap(dots[1].center + Pt(30f, 0f)))
        assertEquals(1, d.count)
        assertEquals(DotResult.COMPLETE, d.tap(dots[0].center))
    }

    @Test
    fun `لقطة تالفة لا تستعاد`() {
        assertEquals(null, SessionSnapshot.decode("1,2"))
        assertEquals(null, SessionSnapshot.decode("a,b,c,d,e"))
        assertEquals(null, SessionSnapshot.decode(null))
    }

    @Test
    fun `تقدم محفوظ عند النهاية لا يفتح الضربة التالية`() {
        val s = LetterSession(ba)
        s.restore(s.snapshot().let { it.copy(current = it.current!!.copy(progress = 9999)) })
        assertEquals(SessionPhase.STROKES, s.phase)
        assertTrue(s.current!!.progress < line.lastIndex)
    }
}
