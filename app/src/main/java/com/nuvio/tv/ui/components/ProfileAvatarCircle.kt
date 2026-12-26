package com.nuvio.tv.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nuvio.tv.R
import com.nuvio.tv.ui.theme.NuvioPrimitives

internal val profileMascotDrawables = linkedMapOf(
    "profile_mascot_3" to R.drawable.profile_mascot_3,
    "profile_mascot_4" to R.drawable.profile_mascot_4,
    "profile_mascot_5" to R.drawable.profile_mascot_5
)

internal fun profileAvatarImageModel(url: String): Any =
    if (url.startsWith("android.resource://")) profileMascotDrawables[url.substringAfterLast('/')] ?: url else url

@Composable
fun ProfileAvatarCircle(
    name: String,
    colorHex: String,
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
    isSelected: Boolean = false,
    avatarImageUrl: String? = null,
    imageCrossfade: Boolean = true,
    neutralFallback: Boolean = false
) {
    val avatarColor = runCatching { Color(android.graphics.Color.parseColor(colorHex)) }
        .getOrDefault(NuvioPrimitives.blue500)
    val context = LocalContext.current
    val imageRequest = remember(context, avatarImageUrl, imageCrossfade) {
        avatarImageUrl?.let {
            ImageRequest.Builder(context)
                .data(profileAvatarImageModel(it))
                .crossfade(imageCrossfade)
                .build()
        }
    }

    var imageFailed by remember(avatarImageUrl) { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (neutralFallback) Color(0xFF9298A3) else avatarColor, CircleShape)
            .then(
                if (isSelected) {
                    Modifier.border(3.dp, Color.White, CircleShape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (imageRequest != null && !imageFailed) {
            AsyncImage(
                model = imageRequest,
                contentDescription = name,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
                onError = { imageFailed = true }
            )
        } else {
            AvatarInitials(name, size)
        }
    }
}


@Composable
internal fun AvatarInitials(name: String, size: Dp) {
    val initials = remember(name) {
        name.trim().split(Regex("""\s+""")).filter(String::isNotBlank).take(2)
            .joinToString("") { word -> word.take(Character.charCount(word.codePointAt(0))).uppercase() }
            .ifEmpty { "?" }
    }
    Text(
        text = initials,
        color = Color.White,
        fontSize = (size.value * 0.40f).sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1
    )
}
