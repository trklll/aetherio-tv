package com.nuvio.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.theme.InterFamily

internal enum class BigPictureKeyboardMode(val label: String) {
    Lowercase("abc"), Uppercase("ABC"), Numeric("123")
}

private val letterRows = listOf("abcdef", "ghijkl", "mnñopq", "rstuvw", "xyz")
private val numberRows = listOf("123456", "7890`'", "\";:~=*", "+-_,.?", "!@#€%^", "&|/\\()", "[]{}<>")

internal fun bigPictureKeyboardRows(mode: BigPictureKeyboardMode): List<String> = when (mode) {
    BigPictureKeyboardMode.Lowercase -> letterRows
    BigPictureKeyboardMode.Uppercase -> letterRows.map { it.uppercase() }
    BigPictureKeyboardMode.Numeric -> numberRows
}

internal fun isBigPictureKeyboardCharacter(character: Char): Boolean =
    character.isLetterOrDigit() || numberRows.any { character in it }

@Composable
internal fun BigPictureKeyboard(
    mode: BigPictureKeyboardMode,
    scale: Float,
    onModeChange: (BigPictureKeyboardMode) -> Unit,
    onCharacter: (Char) -> Unit,
    onDelete: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    showUppercase: Boolean = false,
    enabled: Boolean = true,
    focusFor: (String) -> Modifier = { Modifier },
    onFocus: (String) -> Unit = {},
    onRightEdge: (() -> Boolean)? = null
) {
    fun keyModifier(id: String, rightEdge: Boolean): Modifier = focusFor(id).onPreviewKeyEvent { event ->
        rightEdge && event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight &&
            onRightEdge?.invoke() == true
    }

    Column(modifier.width(432.dp * scale)) {
        val modes = BigPictureKeyboardMode.entries.filter { showUppercase || it != BigPictureKeyboardMode.Uppercase }
        Row(
            Modifier.fillMaxWidth().height(68.dp * scale)
                .border(1.dp * scale, Color.White.copy(alpha = 0.12f), CircleShape)
                .padding(8.dp * scale),
            horizontalArrangement = Arrangement.spacedBy(8.dp * scale)
        ) {
            modes.forEach { option ->
                KeyboardKey(
                    label = option.label, scale = scale, size = 24,
                    modifier = Modifier.weight(1f).height(52.dp * scale)
                        .then(keyModifier(option.label, option == modes.last())),
                    enabled = enabled, selectedMode = option == mode,
                    onFocus = { onFocus(option.label) },
                    onClick = { onModeChange(option) }
                )
            }
        }
        Spacer(Modifier.height(12.dp * scale))
        bigPictureKeyboardRows(mode).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp * scale)) {
                row.forEachIndexed { index, character ->
                    val id = character.toString()
                    KeyboardKey(
                        label = id, scale = scale, size = 46,
                        modifier = Modifier.size(65.dp * scale, 76.dp * scale)
                            .then(keyModifier(id, index == row.lastIndex)),
                        enabled = enabled,
                        onFocus = { onFocus(id) },
                        onClick = { onCharacter(character) }
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().height(68.dp * scale),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val actions = listOf(
                Triple("space", stringResource(R.string.bp_search_space), { onCharacter(' ') }),
                Triple("delete", stringResource(R.string.bp_search_delete), onDelete),
                Triple("clear", stringResource(R.string.bp_search_clear), onClear)
            )
            actions.forEach { (id, label, action) ->
                KeyboardKey(
                    label = label, scale = scale, size = 24,
                    modifier = Modifier.weight(1f).height(56.dp * scale).then(keyModifier(id, id == "clear")),
                    enabled = enabled, backspace = id == "delete",
                    onFocus = { onFocus(id) }, onClick = action
                )
            }
        }
    }
}

@Composable
private fun KeyboardKey(
    label: String,
    scale: Float,
    size: Int,
    modifier: Modifier,
    enabled: Boolean,
    selectedMode: Boolean? = null,
    backspace: Boolean = false,
    onFocus: () -> Unit,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = if (selectedMode != null) CircleShape else RoundedCornerShape(20.dp * scale)
    val background = when {
        focused -> Color.White
        selectedMode == true -> Color.White.copy(alpha = 0.12f)
        else -> Color.Transparent
    }
    val foreground = when {
        focused -> Color(0xFF121212)
        selectedMode == true -> Color.White
        else -> Color.White.copy(alpha = 0.58f)
    }
    Box(
        modifier.background(background, shape)
            .onFocusChanged { if (it.isFocused) onFocus() }
            .semantics {
                if (selectedMode != null) selected = selectedMode
                if (backspace) contentDescription = label
            }
            .clickable(
                interactionSource = interaction, indication = null, enabled = enabled,
                role = if (selectedMode == null) Role.Button else Role.Tab, onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (backspace) {
            Icon(Icons.AutoMirrored.Filled.Backspace, null, Modifier.size(40.dp * scale), tint = foreground)
        } else {
            Text(
                label, color = foreground, fontSize = (size * scale).sp, maxLines = 1,
                fontWeight = if (selectedMode != null) FontWeight.SemiBold else FontWeight.Medium,
                fontFamily = InterFamily
            )
        }
    }
}
