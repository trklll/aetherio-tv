@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.hilt.navigation.compose.hiltViewModel
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.BrandWordmark
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames
import com.nuvio.tv.ui.theme.ThemeColors
import java.text.DateFormat
import java.util.Date

@Composable
internal fun AetherioCloudFirstRunScreen(
    viewModel: AetherioCloudAccountViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pairingActive = state.isStartingPairing || state.isWaitingForApproval

    BackHandler(enabled = true) {
        if (pairingActive || state.pairing != null) viewModel.cancelPairing()
    }
    DisposableEffect(viewModel) {
        onDispose { viewModel.cancelPairing() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF222222), Color(0xFF1B1B1B), Color(0xFF151515)),
                    radius = 1500f
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(0.84f).widthIn(max = 1560.dp),
            horizontalArrangement = Arrangement.spacedBy(74.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(26.dp)
            ) {
                BrandWordmark(
                    modifier = Modifier.size(width = 340.dp, height = 108.dp),
                    contentDescription = "Aetherio TV",
                    drawableOverride = R.drawable.aetherio_tv_big_picture_wordmark
                )
                Text(
                    text = stringResource(R.string.aetherio_cloud_onboarding_title),
                    color = Color.White,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.aetherio_cloud_onboarding_summary),
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.titleMedium.copy(lineHeight = 28.sp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(0.82f)
                    .background(ThemeColors.White.panel, RoundedCornerShape(28.dp))
                    .padding(horizontal = 36.dp, vertical = 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (state.status.connected) {
                    ConnectedAccountMessage()
                    state.error?.let { error ->
                        Text(
                            text = error,
                            color = Color(0xFFFFA4A4),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    }
                    Button(
                        onClick = viewModel::continueWithConnectedAccount,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.colors(
                            containerColor = ThemeColors.White.secondary,
                            focusedContainerColor = Color.White,
                            contentColor = ThemeColors.White.onSecondary,
                            focusedContentColor = ThemeColors.White.onSecondary
                        ),
                        shape = ButtonDefaults.shape(CircleShape)
                    ) {
                        Text(
                            text = stringResource(R.string.aetherio_cloud_continue_connected),
                            modifier = Modifier.padding(vertical = 8.dp),
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else if (pairingActive || state.pairing != null) {
                    PairingCard(
                        state = state,
                        onCancel = viewModel::cancelPairing,
                        onRetry = viewModel::startPairing
                    )
                } else {
                    Button(
                        onClick = viewModel::startPairing,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.colors(
                            containerColor = ThemeColors.White.secondary,
                            focusedContainerColor = Color.White,
                            contentColor = ThemeColors.White.onSecondary,
                            focusedContentColor = ThemeColors.White.onSecondary
                        ),
                        shape = ButtonDefaults.shape(CircleShape)
                    ) {
                        Text(
                            text = stringResource(R.string.aetherio_cloud_connect_short),
                            modifier = Modifier.padding(vertical = 8.dp),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = viewModel::chooseLocalMode,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.colors(
                            containerColor = ThemeColors.White.surfaceVariant,
                            focusedContainerColor = Color(0xFF444446),
                            contentColor = Color.White,
                            focusedContentColor = Color.White
                        ),
                        shape = ButtonDefaults.shape(CircleShape)
                    ) {
                        Text(
                            text = stringResource(R.string.aetherio_cloud_continue_local),
                            modifier = Modifier.padding(vertical = 8.dp),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (!pairingActive && state.pairing == null && !state.status.connected) {
                    state.error?.let { error ->
                        Text(
                            text = error,
                            color = Color(0xFFFFA4A4),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AetherioCloudAccountSettingsContent(
    rowFocus: (String) -> FocusRequester,
    viewModel: AetherioCloudAccountViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDisconnect by remember { mutableStateOf(false) }
    val pairingActive = state.isStartingPairing || state.isWaitingForApproval

    LaunchedEffect(Unit) { viewModel.refreshStatus() }
    BackHandler(enabled = pairingActive || state.pairing != null) { viewModel.cancelPairing() }
    DisposableEffect(viewModel) {
        onDispose { viewModel.cancelPairing() }
    }

    if (state.status.connected) {
        Text(
            text = stringResource(R.string.aetherio_cloud_connected),
            color = Color(0xFF9CE4B0),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = stringResource(R.string.aetherio_cloud_connected_description),
            color = Color(0xFFACB6C3),
            style = MaterialTheme.typography.bodySmall
        )
        state.status.lastSyncedAt?.let { timestamp ->
            val formatted = remember(timestamp) {
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(timestamp))
            }
            Text(
                text = stringResource(R.string.aetherio_cloud_last_synced, formatted),
                color = Color(0xFF8F9BAA),
                style = MaterialTheme.typography.bodySmall
            )
        }
        PcPillRow(
            title = stringResource(
                if (state.status.syncing) R.string.aetherio_cloud_syncing else R.string.aetherio_cloud_sync_now
            ),
            description = stringResource(R.string.aetherio_cloud_sync_description),
            modifier = Modifier.focusRequester(rowFocus("aetherio_sync")),
            enabled = !state.status.syncing,
            onClick = viewModel::syncNow
        )
        PcPillRow(
            title = stringResource(R.string.aetherio_cloud_disconnect),
            description = stringResource(R.string.aetherio_cloud_disconnect_description),
            modifier = Modifier.focusRequester(rowFocus("aetherio_disconnect")),
            onClick = { confirmDisconnect = true }
        )
    } else if (pairingActive || state.pairing != null) {
        PairingCard(
            state = state,
            onCancel = viewModel::cancelPairing,
            onRetry = viewModel::startPairing,
            compact = true
        )
    } else {
        Text(
            text = stringResource(R.string.aetherio_cloud_not_connected),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = stringResource(R.string.aetherio_cloud_onboarding_description),
            color = Color(0xFFACB6C3),
            style = MaterialTheme.typography.bodySmall
        )
        PcPillRow(
            title = stringResource(R.string.aetherio_cloud_connect),
            description = stringResource(R.string.aetherio_cloud_connect_description),
            modifier = Modifier.focusRequester(rowFocus("aetherio_connect")),
            enabled = !state.isStartingPairing,
            onClick = viewModel::startPairing
        )
    }

    if (!pairingActive && state.pairing == null) {
        state.error?.let { error ->
            Text(
                text = error,
                color = Color(0xFFFFA4A4),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    if (confirmDisconnect) {
        val cancelFocus = remember { FocusRequester() }
        val confirmFocus = remember { FocusRequester() }
        NuvioDialog(
            title = stringResource(R.string.aetherio_cloud_disconnect_confirm_title),
            subtitle = stringResource(R.string.aetherio_cloud_disconnect_confirm_description),
            onDismiss = { confirmDisconnect = false }
        ) {
            PcPillRow(
                title = stringResource(R.string.action_cancel),
                description = null,
                modifier = Modifier.focusRequester(cancelFocus),
                chevron = false,
                onClick = { confirmDisconnect = false }
            )
            PcPillRow(
                title = stringResource(R.string.aetherio_cloud_disconnect),
                description = null,
                modifier = Modifier.focusRequester(confirmFocus),
                chevron = false,
                onClick = {
                    confirmDisconnect = false
                    viewModel.disconnect()
                }
            )
            LaunchedEffect(Unit) { cancelFocus.requestFocusAfterFrames() }
        }
    }
}

@Composable
private fun PairingCard(
    state: AetherioCloudAccountUiState,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    compact: Boolean = false
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
    ) {
        Text(
            text = stringResource(R.string.aetherio_cloud_pairing_title),
            color = Color.White,
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.aetherio_cloud_pairing_description),
            color = Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
        state.qrCode?.let { bitmap ->
            Image(
                bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                contentDescription = stringResource(R.string.cd_qr_login),
                modifier = Modifier.size(if (compact) 150.dp else 210.dp)
            )
        } ?: Text(
            text = stringResource(R.string.aetherio_cloud_pairing_preparing),
            color = Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.bodyMedium
        )
        state.pairing?.userCode?.let { code ->
            Text(
                text = code,
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 5.sp),
                fontWeight = FontWeight.ExtraBold
            )
        }
        Text(
            text = stringResource(
                when {
                    state.isWaitingForApproval -> R.string.aetherio_cloud_pairing_waiting
                    state.pairingResult == "expired" -> R.string.aetherio_cloud_pairing_expired
                    state.pairingResult == "denied" || state.pairingResult == "revoked" ||
                        state.pairingResult == "cancelled" ->
                        R.string.aetherio_cloud_pairing_cancelled
                    else -> R.string.aetherio_cloud_pairing_instruction
                }
            ),
            color = Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
        state.error?.let { error ->
            Text(
                text = error,
                color = Color(0xFFFFA4A4),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
        }
        if (state.isWaitingForApproval || state.isStartingPairing) {
            Button(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.colors(
                    containerColor = ThemeColors.White.surfaceVariant,
                    focusedContainerColor = Color(0xFF444446),
                    contentColor = Color.White,
                    focusedContentColor = Color.White
                ),
                shape = ButtonDefaults.shape(CircleShape)
            ) {
                Text(stringResource(R.string.aetherio_cloud_cancel), modifier = Modifier.padding(vertical = 5.dp))
            }
        } else {
            Button(
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.colors(
                    containerColor = ThemeColors.White.secondary,
                    focusedContainerColor = Color.White,
                    contentColor = ThemeColors.White.onSecondary,
                    focusedContentColor = ThemeColors.White.onSecondary
                ),
                shape = ButtonDefaults.shape(CircleShape)
            ) {
                Text(
                    stringResource(R.string.aetherio_cloud_pairing_retry),
                    modifier = Modifier.padding(vertical = 5.dp),
                    fontWeight = FontWeight.Bold
                )
            }
            Button(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.colors(
                    containerColor = ThemeColors.White.surfaceVariant,
                    focusedContainerColor = Color(0xFF444446),
                    contentColor = Color.White,
                    focusedContentColor = Color.White
                ),
                shape = ButtonDefaults.shape(CircleShape)
            ) {
                Text(stringResource(R.string.aetherio_cloud_cancel), modifier = Modifier.padding(vertical = 5.dp))
            }
        }
    }
}

@Composable
private fun ConnectedAccountMessage() {
    Text(
        text = stringResource(R.string.aetherio_cloud_connected),
        color = Color(0xFF9CE4B0),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
    )
    Text(
        text = stringResource(R.string.aetherio_cloud_connected_description),
        color = Color(0xFFACB6C3),
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center
    )
}
