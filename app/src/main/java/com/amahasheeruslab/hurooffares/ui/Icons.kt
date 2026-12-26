package com.amahasheeruslab.hurooffares.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** أيقونات أصلية بخط واحد، تُلوَّن من مكان الاستخدام. */
object Icons {
    private fun line(name: String, stroke: String, fill: String? = null) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            PathParser().parsePathString(stroke).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = 2.2f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
        if (fill != null) addPath(PathParser().parsePathString(fill).toNodes(), fill = SolidColor(Color.Black))
    }.build()

    private fun dot(x: Float, y: Float, r: Float) = "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

    /** الرجوع في واجهة من اليمين يتجه يمينًا. */
    val back = line("back", "M5 12H19M13 6L19 12L13 18")
    val home = line("home", "M4 11L12 4L20 11M6 10V20H18V10M10 20V15H14V20")
    val grid = line("grid", "M4 4H10V10H4ZM14 4H20V10H14ZM4 14H10V20H4ZM14 14H20V20H14Z")
    val speaker = line("speaker", "M4 9.5V14.5H7.5L12 18.5V5.5L7.5 9.5ZM15.5 9C17 10.7 17 13.3 15.5 15M18 6.5C21 9.6 21 14.4 18 17.5")
    val ear = line("ear", "M7 10C7 6 9.5 4 12.5 4C16 4 18 6.6 18 9.6C18 13.6 14.4 14 14 17C13.7 19.2 12.4 20.4 10.8 20.4C9.2 20.4 8.2 19.4 8 18M10.4 10.2C10.4 8.4 11.4 7.4 12.7 7.4C14 7.4 14.8 8.4 14.8 9.6C14.8 11.2 13.2 11.4 12.6 13")
    val brush = line("brush", "M20 4L10.5 13.5M8.5 12.5L11.5 15.5M8.6 13.6C6 13.6 6.4 17.4 3.6 18.6C7.6 21 11.4 18.6 10.6 15.6")
    val dashes = line("dashes", "M4 8C4.2 9.6 4.8 11 5.8 12.2M8.6 14.4C10.6 15.2 13.4 15.2 15.4 14.4M18.2 12.2C19.2 11 19.8 9.6 20 8", dot(12f, 19f, 1.6f))
    val free = line("free", "M4 17C6 8 9 6 10 9C11 12 7 16 9.5 16.5C12 17 13 9 15.5 9.5C18 10 14.5 15 16.5 16C18 16.7 19.4 15.4 20 14")
    val dots = line("dots", "M4 6C4.4 10.6 7.6 12.4 12 12.4C16.4 12.4 19.6 10.6 20 6", dot(8f, 18f, 2.1f) + dot(16f, 18f, 2.1f))
    val again = line("again", "M19 12A7 7 0 1 1 16.6 6.7M17 3V7H13")
    val next = line("next", "M19 12H5M11 6L5 12L11 18")
    val hand = line("hand", "M8 12V6.4C8 4.6 10.6 4.6 10.6 6.4V11V4.8C10.6 3 13.2 3 13.2 4.8V11V6C13.2 4.4 15.8 4.4 15.8 6V12.5L17.2 10.6C18.4 9.2 20.4 10.4 19.4 12.2L16.6 17.4C15.6 19.4 14.2 20.6 12 20.6C9 20.6 7.6 18.8 6.8 17L5 13C4.4 11.4 6.6 10.4 7.4 12Z")
    val check = line("check", "M5 12.5L10 17.5L19.5 7")
    val lock = line("lock", "M6 11H18V20H6ZM8.5 11V8C8.5 3.4 15.5 3.4 15.5 8V11", dot(12f, 15.4f, 1.5f))
    val rest = line("rest", "M5 9H16V14C16 17 14 19 10.5 19C7 19 5 17 5 14ZM16 10.5H17.5C20.5 10.5 20.5 15 17.5 15H15.8M8 3.5C7 4.8 9 5 8 6.4M12.5 3.5C11.5 4.8 13.5 5 12.5 6.4")
    val erase = line("erase", "M5 7H19M9.5 7V4.5H14.5V7M7 7L8 20H16L17 7M10.5 11V16M13.5 11V16")
    val pencil = line("pencil", "M5 19L6 14.6L15.6 5C16.6 4 20 7.4 19 8.4L9.4 18ZM13.8 6.8L17.2 10.2")
}
