package com.amahasheeruslab.hurooffares.engine

/** سؤال «أين الحرف؟». الخيارات من اليمين إلى اليسار. */
data class ListenQuestion(val target: String, val options: List<String>) {
    val answerPosition get() = options.indexOf(target)
}

object ListenGame {
    /** 0 خياران متباعدان، 1 متقاربان في زيارة لاحقة، 2 ثلاثة خيارات. */
    fun level(independentSuccesses: Int) = when {
        independentSuccesses < 1 -> 0
        independentSuccesses < 3 -> 1
        else -> 2
    }

    /**
     * يبدّل موضع الإجابة عن المرة السابقة، ويختلف موضع البداية بين الحروف بتوزيع متوازن
     * غير متناوب، فلا تنجح «البطاقة الأولى دائمًا». النتيجة ثابتة للحرف والجولة نفسيهما.
     */
    fun question(letter: Letter, level: Int, round: Int): ListenQuestion {
        val others = when (level) {
            0 -> listOf(letter.far)
            1 -> listOf(letter.near)
            else -> if (round % 2 == 0) letter.trio else letter.trio.reversed()
        }
        val at = Math.floorMod(round + Integer.bitCount(Catalog.letters.indexOf(letter)), others.size + 1)
        return ListenQuestion(letter.id, others.toMutableList().apply { add(at, letter.id) })
    }
}

/** محطة الاسم: ف ا ر س بالترتيب من اليمين. */
class NameStation {
    var placed = 0
        private set
    val isComplete get() = placed == NAME.size
    val next: String? get() = NAME.getOrNull(placed)

    fun pick(id: String): Boolean {
        if (id != next) return false
        placed++
        return true
    }

    fun restore(count: Int) {
        placed = count.coerceIn(0, NAME.size)
    }

    companion object {
        val NAME = listOf("fa", "alif", "ra", "sin")
        val SHUFFLED = listOf("ra", "fa", "sin", "alif")
        const val WORD = "فَارِس"
    }
}
