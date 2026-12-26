package com.amahasheeruslab.hurooffares.engine

enum class DotZone { ABOVE, BELOW, INSIDE }

data class DotSpec(val center: Pt, val zone: DotZone)

enum class DotResult {
    PLACED, COMPLETE,

    /** الموضع نفسه له رصيد واحد فقط. */
    DUPLICATE,

    /** فوق بدل تحت أو العكس. */
    WRONG_SIDE, MISS,

    /** لمسة بعد اكتمال العدد. */
    EXTRA,

    /** سحبة طويلة ليست نقطة. */
    NOT_A_DOT,
}

/**
 * يضع نقاط الحرف بأي ترتيب. كل لمسة تُنسب إلى أقرب موضع فقط،
 * فلا تكتمل التاء بلمستين في المكان ذاته.
 */
class DotPlacer(val dots: List<DotSpec>, private val radius: Float = 105f) {
    private val filled = BooleanArray(dots.size)

    /** آخر موضع خاطئ يبقى ظاهرًا حتى يصححه الطفل. */
    var misplaced: Pt? = null
        private set
    var mistakes = 0
        private set

    val isComplete get() = filled.all { it }
    val count get() = filled.count { it }
    fun isFilled(i: Int) = filled[i]
    fun filledMask(): Int = filled.foldIndexed(0) { i, m, f -> if (f) m or (1 shl i) else m }
    fun restore(mask: Int, mistakes: Int) {
        filled.indices.forEach { filled[it] = mask shr it and 1 == 1 }
        this.mistakes = mistakes
        misplaced = null
    }

    /** [travel] أقصى ابتعاد للإصبع عن موضع نزوله قبل الرفع، فالذهاب والعودة سحبة لا نقطة. */
    fun tap(down: Pt, travel: Float = 0f): DotResult {
        if (isComplete) return DotResult.EXTRA
        if (travel > MAX_TRAVEL) return DotResult.NOT_A_DOT
        val i = dots.indices.minByOrNull { dots[it].center.dist(down) } ?: return DotResult.EXTRA
        if (dots[i].center.dist(down) <= radius) {
            if (filled[i]) return DotResult.DUPLICATE
            filled[i] = true
            misplaced = null
            return if (isComplete) DotResult.COMPLETE else DotResult.PLACED
        }
        mistakes++
        misplaced = down
        return if (wrongSide(down)) DotResult.WRONG_SIDE else DotResult.MISS
    }

    fun nextEmpty(): Int = filled.indexOfFirst { !it }

    /** بديل قارئ الشاشة: يضع النقطة التالية دون دقة حركة. */
    fun placeNext(): DotResult {
        val i = nextEmpty()
        return if (i < 0) DotResult.EXTRA else tap(dots[i].center)
    }

    private fun wrongSide(p: Pt): Boolean {
        val c = dots.map { it.center.y }.average().toFloat()
        return when (dots.first().zone) {
            DotZone.ABOVE -> p.y > c + 260f
            DotZone.BELOW -> p.y < c - 260f
            DotZone.INSIDE -> p.y < c - 260f || p.y > c + 330f
        }
    }

    companion object {
        const val MAX_TRAVEL = 130f
    }
}
