package com.nuvio.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import com.nuvio.tv.R

@Composable
fun WatchedMarker(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    iconSize: Dp = 11.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .background(Color(0xDE202023), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            tint = Color.White,
            contentDescription = stringResource(R.string.episodes_cd_watched),
            modifier = Modifier.size(iconSize)
        )
    }
}
