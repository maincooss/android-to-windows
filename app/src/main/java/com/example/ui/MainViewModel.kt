package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActionType
import com.example.data.AppDatabase
import com.example.data.ConnectionStatus
import com.example.data.CustomButtonEntity
import com.example.data.CustomPageEntity
import com.example.data.DiscoveredHost
import com.example.data.HostEntity
import com.example.data.LanPadRepository
import com.example.data.PagePreset
import com.example.data.ProtocolMode
import com.example.data.RemoteCommand
import com.example.data.RemoteSettings
import com.example.data.SettingsStore
import com.example.data.ShortcutTemplate
import com.example.network.LanTransport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

sealed class AppDestination {
    data object Quick : AppDestination()
    data object Trackpad : AppDestination()
    data object Deck : AppDestination() // Built-in 自定义 page (pageId = 0L)
    data class CustomPage(val pageId: Long) : AppDestination()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val repository = LanPadRepository(database)
    private val settingsStore = SettingsStore(application)
    private val transport = LanTransport(application)

    val settings: StateFlow<RemoteSettings> = settingsStore.settings
    val connectionStatus: StateFlow<ConnectionStatus> = transport.status
    val rttMs: StateFlow<Float?> = transport.rttMs
    val txPulse: StateFlow<Long> = transport.txPulse

    val hosts: StateFlow<List<HostEntity>> = repository.hosts
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val customPages: StateFlow<List<CustomPageEntity>> = repository.pages
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val customButtons: StateFlow<List<CustomButtonEntity>> = repository.buttons
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeHost: StateFlow<HostEntity?> = combine(hosts, settings) { list, cfg ->
        list.firstOrNull { it.id == cfg.activeHostId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _destination = MutableStateFlow<AppDestination>(AppDestination.Quick)
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()

    private val _showPageManager = MutableStateFlow(false)
    val showPageManager: StateFlow<Boolean> = _showPageManager.asStateFlow()

    private val _showConnectionScreen = MutableStateFlow(false)
    val showConnectionScreen: StateFlow<Boolean> = _showConnectionScreen.asStateFlow()

    private val _showScriptScreen = MutableStateFlow(false)
    val showScriptScreen: StateFlow<Boolean> = _showScriptScreen.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _discoveredHosts = MutableStateFlow<List<DiscoveredHost>>(emptyList())
    val discoveredHosts: StateFlow<List<DiscoveredHost>> = _discoveredHosts.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isTrackpadFullscreen = MutableStateFlow(false)
    val isTrackpadFullscreen: StateFlow<Boolean> = _isTrackpadFullscreen.asStateFlow()

    init {
        viewModelScope.launch {
            combine(activeHost, settings) { host, cfg -> host to cfg.protocolMode }
                .collect { (host, mode) ->
                    transport.configure(host, mode)
                }
        }
    }

    fun selectDestination(dest: AppDestination) {
        _destination.value = dest
        if (dest != AppDestination.Trackpad) {
            _isTrackpadFullscreen.value = false
        }
    }

    fun openPageManager() {
        _showPageManager.value = true
    }

    fun closePageManager() {
        _showPageManager.value = false
    }

    fun setTrackpadFullscreen(enabled: Boolean) {
        _isTrackpadFullscreen.value = enabled
    }

    fun openConnection() {
        _showConnectionScreen.value = true
    }

    fun closeConnection() {
        _showScriptScreen.value = false
        _showConnectionScreen.value = false
    }

    fun openScriptViewer() {
        _showScriptScreen.value = true
    }

    fun closeScriptViewer() {
        _showScriptScreen.value = false
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun sendCommand(command: RemoteCommand) {
        if (activeHost.value == null) {
            if (!command.isContinuous) {
                _toastMessage.value = "请先在右上角添加或扫描电脑主机"
            }
            return
        }
        transport.send(command)
    }

    fun executeCustomButton(button: CustomButtonEntity) {
        val cmd = when (button.parsedActionType()) {
            ActionType.HOTKEY -> RemoteCommand.Hotkey(button.payload)
            ActionType.TEXT -> RemoteCommand.TextInput(button.payload, pressEnter = false)
            ActionType.COMMAND -> RemoteCommand.Command(button.payload)
            ActionType.MACRO -> RemoteCommand.Macro(button.payload)
        }
        sendCommand(cmd)
    }

    fun sendWol(targetHost: HostEntity? = activeHost.value) {
        val host = targetHost
        if (host == null || host.macAddress.isBlank()) {
            _toastMessage.value = "请先在主机设置中填写目标电脑的 MAC 地址"
            return
        }
        viewModelScope.launch {
            val ok = transport.sendWakeOnLan(host.macAddress, host.ipAddress)
            _toastMessage.value = if (ok) {
                "已向 ${host.name} 发送 WOL 唤醒魔术包"
            } else {
                "MAC 地址格式无效，请检查（例：AA:BB:CC:DD:EE:FF）"
            }
        }
    }

    fun cycleProtocol() {
        val modes = ProtocolMode.entries
        val next = modes[(settings.value.protocolMode.ordinal + 1) % modes.size]
        setProtocol(next)
    }

    fun setProtocol(mode: ProtocolMode) {
        settingsStore.update { it.copy(protocolMode = mode) }
        _toastMessage.value = "已切换为 ${mode.label}"
    }

    fun pingNow() {
        if (activeHost.value == null) {
            _toastMessage.value = "请先连接一台电脑主机"
            return
        }
        transport.reconnectNow()
    }

    fun updateSettings(transform: (RemoteSettings) -> RemoteSettings) {
        settingsStore.update(transform)
    }

    fun selectHost(hostId: Long) {
        settingsStore.update { it.copy(activeHostId = hostId) }
        viewModelScope.launch { repository.touchHost(hostId) }
    }

    fun saveHost(host: HostEntity) {
        viewModelScope.launch {
            val id = if (host.id == 0L) {
                repository.saveHost(host.copy(lastConnectedAt = System.currentTimeMillis()))
            } else {
                repository.updateHost(host)
                host.id
            }
            settingsStore.update { it.copy(activeHostId = id) }
            _toastMessage.value = "已保存主机 ${host.name}"
        }
    }

    fun deleteHost(host: HostEntity) {
        viewModelScope.launch {
            repository.deleteHost(host)
            if (settings.value.activeHostId == host.id) {
                val next = hosts.value.firstOrNull { it.id != host.id }?.id ?: 0L
                settingsStore.update { it.copy(activeHostId = next) }
            }
            _toastMessage.value = "已删除 ${host.name}"
        }
    }

    fun addDiscoveredHost(discovered: DiscoveredHost) {
        val existing = hosts.value.firstOrNull { it.ipAddress == discovered.ipAddress }
        val entity = HostEntity(
            id = existing?.id ?: 0L,
            name = discovered.name,
            ipAddress = discovered.ipAddress,
            tcpPort = discovered.tcpPort,
            udpPort = discovered.udpPort,
            macAddress = discovered.macAddress.ifBlank { existing?.macAddress ?: "" },
            lastConnectedAt = System.currentTimeMillis()
        )
        saveHost(entity)
    }

    fun scanLan() {
        if (_isScanning.value) return
        _isScanning.value = true
        viewModelScope.launch {
            try {
                val results = transport.discoverHosts()
                _discoveredHosts.value = results
                if (results.isEmpty()) {
                    _toastMessage.value = "未发现运行中的 LanPad 电脑端，请确认同一局域网并放行端口 45680"
                } else {
                    _toastMessage.value = "发现 ${results.size} 台局域网电脑"
                }
            } finally {
                _isScanning.value = false
            }
        }
    }

    // ---- Dynamic Custom Pages CRUD ----
    fun createOrUpdatePage(page: CustomPageEntity, jumpToPage: Boolean = true) {
        viewModelScope.launch {
            if (page.id == 0L) {
                val nextOrder = (customPages.value.maxOfOrNull { it.sortOrder } ?: -1) + 1
                val newId = repository.savePage(page.copy(sortOrder = nextOrder))
                _toastMessage.value = "已新增页面「${page.title}」"
                if (jumpToPage) {
                    _destination.value = AppDestination.CustomPage(newId)
                }
                _showPageManager.value = false
            } else {
                repository.updatePage(page)
                _toastMessage.value = "已更新页面「${page.title}」"
            }
        }
    }

    fun createPageFromPreset(preset: PagePreset) {
        viewModelScope.launch {
            val nextOrder = (customPages.value.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val newPageId = repository.savePage(
                CustomPageEntity(
                    title = preset.title,
                    iconKey = preset.iconKey,
                    accentKey = preset.accentKey,
                    sortOrder = nextOrder
                )
            )
            val buttons = preset.buttons.mapIndexed { idx, tpl ->
                CustomButtonEntity(
                    pageId = newPageId,
                    label = tpl.label,
                    subtitle = tpl.subtitle,
                    groupName = tpl.groupName,
                    actionType = tpl.actionType.name,
                    payload = tpl.payload,
                    iconKey = tpl.iconKey,
                    accentKey = tpl.accentKey,
                    spanColumns = tpl.spanColumns,
                    sortOrder = idx
                )
            }
            repository.importButtons(buttons)
            _destination.value = AppDestination.CustomPage(newPageId)
            _showPageManager.value = false
            _toastMessage.value = "已创建「${preset.title}」页面（含 ${buttons.size} 个快捷键）"
        }
    }

    fun deletePage(page: CustomPageEntity) {
        viewModelScope.launch {
            repository.deletePageWithButtons(page)
            val cur = _destination.value
            if (cur is AppDestination.CustomPage && cur.pageId == page.id) {
                _destination.value = AppDestination.Deck
            }
            _toastMessage.value = "已删除页面「${page.title}」"
        }
    }

    // ---- Custom Buttons CRUD ----
    fun saveButton(button: CustomButtonEntity) {
        viewModelScope.launch {
            if (button.id == 0L) {
                val nextOrder = (customButtons.value.maxOfOrNull { it.sortOrder } ?: -1) + 1
                repository.saveButton(button.copy(sortOrder = nextOrder))
                _toastMessage.value = "已添加「${button.label}」"
            } else {
                repository.updateButton(button)
                _toastMessage.value = "已更新「${button.label}」"
            }
        }
    }

    fun deleteButton(button: CustomButtonEntity) {
        viewModelScope.launch {
            repository.deleteButton(button)
            _toastMessage.value = "已删除「${button.label}」"
        }
    }

    fun addButtonFromTemplate(template: ShortcutTemplate, pageId: Long, groupOverride: String? = null) {
        val targetGroup = groupOverride?.takeIf { it.isNotBlank() && it != "全部" } ?: template.groupName
        saveButton(
            CustomButtonEntity(
                pageId = pageId,
                label = template.label,
                subtitle = template.subtitle,
                groupName = targetGroup,
                actionType = template.actionType.name,
                payload = template.payload,
                iconKey = template.iconKey,
                accentKey = template.accentKey,
                spanColumns = template.spanColumns
            )
        )
    }

    fun reorderButtons(orderedIds: List<Long>) {
        viewModelScope.launch {
            repository.reorderButtons(orderedIds)
        }
    }

    fun exportButtonsJson(pageId: Long): String {
        val arr = JSONArray()
        customButtons.value.filter { it.pageId == pageId }.forEach { btn ->
            val obj = JSONObject()
                .put("label", btn.label)
                .put("subtitle", btn.subtitle)
                .put("groupName", btn.groupName)
                .put("actionType", btn.actionType)
                .put("payload", btn.payload)
                .put("iconKey", btn.iconKey)
                .put("accentKey", btn.accentKey)
                .put("spanColumns", btn.spanColumns)
                .put("sortOrder", btn.sortOrder)
                .put("requireConfirm", btn.requireConfirm)
            arr.put(obj)
        }
        return arr.toString(2)
    }

    fun importButtonsJson(raw: String, pageId: Long): Int {
        return try {
            val arr = JSONArray(raw.trim())
            val startOrder = (customButtons.value.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val label = obj.optString("label").trim()
                    val payload = obj.optString("payload").trim()
                    if (label.isNotEmpty() && payload.isNotEmpty()) {
                        add(
                            CustomButtonEntity(
                                pageId = pageId,
                                label = label,
                                subtitle = obj.optString("subtitle", payload),
                                groupName = obj.optString("groupName", "自定义").ifBlank { "自定义" },
                                actionType = obj.optString("actionType", ActionType.HOTKEY.name),
                                payload = payload,
                                iconKey = obj.optString("iconKey", "keyboard"),
                                accentKey = obj.optString("accentKey", "cyan"),
                                spanColumns = obj.optInt("spanColumns", 1).coerceIn(1, 2),
                                sortOrder = startOrder + i,
                                requireConfirm = obj.optBoolean("requireConfirm", false)
                            )
                        )
                    }
                }
            }
            if (list.isNotEmpty()) {
                viewModelScope.launch {
                    repository.importButtons(list)
                    _toastMessage.value = "成功导入 ${list.size} 个快捷键按钮"
                }
            }
            list.size
        } catch (_: Exception) {
            _toastMessage.value = "JSON 格式无效，请检查导入内容"
            0
        }
    }

    override fun onCleared() {
        super.onCleared()
        transport.release()
    }
}
