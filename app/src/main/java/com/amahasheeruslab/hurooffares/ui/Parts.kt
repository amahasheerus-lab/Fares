package com.amahasheeruslab.hurooffares.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.amahasheeruslab.hurooffares.R
import com.amahasheeruslab.hurooffares.engine.Letter

/** زر كقطعة ورق سميكة تنضغط تحت الإصبع. */
@Composable
fun Paper(
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    color: Color = Ink.ivory,
    edge: Color = Ink.sandDeep,
    corner: Dp = 24.dp,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val lift by animateFloatAsState(if (pressed) 0.2f else 1f, spring(stiffness = 900f), label = "lift")
    Box(
        modifier
            .graphicsLayer { translationY = (1 - lift) * 5.dp.toPx() }
            .drawBehind {
                val d = 5.dp.toPx() * lift
                drawRoundRect(edge, Offset(0f, d), Size(size.width, size.height), CornerRadius(corner.toPx()))
            }
            .clip(RoundedCornerShape(corner))
            .background(color)
            .border(1.5.dp, edge, RoundedCornerShape(corner))
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
fun IconPaper(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    color: Color = Ink.ivory,
    edge: Color = Ink.sandDeep,
    tint: Color = Ink.navy,
) = Paper(onClick, label, modifier.size(size), color, edge, corner = size * 0.34f) {
    Icon(icon, null, Modifier.size(size * 0.52f), tint = tint)
}

/** زر رئيسي بأيقونة ونص. */
@Composable
fun WideButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Ink.sea,
    edge: Color = Ink.seaDeep,
    ink: Color = Color.White,
) = Paper(onClick, text, modifier.heightIn(min = 64.dp), color, edge) {
    Row(
        Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, Modifier.size(30.dp), tint = ink)
        Text(text, style = MaterialTheme.typography.titleLarge, color = ink)
    }
}

/** صورة كلمة كل حرف. قائمة صريحة كي لا يحذفها تقليص الموارد. */
val PICTURES = mapOf(
    "alif" to R.drawable.pic_alif, "ba" to R.drawable.pic_ba, "ta" to R.drawable.pic_ta, "tha" to R.drawable.pic_tha,
    "jim" to R.drawable.pic_jim, "ha" to R.drawable.pic_ha, "kha" to R.drawable.pic_kha, "dal" to R.drawable.pic_dal,
    "dhal" to R.drawable.pic_dhal, "ra" to R.drawable.pic_ra, "zay" to R.drawable.pic_zay, "sin" to R.drawable.pic_sin,
    "shin" to R.drawable.pic_shin, "sad" to R.drawable.pic_sad, "dad" to R.drawable.pic_dad, "tah" to R.drawable.pic_tah,
    "zah" to R.drawable.pic_zah, "ayn" to R.drawable.pic_ayn, "ghayn" to R.drawable.pic_ghayn, "fa" to R.drawable.pic_fa,
    "qaf" to R.drawable.pic_qaf, "kaf" to R.drawable.pic_kaf, "lam" to R.drawable.pic_lam, "mim" to R.drawable.pic_mim,
    "nun" to R.drawable.pic_nun, "haa" to R.drawable.pic_haa, "waw" to R.drawable.pic_waw, "ya" to R.drawable.pic_ya,
)

@Composable
fun picturePainter(id: String) = painterResource(PICTURES.getValue(id))

@Composable
fun Picture(id: String, modifier: Modifier = Modifier, label: String? = null) =
    Image(picturePainter(id), label, modifier, contentScale = ContentScale.Fit)

/** الكلمة المتصلة مع إبراز الحرف وحركاته داخلها دون فصل. */
@Composable
fun WordText(letter: Letter, size: TextUnit, modifier: Modifier = Modifier, highlight: Color = Ink.coralDeep) {
    val word = letter.word
    val at = word.indexOf(letter.glyph)
    var end = at + 1
    while (end < word.length && word[end] in MARKS) end++
    Text(
        buildAnnotatedString {
            append(word.substring(0, at))
            withStyle(SpanStyle(color = highlight)) { append(word.substring(at, end)) }
            append(word.substring(end))
        },
        modifier,
        style = TextStyle(fontFamily = Naskh, fontWeight = FontWeight.Bold, fontSize = size, lineHeight = size * 1.7f, color = Ink.navy),
    )
}

private val MARKS = '\u064B'..'\u0652'

fun plain(text: String) = text.filter { it !in MARKS }

/** «الباء» بدل «باء» في الجمل. */
fun Letter.theName() = "ال${plain(name)}"

@Composable
fun Glyph(text: String, size: TextUnit, modifier: Modifier = Modifier, color: Color = Ink.navy) = Text(
    text,
    modifier,
    style = TextStyle(fontFamily = Naskh, fontWeight = FontWeight.Bold, fontSize = size, lineHeight = size * 1.5f, color = color),
    maxLines = 1,
)

fun Modifier.card(color: Color = Ink.ivory, corner: Dp = 28.dp, line: Color = Ink.sandDeep) =
    clip(RoundedCornerShape(corner)).background(color).border(1.5.dp, line, RoundedCornerShape(corner))
