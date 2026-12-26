package com.nuvio.tv.ui.screens.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Text
import com.nuvio.tv.ui.util.requireFreshSelectPress

internal data class ProfilePopupAction(
    val label: String,
    val destructive: Boolean = false,
    val run: () -> Unit
)

private val popupEase = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

@Composable
internal fun ProfileActionPopup(
    title: String,
    actions: List<ProfilePopupAction>,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    suppressFirstKeyUp: Boolean = false,
    horizontalActions: Boolean = false
) {
    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val initialFocus = remember { FocusRequester() }
    fun close(action: () -> Unit) {
        if (pendingAction != null) return
        pendingAction = action
        visibility.targetState = false
    }
    LaunchedEffect(visibility.isIdle, visibility.currentState, pendingAction) {
        if (visibility.isIdle && !visibility.currentState) pendingAction?.invoke()
    }
    Dialog(
        onDismissRequest = { close(onDismiss) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val view = LocalView.current
        SideEffect { (view.parent as? DialogWindowProvider)?.window?.setDimAmount(0.32f) }
        AnimatedVisibility(
            visibleState = visibility,
            enter = fadeIn(tween(180, easing = popupEase)) + scaleIn(tween(220, easing = popupEase), initialScale = 0.94f),
            exit = fadeOut(tween(115)) + scaleOut(tween(145, easing = popupEase), targetScale = 0.97f)
        ) {
            LaunchedEffect(Unit) {
                withFrameNanos { }
                initialFocus.requestFocus()
            }
            val shape = RoundedCornerShape(22.dp)
            Box(
                Modifier.width(350.dp)
                    .shadow(12.dp, shape)
                    .clip(shape)
                    .background(Color(0xF0222324))
                    .border(1.dp, Color.White.copy(alpha = 0.09f), shape)
                    .then(if (suppressFirstKeyUp) Modifier.requireFreshSelectPress() else Modifier)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                    if (subtitle != null) {
                        Text(subtitle, color = Color(0xFFCDCDCD), fontSize = 16.sp, lineHeight = 21.sp)
                    }
                    if (horizontalActions) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            actions.forEachIndexed { index, action ->
                                ProfilePopupButton(
                                    action,
                                    Modifier.weight(1f).then(if (index == 0) Modifier.focusRequester(initialFocus) else Modifier)
                                ) { close(action.run) }
                            }
                        }
                    } else {
                        actions.forEachIndexed { index, action ->
                            ProfilePopupButton(
                                action,
                                Modifier.fillMaxWidth().then(if (index == 0) Modifier.focusRequester(initialFocus) else Modifier)
                            ) { close(action.run) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfilePopupButton(action: ProfilePopupAction, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        scale = ButtonDefaults.scale(focusedScale = 1f),
        colors = ButtonDefaults.colors(
            containerColor = if (action.destructive) Color(0xFF502628) else Color(0xFF3A3B3D),
            contentColor = if (action.destructive) Color(0xFFFFB0AA) else Color.White,
            focusedContainerColor = Color(0xFFF3F3F3),
            focusedContentColor = if (action.destructive) Color(0xFF8C201E) else Color(0xFF171717)
        )
    ) {
        Text(action.label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}
