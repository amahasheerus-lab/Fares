package com.amahasheeruslab.hurooffares.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** قرارات لا يجوز أن تتغير بالدوران أو بالحيلة: نظافة الضربة، والنقطة، وموضع الإجابة، وسعة الممر. */
class FairnessTest {
    private val ba = Catalog["ba"].tracks
    private val line = ba.strokes[0].samples

    /** خروج بعيد عن الضربة ثم رجوع إلى الموضع نفسه. */
    private fun detour(from: Pt, dir: Pt, reach: Float): List<Pt> {
        val out = (1..(reach / 6f).toInt()).map { from + dir * (it * 6f) }
        return out + out.reversed() + from
    }

    private fun LetterSession.rotated() = LetterSession(tracks).also { it.restore(SessionSnapshot.decode(snapshot().encode())!!) }

    /** يرسم النقاط ويقطع الرسم عند [cut]: برفع الإصبع فقط، أو بدوران كامل. */
    private fun play(tracks: LetterTracks, points: List<Pt>, cut: Int, rotate: Boolean): Pair<LetterSession, List<SessionEvent>> {
        var s = LetterSession(tracks)
        val events = ArrayList<SessionEvent>()
        events += s.down(1, points[0])
        for (i in 1..points.lastIndex) {
            events += s.move(1, points[i])
            if (i == cut) {
                s.cancel()
                if (rotate) s = s.rotated()
                events += s.down(2, points[i])
                for (k in i + 1..points.lastIndex) events += s.move(2, points[k])
                events += s.up(2)
                return s to events
            }
        }
        events += s.up(1)
        return s to events
    }

    @Test
    fun `الدوران بعد خروج طويل لا يمحو الانحراف`() {
        val messy = line.take(30) + detour(line[29], Pt(0f, -1f), 400f) + line.drop(30)
        val back = 30 + detour(line[29], Pt(0f, -1f), 400f).size
        val (plain, _) = play(ba, messy, back, rotate = false)
        val (turned, events) = play(ba, messy, back, rotate = true)
        assertEquals("الضربة الفوضوية تُعاد دون دوران", 0, plain.strokeIndex)
        assertEquals(1, plain.retries)
        assertEquals("وتُعاد بعد الدوران أيضًا", 0, turned.strokeIndex)
        assertTrue(events.any { it is SessionEvent.StrokeRetry })
        assertEquals(plain.assisted, turned.assisted)
    }

    @Test
    fun `القرار نفسه مع الدوران وبدونه لكل الحروف وعند كل موضع`() {
        for (l in Catalog.letters) {
            val p = l.tracks.strokes[0]
            val mid = p.samples.size / 2
            val n = p.tangent(mid).let { Pt(-it.y, it.x) }
            for (reach in listOf(0f, 60f, 130f, 260f, 420f)) {
                val pts = p.samples.take(mid) + detour(p.samples[mid], n, reach) + p.samples.drop(mid)
                for (cut in 1 until pts.lastIndex step 9) {
                    val (a, ea) = play(l.tracks, pts, cut, rotate = false)
                    val (b, eb) = play(l.tracks, pts, cut, rotate = true)
                    val where = "${l.id} reach=$reach cut=$cut"
                    assertEquals(where, ea, eb)
                    assertEquals(where, a.snapshot().encode(), b.snapshot().encode())
                }
            }
        }
    }

    @Test
    fun `خطأ النقطة الأول لا ينساه الدوران`() {
        val s = LetterSession(ba)
        val f = Finger(s)
        f.body()
        f.tap(Pt(500f, 60f))
        assertFalse(s.assisted)
        val r = s.rotated()
        assertNull("موضع لمسة الطفل لا يُحفظ", r.dots.misplaced)
        Finger(r).tap(Pt(500f, 60f))
        assertTrue(r.assisted)
    }

    @Test
    fun `سحب بعيد ثم رجوع إلى النقطة لا يضعها`() {
        for (l in Catalog.letters.filter { it.dotCount > 0 }) {
            val s = LetterSession(l.tracks)
            val f = Finger(s)
            f.body()
            val c = l.tracks.dots[0].center
            f.draw(listOf(c) + detour(c, Pt(1f, 0f), 260f))
            assertEquals(l.id, SessionEvent.Dot(DotResult.NOT_A_DOT), f.events.last())
            assertEquals(l.id, 0, s.dots.count)
        }
    }

    @Test
    fun `اهتزاز قصير فوق النقطة يضعها`() {
        for (l in Catalog.letters.filter { it.dotCount > 0 }) {
            val s = LetterSession(l.tracks)
            val f = Finger(s)
            f.body()
            for (d in l.tracks.dots) f.draw(listOf(d.center) + detour(d.center, Pt(0f, 1f), 40f) + detour(d.center, Pt(-1f, 0f), 40f))
            assertEquals(l.id, SessionPhase.DONE, s.phase)
        }
    }

    @Test
    fun `الزيارة الأولى لا تُجتاز بحفظ موضع البطاقة`() {
        for (level in 0..2) {
            val at = Catalog.letters.map { ListenGame.question(it, level, 0).answerPosition }
            for (place in 0..(if (level == 2) 2 else 1)) {
                val share = at.count { it == place }
                assertTrue("level=$level place=$place share=$share", share in 7..16)
            }
            // لا سلسلة طويلة للموضع نفسه، ولا تناوب ثابت يسهل حفظه.
            assertTrue(at.windowed(4).none { it.toSet().size == 1 })
        }
        val first = listOf("ba", "ta", "fa", "alif", "ra", "sin").map { ListenGame.question(Catalog[it], 0, 0).answerPosition }
        assertEquals("$first", setOf(0, 1), first.toSet())
    }

    @Test
    fun `سعة الممر لا تتضخم مع تكرار المحاولة`() {
        val s = LetterSession(ba)
        val base = TraceConfig()
        val messy = line.take(30) + detour(line[29], Pt(0f, -1f), 450f) + line.drop(30)
        repeat(8) { Finger(s).draw(messy) }
        assertTrue(s.assisted)
        assertEquals("ما زالت الفوضى تُعاد", 0, s.strokeIndex)
        assertEquals(base.widened().corridor, s.current!!.config.corridor, 0.01f)
        assertEquals(base.widened().resumeRadius, s.current!!.config.resumeRadius, 0.01f)
        assertEquals("السعة محفوظة بعد الدوران", base.widened().corridor, s.rotated().current!!.config.corridor, 0.01f)
    }

    @Test
    fun `اللقطة لا تحمل إحداثيات وترفض القيم التالفة`() {
        val s = LetterSession(ba)
        Finger(s).draw(line.take(40))
        val text = s.snapshot().encode()
        assertEquals(s.snapshot(), SessionSnapshot.decode(text))
        assertNull(SessionSnapshot.decode(text.replaceAfterLast(',', "x")))
        assertNull(SessionSnapshot.decode(text.substringBeforeLast(',')))
    }
}
