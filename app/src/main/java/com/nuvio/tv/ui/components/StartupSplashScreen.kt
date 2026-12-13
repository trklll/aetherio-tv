package com.nuvio.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nuvio.tv.R

@Composable
fun StartupSplashScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF1B1B1B))
            .drawWithCache {
                val background = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to Color(0xFF222222),
                        0.58f to Color(0xFF1B1B1B),
                        1f to Color(0xFF151515)
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.42f),
                    radius = size.height * 0.9f
                )
                val glow = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.055f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.46f),
                    radius = size.height * 0.42f
                )
                onDrawBehind {
                    drawRect(brush = background)
                    drawRect(brush = glow)
                }
            }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val logoWidth = minOf(maxWidth * 0.42f, 560.dp, maxHeight * 0.52f)
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                BrandWordmark(
                    modifier = Modifier.size(width = logoWidth, height = logoWidth * 0.75f),
                    contentDescription = "Aetherio TV",
                    drawableOverride = R.drawable.aetherio_tv_big_picture_wordmark
                )
                Spacer(modifier = Modifier.height(20.dp))
                LoadingIndicator(
                    modifier = Modifier.size(28.dp),
                    color = Color.White
                )
            }
        }
    }
}
