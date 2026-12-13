@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.StarHalf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.zIndex
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.R
import java.text.NumberFormat
import kotlinx.coroutines.delay

@Composable
internal fun DetailRatingControl(
    rating: Int?,
    onRate: (Int) -> Unit,
    onFocused: () -> Unit,
    onEnterContent: () -> Boolean
) {
    val layout = currentBigPictureDetailLayout()
    var expanded by remember { mutableStateOf(false) }
    var step by remember { mutableIntStateOf(1) }
    var feedback by remember { mutableIntStateOf(0) }
    val formatter = remember { NumberFormat.getNumberInstance() }
    val label = stringResource(R.string.big_picture_detail_rate)
    val currentLabel = formatter.format((if (expanded) step else rating ?: 0) / 2f)

    fun rate() {
        onRate(step)
        feedback = step
        expanded = false
    }

    LaunchedEffect(feedback) {
        if (feedback != 0) {
            delay(980)
            feedback = 0
        }
    }

    BackHandler(enabled = expanded) { expanded = false }
    val pillWidth by animateDpAsState(
        layout.dp(if (expanded) 238 else if (feedback == 0) 42 else if (feedback % 2 == 0) 68 else 82),
        tween(220), label = "detailRatingWidth"
    )
    // Keep the picker on the same vertical baseline as the other hero actions.
    val pillHeight = layout.dp(42)

    Box(
        Modifier.size(layout.dp(42)).zIndex(1f)
            .onFocusChanged {
                if (it.isFocused) {
                    step = rating ?: 1
                    expanded = true
                    onFocused()
                } else {
                    expanded = false
                }
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> if (expanded && step > 1) { step--; true } else false
                    Key.DirectionRight -> {
                        if (!expanded) step = rating ?: 1 else step = (step + 1).coerceAtMost(10)
                        expanded = true
                        true
                    }
                    Key.DirectionDown -> onEnterContent()
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (event.nativeKeyEvent.repeatCount == 0) {
                            if (expanded) rate() else expanded = true
                        }
                        true
                    }
                    else -> false
                }
            }
            .semantics {
                contentDescription = label
                stateDescription = currentLabel
                role = Role.Button
                onClick {
                    if (expanded) rate() else expanded = true
                    true
                }
            }
            .focusable()
    ) {
        Row(
            Modifier
                .wrapContentWidth(Alignment.Start, unbounded = true).requiredWidth(pillWidth)
                .height(pillHeight)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = if (expanded) 0.10f else 0.08f))
                .border(layout.dp(1), Color.White.copy(alpha = 0.12f), CircleShape),
            horizontalArrangement = Arrangement.spacedBy(layout.dp(if (expanded) 22 else 3), Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (feedback != 0 && !expanded) {
                Text(formatter.format(feedback / 2f), style = detailTextStyle(20, 22, FontWeight.ExtraBold), color = Color.White)
            }
            repeat(if (expanded) 5 else 1) { index ->
                val filled = if (expanded) step - index * 2 else if (rating == null) 0 else 2
                val icon = when {
                    filled >= 2 -> Icons.Rounded.Star
                    filled == 1 -> Icons.Rounded.StarHalf
                    else -> Icons.Rounded.StarBorder
                }
                Icon(icon, null, Modifier.size(layout.dp(26)), tint = Color.White)
            }
        }
    }
}
