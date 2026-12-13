package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DiscoveredHost
import com.example.data.HostEntity
import com.example.data.ProtocolMode
import com.example.data.RemoteSettings
import com.example.data.ThemeMode
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalConsoleColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionSettingsScreen(
    hosts: List<HostEntity>,
    activeHost: HostEntity?,
    discoveredHosts: List<DiscoveredHost>,
    isScanning: Boolean,
    settings: RemoteSettings,
    onBack: () -> Unit,
    onScanLan: () -> Unit,
    onSelectHost: (Long) -> Unit,
    onAddDiscovered: (DiscoveredHost) -> Unit,
    onSaveHost: (HostEntity) -> Unit,
    onDeleteHost: (HostEntity) -> Unit,
    onSendWol: (HostEntity) -> Unit,
    onSetProtocol: (ProtocolMode) -> Unit,
    onUpdateSettings: ((RemoteSettings) -> RemoteSettings) -> Unit,
    onOpenScriptViewer: () -> Unit
) {
    BackHandler { onBack() }
    val console = LocalConsoleColors.current

    var editingHost by remember { mutableStateOf<HostEntity?>(null) }
    var showAddHostDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.conn_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("conn_back_btn")) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Hosts & Auto-Discovery
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = stringResource(R.string.conn_hosts),
                            icon = Icons.Rounded.Computer
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onScanLan,
                                enabled = !isScanning,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("btn_scan_lan")
                            ) {
                                if (isScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    stringResource(
                                        if (isScanning) R.string.conn_discovering
                                        else R.string.conn_discover
                                    )
                                )
                            }
                            OutlinedButton(
                                onClick = { showAddHostDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("btn_add_host")
                            ) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.conn_add_host))
                            }
                        }
                    }
                }

                // Discovered hosts (when scanned)
                if (discoveredHosts.isNotEmpty()) {
                    items(discoveredHosts, key = { "disc_${it.ipAddress}" }) { disc ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = console.onlineGreen.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, console.onlineGreen.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .clickable { onAddDiscovered(disc) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Radar,
                                    contentDescription = null,
                                    tint = console.onlineGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(disc.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${disc.ipAddress} · TCP ${disc.tcpPort} / UDP ${disc.udpPort}" +
                                            (disc.rttMs?.let { " · ${it}ms" } ?: ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "添加并连接",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = console.onlineGreen
                                )
                            }
                        }
                    }
                }

                // Saved hosts list
                if (hosts.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "暂未保存任何电脑。点击上方“扫描局域网”自动发现，或手动填写电脑 IP 添加。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(hosts, key = { "host_${it.id}" }) { host ->
                        val isActive = activeHost?.id == host.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                if (isActive) 1.4.dp else 1.dp,
                                if (isActive) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .clickable { onSelectHost(host.id) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                            else MaterialTheme.colorScheme.surfaceContainerHigh
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.Computer,
                                        contentDescription = null,
                                        tint = if (isActive) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        host.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${host.ipAddress} · T:${host.tcpPort} / U:${host.udpPort}" +
                                            if (host.macAddress.isNotBlank()) " · WOL" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (host.macAddress.isNotBlank()) {
                                    IconButton(
                                        onClick = { onSendWol(host) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.PowerSettingsNew,
                                            contentDescription = "唤醒开机",
                                            tint = console.onlineGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { editingHost = host },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "编辑主机",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Protocol Mode Selector
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = stringResource(R.string.conn_protocol_title),
                            icon = Icons.Rounded.Speed
                        )
                        val descriptions = mapOf(
                            ProtocolMode.UDP to stringResource(R.string.conn_protocol_udp_desc),
                            ProtocolMode.TCP to stringResource(R.string.conn_protocol_tcp_desc),
                            ProtocolMode.HYBRID to stringResource(R.string.conn_protocol_hybrid_desc)
                        )
                        val colors = mapOf(
                            ProtocolMode.UDP to console.udpCyan,
                            ProtocolMode.TCP to console.tcpAmber,
                            ProtocolMode.HYBRID to console.hybridIndigo
                        )
                        ProtocolMode.entries.forEach { mode ->
                            val selected = settings.protocolMode == mode
                            val accent = colors[mode] ?: MaterialTheme.colorScheme.primary
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) accent.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    if (selected) 1.4.dp else 1.dp,
                                    if (selected) accent else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSetProtocol(mode) }
                                    .testTag("protocol_option_${mode.name}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) accent else MaterialTheme.colorScheme.outlineVariant)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            mode.label,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            descriptions[mode] ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Windows Companion Server Script Card
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = stringResource(R.string.conn_server_title),
                            icon = Icons.Rounded.Code
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    stringResource(R.string.conn_server_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onOpenScriptViewer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("btn_open_script_viewer")
                                ) {
                                    Icon(Icons.Rounded.Code, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.conn_view_script))
                                }
                            }
                        }
                    }
                }

                // 4. Sensitivity & Preferences
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = stringResource(R.string.conn_tuning_title),
                            icon = Icons.Rounded.Tune
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TuningSlider(
                                    label = stringResource(R.string.conn_cursor_sens),
                                    value = settings.cursorSensitivity,
                                    range = 0.5f..4.0f,
                                    onChange = { v -> onUpdateSettings { it.copy(cursorSensitivity = v) } }
                                )
                                TuningSlider(
                                    label = stringResource(R.string.conn_scroll_sens),
                                    value = settings.scrollSensitivity,
                                    range = 0.4f..3.0f,
                                    onChange = { v -> onUpdateSettings { it.copy(scrollSensitivity = v) } }
                                )
                                TuningSlider(
                                    label = stringResource(R.string.conn_zoom_sens),
                                    value = settings.zoomSensitivity,
                                    range = 0.4f..2.5f,
                                    onChange = { v -> onUpdateSettings { it.copy(zoomSensitivity = v) } }
                                )
                                ToggleRow(
                                    label = stringResource(R.string.conn_acceleration),
                                    checked = settings.cursorAcceleration,
                                    onChange = { v -> onUpdateSettings { it.copy(cursorAcceleration = v) } }
                                )
                                ToggleRow(
                                    label = stringResource(R.string.conn_natural_scroll),
                                    checked = settings.naturalScroll,
                                    onChange = { v -> onUpdateSettings { it.copy(naturalScroll = v) } }
                                )
                                ToggleRow(
                                    label = stringResource(R.string.conn_haptics),
                                    checked = settings.hapticsEnabled,
                                    onChange = { v -> onUpdateSettings { it.copy(hapticsEnabled = v) } }
                                )
                                ToggleRow(
                                    label = stringResource(R.string.conn_keep_awake),
                                    checked = settings.keepScreenOn,
                                    onChange = { v -> onUpdateSettings { it.copy(keepScreenOn = v) } }
                                )

                                Spacer(Modifier.height(4.dp))
                                Text(
                                    stringResource(R.string.conn_theme_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ThemeMode.entries.forEach { mode ->
                                        val active = settings.themeMode == mode
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (active) MaterialTheme.colorScheme.primaryContainer
                                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                                )
                                                .border(
                                                    1.dp,
                                                    if (active) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.outlineVariant,
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .clickable { onUpdateSettings { it.copy(themeMode = mode) } }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(mode.label, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }

    if (showAddHostDialog || editingHost != null) {
        HostEditorDialog(
            initialHost = editingHost,
            onSave = { host ->
                onSaveHost(host)
                showAddHostDialog = false
                editingHost = null
            },
            onDelete = if (editingHost != null) {
                { target ->
                    onDeleteHost(target)
                    editingHost = null
                }
            } else null,
            onDismiss = {
                showAddHostDialog = false
                editingHost = null
            }
        )
    }
}

@Composable
private fun TuningSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                "${String.format("%.1f", value)}x",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun HostEditorDialog(
    initialHost: HostEntity?,
    onSave: (HostEntity) -> Unit,
    onDelete: ((HostEntity) -> Unit)?,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialHost?.name ?: "我的电脑") }
    var ip by remember { mutableStateOf(initialHost?.ipAddress ?: "192.168.1.") }
    var tcpPort by remember { mutableStateOf((initialHost?.tcpPort ?: 45678).toString()) }
    var udpPort by remember { mutableStateOf((initialHost?.udpPort ?: 45679).toString()) }
    var mac by remember { mutableStateOf(initialHost?.macAddress ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialHost == null) "添加电脑主机" else "编辑主机配置") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("主机备注名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("host_name_input")
                )
                OutlinedTextField(
                    value = ip,
                    onValueChange = { ip = it },
                    label = { Text("局域网 IPv4 地址") },
                    placeholder = { Text("192.168.1.100") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("host_ip_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tcpPort,
                        onValueChange = { tcpPort = it.filter(Char::isDigit) },
                        label = { Text("TCP 端口") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = udpPort,
                        onValueChange = { udpPort = it.filter(Char::isDigit) },
                        label = { Text("UDP 端口") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = mac,
                    onValueChange = { mac = it.uppercase() },
                    label = { Text("MAC 地址（WOL 远程开机用，可选）") },
                    placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (initialHost != null && onDelete != null) {
                    TextButton(
                        onClick = { onDelete(initialHost) },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Icon(Icons.Rounded.Delete, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("删除此主机", fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanIp = ip.trim()
                    if (cleanIp.isNotEmpty()) {
                        onSave(
                            HostEntity(
                                id = initialHost?.id ?: 0L,
                                name = name.trim().ifBlank { cleanIp },
                                ipAddress = cleanIp,
                                tcpPort = tcpPort.toIntOrNull() ?: 45678,
                                udpPort = udpPort.toIntOrNull() ?: 45679,
                                macAddress = mac.trim(),
                                lastConnectedAt = System.currentTimeMillis()
                            )
                        )
                    }
                },
                enabled = ip.isNotBlank(),
                modifier = Modifier.testTag("host_save_btn")
            ) { Text(stringResource(R.string.dialog_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
        }
    )
}
