@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.player

import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.data.repository.SkipInterval
import com.nuvio.tv.data.repository.segmentCategory

private const val NextEpisodeCountdownMs = 12_000L

@Composable
internal fun SkipIntroButton(
    interval: SkipInterval,
    controlsVisible: Boolean,
    height: Dp,
    textSize: Float,
    scale: Float,
    focusRequester: FocusRequester,
    timelineFocusRequester: FocusRequester,
    onSkip: () -> Unit,
    onControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(controlsVisible) {
        if (!controlsVisible) {
            withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
        }
    }
    val label = when {
        interval.type == "movie-credits" -> R.string.player_skip_outro
        else -> when (segmentCategory(interval.type)) {
            "opening" -> R.string.player_skip_intro
            "recap" -> R.string.skip_recap
            "ending" -> R.string.player_skip_outro
            else -> R.string.skip_generic
        }
    }
    FloatingPlaybackButton(
        onClick = onSkip,
        height = height,
        shape = RoundedCornerShape(height * 0.3f),
        scale = scale,
        color = Color.White,
        modifier = modifier
            .focusRequester(focusRequester)
            .focusProperties { down = timelineFocusRequester }
            .floatingActionControls(onControls)
    ) {
        Text(
            text = stringResource(label),
            modifier = Modifier.padding(horizontal = 20.dp * scale),
            color = Color.Black,
            fontSize = textSize.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

@Composable
internal fun NextEpisodePrompt(
    autoPlay: Boolean,
    running: Boolean,
    controlsVisible: Boolean,
    height: Dp,
    textSize: Float,
    scale: Float,
    focusRequester: FocusRequester,
    onPlay: () -> Unit,
    onCancel: () -> Unit,
    onControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cancelRequester = remember { FocusRequester() }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val latestOnPlay by rememberUpdatedState(onPlay)
    var elapsed by remember { mutableLongStateOf(0L) }
    var initiallyFocused by remember { mutableStateOf(false) }

    LaunchedEffect(controlsVisible) {
        if (!initiallyFocused || !controlsVisible) {
            withFrameNanos { }
            initiallyFocused = runCatching { focusRequester.requestFocus() }.getOrDefault(false)
        }
    }
    LaunchedEffect(autoPlay, running, lifecycleState) {
        if (!autoPlay || !running || !lifecycleState.isAtLeast(Lifecycle.State.RESUMED)) return@LaunchedEffect
        var lastFrame = withFrameNanos { it }
        while (elapsed < NextEpisodeCountdownMs) {
            val frame = withFrameNanos { it }
            elapsed += ((frame - lastFrame) / 1_000_000).coerceIn(0L, 250L)
            lastFrame = frame
        }
        latestOnPlay()
    }

    Row(
        modifier = modifier.onPreviewKeyEvent { event ->
            val key = event.nativeKeyEvent
            val towardEnd = when (key.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> isRtl
                KeyEvent.KEYCODE_DPAD_RIGHT -> !isRtl
                else -> return@onPreviewKeyEvent false
            }
            if (key.action == KeyEvent.ACTION_DOWN && key.repeatCount == 0) {
                val target = if (towardEnd) cancelRequester else focusRequester
                target.requestFocus()
            }
            true
        },
        horizontalArrangement = Arrangement.spacedBy(32.dp * scale),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FloatingPlaybackButton(
            onClick = onPlay,
            height = height,
            shape = RoundedCornerShape(height * 0.3f),
            scale = scale,
            color = if (autoPlay) Color(0xFF99999B) else Color.White,
            modifier = Modifier.focusRequester(focusRequester)
                .floatingActionControls(onControls)
        ) {
            if (autoPlay) {
                Box(
                    Modifier.matchParentSize(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        Modifier.fillMaxHeight()
                            .fillMaxWidth((elapsed.toFloat() / NextEpisodeCountdownMs).coerceIn(0f, 1f))
                            .background(Color.White)
                    )
                }
            }
            Row(
                modifier = Modifier.padding(horizontal = 24.dp * scale),
                horizontalArrangement = Arrangement.spacedBy(12.dp * scale),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.PlayArrow, null, Modifier.size((textSize * 1.1f).dp), tint = Color.Black)
                Text(
                    stringResource(R.string.next_episode_label),
                    color = Color.Black,
                    fontSize = textSize.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }
        val cancelLabel = stringResource(R.string.player_cancel_next_episode)
        FloatingPlaybackButton(
            onClick = onCancel,
            height = height,
            shape = CircleShape,
            scale = scale,
            color = Color(0xE0404044),
            focusedColor = Color(0xFFF6F6F7),
            width = height,
            modifier = Modifier
                .focusRequester(cancelRequester)
                .semantics { contentDescription = cancelLabel }
                .floatingActionControls(onControls)
        ) {
            Icon(Icons.Default.Close, null, Modifier.size(height * 0.54f), tint = androidx.tv.material3.LocalContentColor.current)
        }
    }
}

@Composable
private fun FloatingPlaybackButton(
    onClick: () -> Unit,
    height: Dp,
    shape: Shape,
    scale: Float,
    color: Color,
    modifier: Modifier,
    focusedColor: Color = color,
    width: Dp = Dp.Unspecified,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = modifier.height(height).shadow(18.dp * scale, shape, clip = false),
        colors = CardDefaults.colors(
            containerColor = color,
            focusedContainerColor = focusedColor,
            contentColor = Color.White,
            focusedContentColor = Color.Black,
        ),
        shape = CardDefaults.shape(shape = shape),
        border = CardDefaults.border(
            focusedBorder = Border(BorderStroke(3.dp * scale, Color.White.copy(alpha = 0.6f)), shape = shape)
        ),
        scale = CardDefaults.scale(focusedScale = 1.04f),
    ) {
        Box(
            modifier = Modifier.width(width).height(height).align(Alignment.CenterHorizontally),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

private fun Modifier.floatingActionControls(onControls: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    val key = event.nativeKeyEvent
    if (key.action == android.view.KeyEvent.ACTION_DOWN &&
        (key.keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP || key.keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN)
    ) {
        onControls()
        true
    } else false
}
