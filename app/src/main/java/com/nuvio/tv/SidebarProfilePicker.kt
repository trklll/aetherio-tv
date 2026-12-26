package com.nuvio.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.clickable
import com.nuvio.tv.ui.util.rememberLongPressKeyTracker
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.domain.model.UserProfile
import com.nuvio.tv.ui.components.ProfileAvatarCircle
import com.nuvio.tv.ui.theme.InterFamily
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

@Composable
internal fun SidebarProfilePicker(
    profiles: List<UserProfile>,
    activeProfileId: Int,
    focusEnabled: Boolean,
    selectionEnabled: Boolean,
    canAddProfile: Boolean,
    scale: Float,
    maxHeight: Dp,
    hazeState: HazeState?,
    avatarUrl: (UserProfile) -> String?,
    onBack: () -> Unit,
    onAddProfile: () -> Unit,
    onProfileOptions: ((UserProfile) -> Unit)?,
    onProfileClick: (UserProfile) -> Unit
) {
    val entries: List<UserProfile?> = if (canAddProfile) profiles + listOf<UserProfile?>(null) else profiles
    val entryIds = entries.map { it?.id }
    val requesters = remember(entryIds) { entryIds.associateWith { FocusRequester() } }
    var focusedId by remember { mutableStateOf<Int?>(activeProfileId) }
    val forward = if (LocalLayoutDirection.current == LayoutDirection.Ltr) Key.DirectionRight else Key.DirectionLeft
    val panelShape = RoundedCornerShape(38.dp * scale)

    LaunchedEffect(focusEnabled, entryIds) {
        if (focusEnabled && entries.isNotEmpty()) {
            val target = when {
                focusedId in requesters -> focusedId
                activeProfileId in requesters -> activeProfileId
                else -> entryIds.first()
            }
            withFrameNanos { }
            requesters.getValue(target).requestFocus()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp * scale)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(R.drawable.bp_rail_back), null,
                Modifier.size(13.dp * scale, 30.dp * scale),
                tint = Color.White.copy(alpha = 0.92f)
            )
            Row(
                Modifier.height(60.dp * scale)
                    .clip(CircleShape)
                    .background(Color(0xE23B3B3D))
                    .focusProperties { canFocus = false }
                    .clickable(
                        enabled = focusEnabled,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onBack
                    )
                    .padding(start = 8.dp * scale, end = 20.dp * scale),
                horizontalArrangement = Arrangement.spacedBy(9.dp * scale),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.AccountCircle, null, Modifier.size(42.dp * scale), tint = Color.White)
                Text(
                    stringResource(R.string.bp_rail_switch_profile),
                    color = Color.White.copy(alpha = 0.72f),
                    fontFamily = InterFamily,
                    fontSize = (22f * scale).sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Column(
            Modifier.width(384.dp * scale).heightIn(max = (maxHeight - 72.dp * scale).coerceAtLeast(0.dp))
                .shadow(8.dp * scale, panelShape)
                .clip(panelShape)
                .then(if (hazeState != null) Modifier.hazeEffect(hazeState) {
                    blurRadius = 60.dp * scale
                    noiseFactor = 0f
                    inputScale = HazeInputScale.Fixed(0.25f)
                } else Modifier.background(Color(0xE6272729)))
                .background(Color.White.copy(alpha = 0.12f))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp * scale, vertical = 22.dp * scale)
                .focusGroup(),
            verticalArrangement = Arrangement.spacedBy(12.dp * scale)
        ) {
            entries.chunked(2).forEachIndexed { row, pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp * scale)) {
                    pair.forEachIndexed { column, profile ->
                        val id = profile?.id
                        val index = row * 2 + column
                        key(id) {
                            SidebarProfileTile(
                                profile = profile,
                                avatarUrl = profile?.let(avatarUrl),
                                active = profile?.id == activeProfileId,
                                scale = scale,
                                enabled = focusEnabled,
                                onOptions = if (profile != null && selectionEnabled) onProfileOptions?.let { open -> { open(profile) } } else null,
                                onClick = {
                                    if (profile == null) onAddProfile()
                                    else if (selectionEnabled) onProfileClick(profile)
                                },
                                modifier = Modifier.width(172.dp * scale)
                                    .focusRequester(requesters.getValue(id))
                                    .onFocusChanged { if (it.isFocused) focusedId = id }
                                    .onPreviewKeyEvent { event ->
                                        val next = when (event.key) {
                                            Key.DirectionUp -> index - 2
                                            Key.DirectionDown -> {
                                                if (row < entries.lastIndex / 2) {
                                                    (index + 2).coerceAtMost(entries.lastIndex)
                                                } else index
                                            }
                                            Key.DirectionLeft, Key.DirectionRight -> {
                                                if (event.key == forward && column == 0 && pair.size == 2) index + 1
                                                else if (event.key != forward && column == 1) index - 1
                                                else index
                                            }
                                            else -> return@onPreviewKeyEvent false
                                        }
                                        if (event.type == KeyEventType.KeyDown && next != index && next in entries.indices) {
                                            requesters.getValue(entryIds[next]).requestFocus()
                                        }
                                        true
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarProfileTile(
    profile: UserProfile?,
    avatarUrl: String?,
    active: Boolean,
    scale: Float,
    enabled: Boolean,
    onClick: () -> Unit,
    onOptions: (() -> Unit)?,
    modifier: Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val hold = rememberLongPressKeyTracker()
    val zoom by animateFloatAsState(if (focused && enabled) 1.08f else 1f, tween(180), label = "Profile focus")
    val avatarSize = 160.dp * scale
    Column(
        modifier.focusProperties { canFocus = enabled }
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                val open = onOptions ?: return@onPreviewKeyEvent false
                val native = event.nativeKeyEvent
                if (native.keyCode == AndroidKeyEvent.KEYCODE_MENU) {
                    if (event.type == KeyEventType.KeyDown && native.repeatCount == 0) open()
                    true
                } else {
                    hold.handle(native, { it == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
                        it == AndroidKeyEvent.KEYCODE_ENTER || it == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER }, open)
                }
            }
            .selectable(
                selected = active,
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp * scale)
    ) {
        Box(Modifier.size(avatarSize).graphicsLayer { scaleX = zoom; scaleY = zoom }) {
            if (profile == null) {
                Box(
                    Modifier.size(avatarSize).background(
                        Color.White.copy(alpha = if (focused) 0.30f else 0.17f),
                        CircleShape
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Add, null, Modifier.size(62.dp * scale), tint = Color.White)
                }
            } else {
                ProfileAvatarCircle(
                    name = profile.name,
                    colorHex = profile.avatarColorHex,
                    size = avatarSize,
                    avatarImageUrl = avatarUrl,
                    imageCrossfade = false,
                    neutralFallback = true,
                    modifier = Modifier.clearAndSetSemantics {}
                )
            }
            if (active) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(36.dp * scale)
                        .background(Color(0xFF32CF58), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Check, null, Modifier.size(23.dp * scale), tint = Color.White)
                }
            }
        }
        Text(
            profile?.name ?: stringResource(R.string.profile_add),
            color = Color.White.copy(alpha = if (focused) 1f else 0.65f),
            fontFamily = InterFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (22f * scale).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
