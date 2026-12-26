package com.amahasheeruslab.hurooffares.engine

data class LetterTracks(val id: String, val strokes: List<StrokePath>, val dots: List<DotSpec>)

data class Letter(
    val id: String,
    val glyph: String,
    val name: String,
    val word: String,
    val joinsNext: Boolean,
    /** مقطع الكلمة المطابق لتشكيلها. */
    val wordSyllable: String,
    /** فارغة للألف: الألف حرف مد هنا ولا تُنسب إليها أصوات الهمزة. */
    val syllables: List<String>,
    /** مثال المد للواو والياء، منفصل عن صوتهما الصامت. */
    val longWord: String?,
    val longSyllable: String?,
    val far: String,
    val near: String,
    val trio: List<String>,
    val dotFamily: List<String>,
    val motion: String,
    val tracks: LetterTracks,
) {
    val dotCount get() = tracks.dots.size
    val dotZone get() = tracks.dots.firstOrNull()?.zone
}

/** جميع الحروف بترتيبها الهجائي من ملفات content/ المضمّنة. */
object Catalog {
    val letters: List<Letter> by lazy(::load)
    private val byId by lazy { letters.associateBy { it.id } }
    operator fun get(id: String): Letter = byId.getValue(id)
    fun find(id: String?): Letter? = byId[id]

    /** حروف التجربة المبكرة. */
    val earlySix = listOf("ba", "ta", "fa", "alif", "ra", "sin")

    private fun rows(name: String): List<Map<String, String>> {
        val text = checkNotNull(Catalog::class.java.getResourceAsStream("/content/$name")) { name }
            .use { it.readBytes().toString(Charsets.UTF_8) }
        val lines = text.lines().filter { it.isNotBlank() }.map(::splitCsv)
        return lines.drop(1).map { lines[0].zip(it).toMap() }
    }

    private fun splitCsv(line: String): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        var quoted = false
        for (c in line) when {
            c == '"' -> quoted = !quoted
            c == ',' && !quoted -> {
                out += cur.toString()
                cur.clear()
            }
            else -> cur.append(c)
        }
        return out + cur.toString()
    }

    private fun load(): List<Letter> {
        val lessons = rows("lessons.csv").associateBy { it.getValue("id") }
        val tracks = rows("strokes.csv").associate { r ->
            val id = r.getValue("id")
            id to LetterTracks(
                id,
                r.getValue("strokes").split(" / ").map { StrokePath.parse(it) },
                r.getValue("dots").split(" / ").filter { it.isNotBlank() }.map {
                    val (pt, zone) = it.trim().split(' ')
                    val (x, y) = pt.split(',')
                    DotSpec(Pt(x.toFloat(), y.toFloat()), DotZone.valueOf(zone.uppercase()))
                },
            )
        }
        fun words(s: String) = s.split(' ').filter { it.isNotBlank() }
        return rows("letters.csv").map { r ->
            val id = r.getValue("id")
            val l = lessons.getValue(id)
            Letter(
                id = id,
                glyph = r.getValue("letter"),
                name = r.getValue("name"),
                word = r.getValue("word"),
                joinsNext = r.getValue("connects_to_next") == "yes",
                wordSyllable = l.getValue("word_syllable"),
                syllables = words(l.getValue("syllables")),
                longWord = l.getValue("long_word").ifBlank { null },
                longSyllable = l.getValue("long_syllable").ifBlank { null },
                far = l.getValue("far"),
                near = l.getValue("near"),
                trio = words(l.getValue("trio")),
                dotFamily = words(l.getValue("dot_family")),
                motion = l.getValue("motion"),
                tracks = tracks.getValue(id),
            )
        }
    }
}

/** عرض القلم ونصف قطر النقطة المرسومة. */
const val INK_WIDTH = 88f
const val DOT_RADIUS = 52f

/** حدود ما يُرسم فعلًا، شاملة عرض القلم والنقاط. */
fun LetterTracks.bounds(margin: Float = 0f): Box {
    val s = strokes.flatMap { it.samples }
    val r = INK_WIDTH / 2
    return Box(
        minOf(s.minOf { it.x } - r, dots.minOfOrNull { it.center.x - DOT_RADIUS } ?: 1000f) - margin,
        minOf(s.minOf { it.y } - r, dots.minOfOrNull { it.center.y - DOT_RADIUS } ?: 1000f) - margin,
        maxOf(s.maxOf { it.x } + r, dots.maxOfOrNull { it.center.x + DOT_RADIUS } ?: 0f) + margin,
        maxOf(s.maxOf { it.y } + r, dots.maxOfOrNull { it.center.y + DOT_RADIUS } ?: 0f) + margin,
    )
}
