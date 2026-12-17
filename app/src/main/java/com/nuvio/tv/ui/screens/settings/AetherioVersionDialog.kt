@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames

@Composable
internal fun AetherioVersionDialog(onDismiss: () -> Unit) {
    val doneFocusRequester = remember { FocusRequester() }

    NuvioDialog(
        onDismiss = onDismiss,
        title = "",
        width = 560.dp,
        usePlatformDefaultWidth = false,
        containerBrush = Brush.linearGradient(
            colors = listOf(Color(0xF23D332B), Color(0xF2292522))
        ),
        containerBorderColor = Color.White.copy(alpha = 0.12f),
        containerBorderWidth = 1.dp,
        containerCornerRadius = 28.dp,
        contentPadding = 16.dp,
        contentSpacing = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(176.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(R.drawable.app_logo_mark),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.size(176.dp),
                contentScale = ContentScale.Fit
            )
            Spacer(Modifier.width(18.dp))
            Text(
                text = BuildConfig.VERSION_NAME,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 1
            )
        }

        Text(
            text = stringResource(R.string.aetherio_creator_credit),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.76f),
            textAlign = TextAlign.Center
        )

        Button(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().height(56.dp).focusRequester(doneFocusRequester),
            colors = ButtonDefaults.colors(
                containerColor = Color(0xFF0878F9),
                contentColor = Color.White,
                focusedContainerColor = Color(0xFF0878F9),
                focusedContentColor = Color.White,
                pressedContainerColor = Color(0xFF006BE8),
                pressedContentColor = Color.White
            ),
            shape = ButtonDefaults.shape(RoundedCornerShape(32.dp))
        ) {
            Text(
                text = stringResource(R.string.aetherio_version_done),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        LaunchedEffect(Unit) { doneFocusRequester.requestFocusAfterFrames() }
    }
}
