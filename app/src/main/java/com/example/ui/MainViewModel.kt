package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.NothingIslandApp
import com.example.data.AppRule
import com.example.data.InstalledAppInfo
import com.example.data.IslandConfig
import com.example.data.IslandEventType
import com.example.data.IslandRuntimeState
import com.example.data.IslandStateHub
import com.example.data.PermissionStatus
import com.example.service.IslandOverlayService
import com.example.util.PermissionChecker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as NothingIslandApp
    private val settingsRepo = app.container.settingsRepository
    private val appsRepo = app.container.installedAppsRepository

    val config: StateFlow<IslandConfig> = IslandStateHub.config
    val runtime: StateFlow<IslandRuntimeState> = IslandStateHub.runtime

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _appsLoading = MutableStateFlow(false)
    val appsLoading: StateFlow<Boolean> = _appsLoading.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepo.configFlow.collect { cfg ->
                IslandStateHub.setConfig(cfg)
            }
        }
        refreshPermissions()
        loadInstalledApps()
    }

    fun refreshPermissions() {
        val status: PermissionStatus = PermissionChecker.checkAll(getApplication())
        IslandStateHub.updateRuntime { it.copy(permissions = status) }
        if (status.overlayGranted && config.value.overlayEnabled && !runtime.value.overlayRunning) {
            IslandOverlayService.start(getApplication())
        }
    }

    fun loadInstalledApps(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _appsLoading.value = true
            _installedApps.value = appsRepo.loadLaunchableApps(forceRefresh)
            _appsLoading.value = false
        }
    }

    fun updateConfig(transform: (IslandConfig) -> IslandConfig) {
        val optimistic = transform(IslandStateHub.config.value)
        IslandStateHub.setConfig(optimistic)
        viewModelScope.launch {
            settingsRepo.update(transform)
        }
    }

    fun setOverlayEnabled(enabled: Boolean) {
        updateConfig { it.copy(overlayEnabled = enabled) }
        val ctx = getApplication<Application>()
        if (enabled && PermissionChecker.checkAll(ctx).overlayGranted) {
            IslandOverlayService.start(ctx)
        } else if (!enabled) {
            IslandOverlayService.stop(ctx)
        }
    }

    fun testEdgeLight(customColorArgb: Long? = null) {
        val cfg = config.value
        val color = customColorArgb ?: when (cfg.edgeLightMode) {
            com.example.data.EdgeLightMode.GRADIENT -> cfg.gradientStartArgb
            else -> cfg.solidColorArgb
        }
        IslandStateHub.triggerEdgeLight(appColorArgb = color)
    }

    fun resetNothingPhone3aCalibration() {
        updateConfig {
            it.copy(
                offsetX = 0f,
                offsetY = 0f,
                collapsedWidth = 104f,
                collapsedHeight = 32f,
                cornerRadius = 24f,
                expandedWidth = 360f,
                expandedHeight = 168f
            )
        }
    }

    fun toggleAppEnabled(packageName: String, enabled: Boolean) {
        updateConfig { cfg ->
            val current = cfg.appRules[packageName] ?: AppRule(packageName = packageName, enabled = cfg.allowAllByDefault)
            val updatedMap = cfg.appRules.toMutableMap().apply {
                put(packageName, current.copy(enabled = enabled))
            }
            cfg.copy(appRules = updatedMap)
        }
    }

    fun setAppCustomColor(packageName: String, colorArgb: Long?) {
        updateConfig { cfg ->
            val current = cfg.appRules[packageName] ?: AppRule(packageName = packageName, enabled = cfg.allowAllByDefault)
            val updatedMap = cfg.appRules.toMutableMap().apply {
                put(packageName, current.copy(customColorArgb = colorArgb))
            }
            cfg.copy(appRules = updatedMap)
        }
    }

    fun toggleQuickLaunchApp(packageName: String) {
        updateConfig { cfg ->
            val list = cfg.quickLaunchPackages.toMutableList()
            if (list.contains(packageName)) {
                list.remove(packageName)
            } else if (list.size < 4) {
                list.add(packageName)
            } else {
                list.removeAt(0)
                list.add(packageName)
            }
            cfg.copy(quickLaunchPackages = list)
        }
    }

    fun previewEventOnPill(event: IslandEventType) {
        if (event == IslandEventType.IDLE) {
            IslandStateHub.updateRuntime { it.copy(activeEvent = IslandEventType.IDLE, isExpanded = false) }
        } else {
            IslandStateHub.updateRuntime { it.copy(activeEvent = event, isExpanded = true) }
        }
    }
}
