package com.amahasheeruslab.hurooffares.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressTest {
    private fun ProgressBook.add(id: String, a: Activity, helped: Boolean = false, day: Long = 100): ProgressBook {
        val (t, b) = issueToken()
        return b.record(t, id, a, helped, day)
    }

    @Test
    fun `النشاط الواحد يحفظ مرة واحدة حتى بعد إعادة التشغيل`() {
        val (t, b0) = ProgressBook().issueToken()
        val b1 = b0.record(t, "ba", Activity.TRACE, false, 100)
        val b2 = b1.record(t, "ba", Activity.TRACE, false, 100)
        val b3 = ProgressBook.decode(b2.encode())!!.record(t, "ba", Activity.TRACE, false, 101)
        assertEquals(1, b3["ba"][Activity.TRACE].alone)
        assertEquals("ba", b3.lastLetter)
    }

    @Test
    fun `رقم قديم جدا أو غير صادر لا يحسب`() {
        var b = ProgressBook()
        repeat(40) { b = b.add("ba", Activity.LISTEN_ONLY) }
        assertEquals(40, b["ba"][Activity.LISTEN_ONLY].alone)
        assertEquals(b, b.record(1, "ba", Activity.TRACE, false, 100))
        assertEquals(b, b.record(999, "ba", Activity.TRACE, false, 100))
    }

    @Test
    fun `المساعدة منفصلة والدليل الأخف بعد نجاحين مستقلين`() {
        var b = ProgressBook().add("ba", Activity.TRACE)
        assertFalse(b["ba"].suggestLight)
        b = b.add("ba", Activity.TRACE, helped = true)
        assertEquals(Tally(1, 1), b["ba"][Activity.TRACE])
        b = b.add("ba", Activity.TRACE)
        assertFalse(b["ba"].suggestLight)
        b = b.add("ba", Activity.RECOGNIZE).add("ba", Activity.TRACE)
        assertTrue(b["ba"].suggestLight)
    }

    @Test
    fun `ترميز كامل ورفض التالف والمبتور`() {
        var b = ProgressBook()
        for (l in Catalog.letters) for (a in Activity.entries) b = b.add(l.id, a, helped = a.ordinal % 2 == 0)
        assertEquals(b, ProgressBook.decode(b.encode()))
        assertNull(ProgressBook.decode(b.encode().dropLast(9)))
        assertNull(ProgressBook.decode(""))
        assertNull(ProgressBook.decode("v=2\nend"))
        assertEquals(ProgressBook(), ProgressBook.decode(ProgressBook().encode()))
    }

    @Test
    fun `اقتراح واحد مبني على المسجل`() {
        assertEquals(Advice.Start, ProgressBook().advice(100))
        var b = ProgressBook().add("ba", Activity.TRACE)
        assertEquals(Advice.TryRecognize("ba"), b.advice(100))
        b = b.add("ba", Activity.TRACE)
        assertEquals(Advice.TryLight("ba"), b.advice(100))
        b = b.add("ba", Activity.TRACE_LIGHT).add("ba", Activity.RECOGNIZE)
        assertEquals(Advice.Next("alif"), b.advice(100))
        assertEquals(Advice.Revisit("ba"), b.advice(104))
        b = b.add("ba", Activity.RECOGNIZE, true).add("ba", Activity.RECOGNIZE, true)
        assertEquals(Advice.PracticeOnPaper("ba", "ta"), b.advice(100))
    }

    @Test
    fun `رمز الكبار يبطئ المحاولات`() {
        var p = ParentPin.create("4821")
        assertFalse(p.encode().contains("4821"))
        assertTrue(p.check("4821", 0) is ParentPin.Check.Ok)
        repeat(3) { p = (p.check("0000", 1000) as ParentPin.Check.Wrong).pin }
        assertEquals(ParentPin.Check.Wait(30), p.check("4821", 1000))
        p = ParentPin.decode(p.encode())!!
        assertTrue(p.check("4821", 32_000) is ParentPin.Check.Ok)
        p = (p.check("1111", 32_000) as ParentPin.Check.Wrong).pin
        assertEquals(ParentPin.Check.Wait(60), p.check("4821", 32_000))
        // إرجاع الساعة لا يطيل الانتظار بلا حد.
        assertTrue((p.check("4821", -10_000_000) as ParentPin.Check.Wait).seconds <= 900)
        assertFalse(ParentPin.valid("12a4"))
        assertFalse(ParentPin.valid("123"))
        assertNull(ParentPin.decode("x"))
    }
}
