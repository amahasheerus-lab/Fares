package com.amahasheeruslab.hurooffares

import com.amahasheeruslab.hurooffares.engine.Catalog
import com.amahasheeruslab.hurooffares.ui.stages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** تطابق المحتوى مع الملفات المضمّنة: صورة ومقاطع صوت لكل حرف، ولا ملفات زائدة. */
class PackageTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "content").isDirectory }
    private val keys = File(root, "content/voice.csv").readLines().drop(1).map { it.substringBefore(',') }.toSet()

    @Test
    fun `لكل حرف صورة`() {
        assertEquals(Catalog.letters.map { it.id }, com.amahasheeruslab.hurooffares.ui.PICTURES.keys.toList())
        for (l in Catalog.letters) assertTrue(l.id, File(root, "app/src/main/res/drawable/pic_${l.id}.xml").exists())
    }

    @Test
    fun `كل مقطع في النص له ملف وكل ملف له نص`() {
        val files = File(root, "app/src/main/assets/voice").listFiles().orEmpty().filter { it.extension == "ogg" }
        assertEquals(keys, files.map { it.nameWithoutExtension }.toSet())
        for (f in files) assertTrue(f.name, f.length() in 1500..200_000)
    }

    @Test
    fun `كل مفتاح تطلبه الواجهة موجود في النص`() {
        val need = Catalog.letters.flatMap { l ->
            listOf("name_${l.id}", "find_${l.id}", "syl_${l.id}", "word_${l.id}") +
                l.syllables.indices.map { "syl_${l.id}_${"aiu"[it]}" } +
                listOfNotNull("long_${l.id}".takeIf { l.longWord != null }, l.dotZone?.let { "dots_${l.dotCount}_${it.name.lowercase()}" })
        }
        val literal = File(root, "app/src/main/java").walk().filter { it.extension == "kt" }.flatMap { f ->
            Regex("""say\(([^()]*)\)""").findAll(f.readText()).flatMap { Regex("\"([a-z_]+)\"").findAll(it.groupValues[1]).map { m -> m.groupValues[1] } }
        }.toSet()
        assertTrue("${literal - keys}", keys.containsAll(literal))
        assertTrue("${need - keys}", keys.containsAll(need))
        assertTrue(literal.size > 12)
    }

    @Test
    fun `الأنشطة كلها متاحة وتمرين النقاط لعائلاته فقط`() {
        for (l in Catalog.letters) assertEquals(l.id, if (l.dotFamily.isEmpty()) 5 else 6, l.stages().size)
    }
}
