package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ActionType
import com.example.data.CustomButtonEntity
import com.example.ui.components.DeckIconOptions
import com.example.ui.theme.DeckAccentMap
import com.example.ui.theme.deckAccentColor

private val ModifierKeys = listOf("CTRL", "SHIFT", "ALT", "WIN")
private val PrimaryKeys = listOf(
    "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M",
    "N", "O", "P", "Q", "R", "S", "T", "U", "V", "W", "X", "Y", "Z",
    "0", "1", "2", "3", "4", "5", "6", "7", "8", "9",
    "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "F10", "F11", "F12",
    "ENTER", "SPACE", "ESC", "TAB", "BACKSPACE", "DELETE",
    "HOME", "END", "PGUP", "PGDN", "UP", "DOWN", "LEFT", "RIGHT",
    "PRTSCR", "VOL_UP", "VOL_DOWN", "VOL_MUTE", "MEDIA_PLAY", "MEDIA_NEXT", "MEDIA_PREV",
    "/", ".", "-", "="
)

@Composable
fun ButtonEditorDialog(
    initialButton: CustomButtonEntity?,
    defaultGroup: String,
    existingGroups: List<String>,
    onSave: (CustomButtonEntity) -> Unit,
    onDelete: ((CustomButtonEntity) -> Unit)?,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf(initialButton?.label ?: "") }
    var subtitle by remember { mutableStateOf(initialButton?.subtitle ?: "") }
    var groupName by remember {
        mutableStateOf(
            initialButton?.groupName ?: defaultGroup.takeIf { it.isNotBlank() && it != "全部" } ?: "办公"
        )
    }
    var actionType by remember {
        mutableStateOf(initialButton?.parsedActionType() ?: ActionType.HOTKEY)
    }
    var payload by remember { mutableStateOf(initialButton?.payload ?: "CTRL+SHIFT+ESC") }
    var iconKey by remember { mutableStateOf(initialButton?.iconKey ?: "keyboard") }
    var accentKey by remember { mutableStateOf(initialButton?.accentKey ?: "cyan") }
    var spanColumns by remember { mutableIntStateOf(initialButton?.spanColumns ?: 1) }
    var requireConfirm by remember { mutableStateOf(initialButton?.requireConfirm ?: false) }

    val selectedModifiers = remember {
        val parts = (initialButton?.payload ?: "CTRL+SHIFT+ESC").uppercase().split("+").map { it.trim() }
        mutableStateOf(parts.filter { it in ModifierKeys }.toSet())
    }
    var selectedPrimaryKey by remember {
        val parts = (initialButton?.payload ?: "CTRL+SHIFT+ESC").uppercase().split("+").map { it.trim() }
        mutableStateOf(parts.firstOrNull { it !in ModifierKeys } ?: "ESC")
    }

    fun rebuildHotkeyPayload(mods: Set<String>, key: String) {
        val ordered = ModifierKeys.filter { it in mods } + listOf(key)
        payload = ordered.joinToString("+")
    }

    val accent = deckAccentColor(accentKey)
    val suggestedGroups = (listOf("办公", "编程", "剪辑", "游戏") + existingGroups).distinct()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialButton == null) "新建自定义按钮" else "编辑自定义按钮",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("按钮名称") },
                    placeholder = { Text("例：格式化代码 / 一键导出") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("editor_label_input")
                )

                // Group chips + editable field
                Text("所属分组", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    suggestedGroups.forEach { grp ->
                        val active = groupName == grp
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .border(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { groupName = grp }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(grp, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("自定义分组名") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Action Type Selector
                Text("动作类型", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ActionType.entries.forEach { type ->
                        val active = actionType == type
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) accent.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .border(
                                    1.dp,
                                    if (active) accent else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { actionType = type }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = type.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) accent else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Dynamic Payload Input
                when (actionType) {
                    ActionType.HOTKEY -> {
                        Text("组合键修饰符", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ModifierKeys.forEach { mod ->
                                val active = mod in selectedModifiers.value
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (active) accent.copy(alpha = 0.24f)
                                            else MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                        .border(
                                            1.dp,
                                            if (active) accent else MaterialTheme.colorScheme.outlineVariant,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            val next = if (active) selectedModifiers.value - mod else selectedModifiers.value + mod
                                            selectedModifiers.value = next
                                            rebuildHotkeyPayload(next, selectedPrimaryKey)
                                        }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(mod, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Text("主键选择", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PrimaryKeys.forEach { pk ->
                                val active = selectedPrimaryKey == pk
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (active) accent.copy(alpha = 0.24f)
                                            else MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                        .border(
                                            1.dp,
                                            if (active) accent else MaterialTheme.colorScheme.outlineVariant,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            selectedPrimaryKey = pk
                                            rebuildHotkeyPayload(selectedModifiers.value, pk)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text(pk, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = payload,
                            onValueChange = { payload = it.uppercase() },
                            label = { Text("最终快捷键指令") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("editor_payload_input")
                        )
                    }
                    ActionType.TEXT -> {
                        OutlinedTextField(
                            value = payload,
                            onValueChange = { payload = it },
                            label = { Text("发送的文本内容") },
                            placeholder = { Text("例：常用命令、邮箱、问候语…") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("editor_payload_input")
                        )
                    }
                    ActionType.COMMAND -> {
                        OutlinedTextField(
                            value = payload,
                            onValueChange = { payload = it },
                            label = { Text("Windows 命令 / 程序路径") },
                            placeholder = { Text("例：wt / calc / notepad / explorer") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("editor_payload_input")
                        )
                    }
                    ActionType.MACRO -> {
                        OutlinedTextField(
                            value = payload,
                            onValueChange = { payload = it.uppercase() },
                            label = { Text("宏步骤（用 | 分隔，数字为毫秒延时）") },
                            placeholder = { Text("例：CTRL+A|50|CTRL+C|80|ALT+TAB") },
                            minLines = 2,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("editor_payload_input")
                        )
                    }
                }

                // Accent Color Picker
                Text("键帽强调色", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DeckAccentMap.forEach { (key, color) ->
                        val selected = accentKey == key
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    if (selected) 2.5.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.onSurface else color.copy(alpha = 0.3f),
                                    CircleShape
                                )
                                .clickable { accentKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = key,
                                    tint = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Icon Picker
                Text("按钮图标", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeckIconOptions.forEach { opt ->
                        val selected = iconKey == opt.key
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) accent.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .border(
                                    1.dp,
                                    if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { iconKey = opt.key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                opt.icon,
                                contentDescription = opt.label,
                                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Tile Size + Confirm Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("键帽宽度", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    listOf(1 to "1×1 标准", 2 to "2×1 宽键").forEach { (span, text) ->
                        val selected = spanColumns == span
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (selected) accent.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .border(
                                    BorderStroke(1.dp, if (selected) accent else MaterialTheme.colorScheme.outlineVariant),
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { spanColumns = span }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(text, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("执行前二次确认", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "防止误触关键宏或系统命令",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = requireConfirm, onCheckedChange = { requireConfirm = it })
                }

                if (initialButton != null && onDelete != null) {
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = { onDelete(initialButton) },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("删除此按钮")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanLabel = label.trim().ifBlank { payload.take(10) }
                    val cleanPayload = payload.trim()
                    if (cleanLabel.isNotEmpty() && cleanPayload.isNotEmpty()) {
                        onSave(
                            CustomButtonEntity(
                                id = initialButton?.id ?: 0L,
                                label = cleanLabel,
                                subtitle = subtitle.trim().ifBlank {
                                    when (actionType) {
                                        ActionType.MACRO -> "宏 · ${cleanPayload.split("|").count { !it.trim().all(Char::isDigit) }}步"
                                        else -> cleanPayload.take(18)
                                    }
                                },
                                groupName = groupName.trim().ifBlank { "办公" },
                                actionType = actionType.name,
                                payload = cleanPayload,
                                iconKey = iconKey,
                                accentKey = accentKey,
                                spanColumns = spanColumns,
                                sortOrder = initialButton?.sortOrder ?: 0,
                                requireConfirm = requireConfirm
                            )
                        )
                    }
                },
                enabled = payload.isNotBlank(),
                modifier = Modifier.testTag("editor_save_btn")
            ) {
                Text(stringResource(R.string.dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        }
    )
}
