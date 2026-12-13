package com.nuvio.tv.ui.screens.detail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Text

@OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)
@Composable
internal fun DetailSynopsisDialog(description: String, onDismiss: () -> Unit) {
    val layout = currentBigPictureDetailLayout()
    val focus = remember { FocusRequester() }
    val scroll = rememberScrollState()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LaunchedEffect(Unit) { focus.requestFocusAfterFrames() }
        BackHandler(onBack = onDismiss)
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val shape = RoundedCornerShape(layout.dp(18))
            Box(
                Modifier.width(layout.dp(560)).heightIn(max = minOf(maxHeight * 0.56f, layout.dp(420)))
                    .clip(shape).background(Color(0xF2191919))
                    .focusRequester(focus).focusable()
                    .verticalScroll(scroll)
                    .padding(horizontal = layout.dp(30), vertical = layout.dp(28))
            ) {
                Text(description, style = detailTextStyle(15, 26), color = Color.White.copy(alpha = 0.82f))
            }
        }
    }
}
