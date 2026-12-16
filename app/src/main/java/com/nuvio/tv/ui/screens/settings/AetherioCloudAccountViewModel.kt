package com.nuvio.tv.ui.screens.settings

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.core.qr.QrCodeGenerator
import com.nuvio.tv.core.sync.AetherioCloudPairingStart
import com.nuvio.tv.core.sync.AetherioCloudSetupStore
import com.nuvio.tv.core.sync.AetherioCloudSyncService
import com.nuvio.tv.core.sync.AetherioCloudSyncStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal data class AetherioCloudAccountUiState(
    val status: AetherioCloudSyncStatus = AetherioCloudSyncStatus(connected = false, syncing = false),
    val pairing: AetherioCloudPairingStart? = null,
    val qrCode: Bitmap? = null,
    val isStartingPairing: Boolean = false,
    val isWaitingForApproval: Boolean = false,
    val pairingResult: String? = null,
    val error: String? = null
)

@HiltViewModel
internal class AetherioCloudAccountViewModel @Inject constructor(
    private val syncService: AetherioCloudSyncService,
    private val setupStore: AetherioCloudSetupStore
) : ViewModel() {
    private val _uiState = MutableStateFlow(AetherioCloudAccountUiState())
    val uiState = _uiState.asStateFlow()

    private var pairingJob: Job? = null
    @Volatile
    private var activeDeviceCode: String? = null

    init {
        refreshStatus()
        if (_uiState.value.status.connected) {
            viewModelScope.launch {
                runCatching { setupStore.markAccountLinked() }
                    .onFailure { error ->
                        _uiState.update {
                            it.copy(error = error.message ?: "No se pudo guardar la cuenta Aetherio.")
                        }
                    }
            }
        }
    }

    fun refreshStatus() {
        runCatching { syncService.status() }
            .onSuccess { status -> _uiState.update { it.copy(status = status) } }
            .onFailure { error ->
                _uiState.update {
                    it.copy(error = error.message ?: "No se pudo leer el estado de la cuenta Aetherio.")
                }
            }
    }

    fun chooseLocalMode() {
        viewModelScope.launch {
            runCatching { setupStore.chooseLocal() }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(error = error.message ?: "No se pudo guardar el modo local.")
                    }
                }
        }
    }

    fun continueWithConnectedAccount() {
        viewModelScope.launch {
            runCatching { setupStore.markAccountLinked() }
                .onSuccess { _uiState.update { it.copy(error = null) } }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(error = error.message ?: "No se pudo guardar la cuenta Aetherio.")
                    }
                }
        }
    }

    fun startPairing() {
        if (pairingJob?.isActive == true) return
        _uiState.update {
            it.copy(
                pairing = null,
                qrCode = null,
                pairingResult = null,
                isStartingPairing = true,
                isWaitingForApproval = false,
                error = null
            )
        }
        pairingJob = viewModelScope.launch {
            var startedDeviceCode: String? = null
            try {
                val pairing = syncService.startPairing()
                startedDeviceCode = pairing.deviceCode
                activeDeviceCode = pairing.deviceCode
                val bitmap = withContext(Dispatchers.Default) {
                    QrCodeGenerator.generate(pairing.verificationUri, size = 480)
                }
                _uiState.update {
                    it.copy(
                        pairing = pairing,
                        qrCode = bitmap,
                        isStartingPairing = false,
                        isWaitingForApproval = true,
                        pairingResult = "pending",
                        error = null
                    )
                }

                val result = syncService.awaitPairing(pairing) { poll ->
                    _uiState.update {
                        it.copy(
                            pairingResult = poll.status,
                            status = syncService.status()
                        )
                    }
                }
                if (result.status == "approved") {
                    setupStore.markAccountLinked()
                    _uiState.update {
                        it.copy(
                            status = syncService.status(),
                            pairing = null,
                            qrCode = null,
                            isStartingPairing = false,
                            isWaitingForApproval = false,
                            pairingResult = "approved",
                            error = null
                        )
                    }
                } else {
                    val resultError = when (result.status) {
                        "expired" -> "El código venció. Genera un nuevo QR para intentarlo otra vez."
                        "denied", "revoked", "cancelled" -> "La solicitud fue cancelada. Puedes generar otro QR."
                        else -> "No se pudo completar la vinculación. Genera un nuevo QR para volver a intentarlo."
                    }
                    _uiState.update {
                        it.copy(
                            isStartingPairing = false,
                            isWaitingForApproval = false,
                            pairingResult = result.status,
                            error = resultError
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isStartingPairing = false,
                        isWaitingForApproval = false,
                        error = error.message ?: "No se pudo iniciar la vinculación con Aetherio."
                    )
                }
            } finally {
                if (activeDeviceCode == startedDeviceCode) activeDeviceCode = null
            }
        }
    }

    fun cancelPairing() {
        val deviceCode = activeDeviceCode
        activeDeviceCode = null
        pairingJob?.cancel()
        pairingJob = null
        if (deviceCode != null) {
            viewModelScope.launch {
                runCatching { syncService.cancelPairing(deviceCode) }
            }
        }
        _uiState.update {
            it.copy(
                pairing = null,
                qrCode = null,
                isStartingPairing = false,
                isWaitingForApproval = false,
                pairingResult = null,
                error = null
            )
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _uiState.update { it.copy(status = it.status.copy(syncing = true), error = null) }
            try {
                syncService.syncNow()
                _uiState.update { it.copy(status = syncService.status(), error = null) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        status = syncService.status(),
                        error = error.message ?: "No se pudo sincronizar la cuenta Aetherio."
                    )
                }
            }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            _uiState.update { it.copy(error = null) }
            try {
                syncService.disconnect()
                _uiState.update {
                    it.copy(
                        status = syncService.status(),
                        pairing = null,
                        qrCode = null,
                        pairingResult = null
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        status = syncService.status(),
                        error = error.message ?: "No se pudo cerrar la sesión de Aetherio."
                    )
                }
            }
        }
    }
}
