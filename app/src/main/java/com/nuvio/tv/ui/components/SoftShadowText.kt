package com.nuvio.tv.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text

@Composable
internal fun SoftShadowText(
    text: String,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    drawShadow: Boolean = true
) {
    val shadow = if (drawShadow) with(LocalDensity.current) {
        Shadow(Color.Black.copy(alpha = 0.48f), Offset(0f, 1.dp.toPx()), 3.dp.toPx())
    } else Shadow.None
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = text,
        color = color,
        style = style.copy(shadow = shadow),
        modifier = modifier.drawWithContent {
            val paragraph = layout?.multiParagraph
            if (paragraph == null) {
                drawContent()
            } else {
                // Keep the measured ellipsis but paint outside the text bounds
                // so the blur can fade out instead of hitting a rectangular clip.
                drawIntoCanvas { canvas -> paragraph.paint(canvas, color, shadow) }
            }
        },
        onTextLayout = { layout = it },
        minLines = minLines,
        maxLines = maxLines,
        overflow = overflow
    )
}
