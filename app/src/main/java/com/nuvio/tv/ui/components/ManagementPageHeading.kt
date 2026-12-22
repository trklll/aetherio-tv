package com.nuvio.tv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.ui.theme.InterFamily

internal val ManagementPageBackground = Color(0xFF1C1C1E)
internal val ManagementCardBackground = Color(0xFF2C2C30)
internal val ManagementCardFocus = Color(0xFF4E4E54)

@OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)
@Composable
internal fun ManagementPageHeading(title: String, subtitle: String) {
    Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title, modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold),
            color = Color.White
        )
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.70f))
    }
}
