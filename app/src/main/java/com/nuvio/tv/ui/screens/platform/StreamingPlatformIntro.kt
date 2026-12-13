@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.platform

import android.net.Uri
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.StreamingPlatform
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
internal fun StreamingPlatformIntro(
    platform: StreamingPlatform,
    scale: Float,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val finish by rememberUpdatedState(onFinish)
    val skip = remember { FocusRequester() }
    val player = remember(platform) {
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
            setMediaItem(MediaItem.fromUri(Uri.parse("android.resource://${context.packageName}/${platform.introResource}")))
        }
    }
    DisposableEffect(player, owner) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) finish()
            }

            override fun onPlayerError(error: PlaybackException) {
                finish()
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> player.play()
                Lifecycle.Event.ON_PAUSE -> player.pause()
                else -> Unit
            }
        }
        player.addListener(listener)
        player.prepare()
        player.playWhenReady = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }
    BackHandler(onBack = onFinish)
    LaunchedEffect(player) {
        skip.requestFocus()
        delay(25_000)
        finish()
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF030405))) {
        AndroidView(
            factory = {
                (LayoutInflater.from(it).inflate(R.layout.trailer_player_view, null) as PlayerView).apply {
                    useController = false
                    isFocusable = false
                    descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
            },
            update = { it.player = player },
            onRelease = { it.player = null },
            modifier = Modifier.fillMaxSize()
        )
        Button(
            onClick = onFinish,
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(end = (32 * scale).dp, bottom = (24 * scale).dp)
                .height((44 * scale).dp)
                .focusRequester(skip),
            colors = ButtonDefaults.colors(
                containerColor = Color.White.copy(alpha = 0.16f),
                contentColor = Color.White,
                focusedContainerColor = Color.White.copy(alpha = 0.28f),
                focusedContentColor = Color.White
            ),
            scale = ButtonDefaults.scale(focusedScale = 1f),
            contentPadding = PaddingValues(horizontal = (16 * scale).dp)
        ) {
            Text(stringResource(R.string.platform_skip_intro), fontSize = (14 * scale).sp, fontWeight = FontWeight.Bold)
        }
    }
}
