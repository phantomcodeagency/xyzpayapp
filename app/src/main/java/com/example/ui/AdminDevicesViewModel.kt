package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ConnectedDeviceEntity
import com.example.data.local.DeviceRegistryRepository
import com.example.data.local.DeviceRevokedException
import com.example.data.local.ForwardedMessageRepository
import com.example.data.preferences.RelayPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class DeviceFilter(val label: String) {
    ALL("All"),
    ONLINE("Online"),
    OFFLINE("Offline"),
}

class AdminDevicesViewModel(
    private val deviceRegistry: DeviceRegistryRepository,
    private val preferencesRepository: RelayPreferencesRepository,
    private val messageRepository: ForwardedMessageRepository,
    val currentDeviceId: String,
    private val deviceNameProvider: () -> String,
    private val batteryProvider: () -> Int,
    private val networkProvider: () -> String,
) : ViewModel() {

    val devicesState: StateFlow<UiState<List<ConnectedDeviceEntity>>> =
        deviceRegistry.observeDevices()
            .map<List<ConnectedDeviceEntity>, UiState<List<ConnectedDeviceEntity>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing local connected devices", error)
                emit(UiState.Error(error.message ?: "Failed to load devices."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = UiState.Loading,
            )

    private val _selectedFilter = MutableStateFlow(DeviceFilter.ALL)
    val selectedFilter: StateFlow<DeviceFilter> = _selectedFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    init {
        sendHeartbeatNow(silent = true)
    }

    fun selectFilter(filter: DeviceFilter) {
        _selectedFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun sendHeartbeatNow(silent: Boolean = false) {
        viewModelScope.launch {
            _isSyncing.value = true
            val config = preferencesRepository.getCurrentConfig()
            if (config.isDeviceRevoked) {
                _isSyncing.value = false
                if (!silent) {
                    _actionMessage.value = "This device was removed by Admin and cannot report status."
                }
                return@launch
            }
            val count = runCatching { messageRepository.forwardedCount.first() }.getOrDefault(0)
            val result = deviceRegistry.upsertDeviceHeartbeat(
                deviceId = currentDeviceId,
                deviceName = deviceNameProvider(),
                simNumber = config.fullSimNumber,
                simLabel = config.simLabel,
                relayState = if (config.isRelayActive) "ACTIVE" else "STANDBY",
                onlineStatus = "ONLINE",
                forwardedCount = count.toLong(),
                networkType = networkProvider(),
                batteryLevel = batteryProvider(),
            )
            _isSyncing.value = false
            if (result.exceptionOrNull() is DeviceRevokedException) {
                preferencesRepository.updateConfig {
                    it.copy(isRelayActive = false, activatedAtMillis = 0L, isDeviceRevoked = true)
                }
            }
            if (!silent) {
                _actionMessage.value = if (result.isSuccess) {
                    "Device status updated in Admin Panel."
                } else {
                    result.exceptionOrNull()?.message ?: "Failed to update device status."
                }
            }
        }
    }

    fun removeDevice(device: ConnectedDeviceEntity) {
        viewModelScope.launch {
            val result = deviceRegistry.removeDevice(device.id)
            if (result.isSuccess && device.id == currentDeviceId) {
                preferencesRepository.updateConfig {
                    it.copy(isRelayActive = false, activatedAtMillis = 0L, isDeviceRevoked = true)
                }
            }
            _actionMessage.value = if (result.isSuccess) {
                "Device removed and blocked from posting messages."
            } else {
                result.exceptionOrNull()?.message ?: "Failed to remove device."
            }
        }
    }

    private companion object {
        const val TAG = "AdminDevicesVM"
    }
}
