package com.amahasheeruslab.hurooffares

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performTouchInput
import com.amahasheeruslab.hurooffares.engine.BoardTransform
import com.amahasheeruslab.hurooffares.engine.Letter
import com.amahasheeruslab.hurooffares.engine.Pt
import com.amahasheeruslab.hurooffares.ui.boardBox
import com.amahasheeruslab.hurooffares.ui.plain

fun ComposeTestRule.board(letter: Letter): SemanticsNodeInteraction =
    onNode(hasContentDescription("لوحة كتابة حرف ${plain(letter.name)}"))

private fun SemanticsNodeInteraction.gesture(letter: Letter, points: List<Pt>, lift: Boolean) = performTouchInput {
    val t = BoardTransform(width.toFloat(), height.toFloat(), 0f, boardBox(letter))
    fun at(p: Pt) = t.toView(p).let { Offset(it.x, it.y) }
    down(at(points.first()))
    points.drop(1).forEach { moveTo(at(it), 8) }
    if (lift) up() else cancel()
}

/** جزء من ضربة عبر إدخال لمس حقيقي على اللوحة، من النسبة [from] إلى [to]. */
fun ComposeTestRule.trace(letter: Letter, stroke: Int = 0, from: Float = 0f, to: Float = 1f, cancel: Boolean = false) {
    val s = letter.tracks.strokes[stroke].samples
    val part = s.subList((s.lastIndex * from).toInt(), (s.lastIndex * to).toInt() + 1)
    board(letter).gesture(letter, part.filterIndexed { i, _ -> i % 2 == 0 || i == part.lastIndex }, !cancel)
    waitForIdle()
}

/** يمر الإصبع بالنقاط كلها بوحدات اللوحة ثم يُرفع. */
fun ComposeTestRule.drag(letter: Letter, points: List<Pt>) {
    board(letter).gesture(letter, points, true)
    waitForIdle()
}

fun ComposeTestRule.dot(letter: Letter, p: Pt) {
    board(letter).performTouchInput {
        val t = BoardTransform(width.toFloat(), height.toFloat(), 0f, boardBox(letter))
        click(t.toView(p).let { Offset(it.x, it.y) })
    }
    waitForIdle()
}

fun ComposeTestRule.writeLetter(letter: Letter) {
    letter.tracks.strokes.indices.forEach { trace(letter, it) }
    letter.tracks.dots.forEach { dot(letter, it.center) }
}
