package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.CustomButtonEntity
import com.example.data.DefaultShortcutTemplates
import com.example.data.ShortcutTemplate
import com.example.ui.components.SectionHeader
import com.example.ui.components.deckIconFor
import com.example.ui.components.rememberHapticSender
import com.example.ui.theme.LocalConsoleColors
import com.example.ui.theme.deckAccentColor

@Composable
fun CustomDeckScreen(
    pageId: Long,
    pageTitle: String,
    pageIconKey: String?,
    pageAccentKey: String?,
    buttons: List<CustomButtonEntity>,
    hapticsEnabled: Boolean,
    onExecuteButton: (CustomButtonEntity) -> Unit,
    onSaveButton: (CustomButtonEntity) -> Unit,
    onDeleteButton: (CustomButtonEntity) -> Unit,
    onReorderButtons: (List<Long>) -> Unit,
    onAddFromTemplate: (ShortcutTemplate, String?) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Int,
    onOpenPageManager: () -> Unit,
    onEditCurrentPage: (() -> Unit)?,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val console = LocalConsoleColors.current
    val haptic = rememberHapticSender(hapticsEnabled)
    val clipboard = LocalClipboardManager.current

    val allLabel = stringResource(R.string.deck_all_group)
    var selectedGroup by remember(pageId) { mutableStateOf(allLabel) }
    var isEditMode by remember(pageId) { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }
    var editingButton by remember { mutableStateOf<CustomButtonEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var confirmExecuteButton by remember { mutableStateOf<CustomButtonEntity?>(null) }

    val isCustomUserPage = pageId > 0L
    val pageAccent = deckAccentColor(pageAccentKey ?: "cyan")

    val existingGroups = remember(buttons) {
        buttons.map { it.groupName }.distinct().sorted()
    }
    val groupTabs = remember(existingGroups, allLabel) {
        listOf(allLabel) + existingGroups
    }

    val localOrder = remember { mutableStateListOf<CustomButtonEntity>() }
    val itemBounds = remember { mutableStateMapOf<Long, Rect>() }
    var draggedId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(buttons, selectedGroup, draggedId, pageId) {
        if (draggedId == null) {
            val filtered = if (isCustomUserPage || selectedGroup == allLabel) buttons
            else buttons.filter { it.groupName == selectedGroup }
            localOrder.clear()
            localOrder.addAll(filtered)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Toolbar: Page Badge (for custom pages) or Group Chips (for built-in 自定义) + actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isCustomUserPage) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(pageAccent.copy(alpha = 0.14f))
                        .border(1.dp, pageAccent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .clickable { onEditCurrentPage?.invoke() }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("custom_page_header"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = deckIconFor(pageIconKey ?: "apps"),
                        contentDescription = null,
                        tint = pageAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = pageTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = pageAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "${buttons.size}键",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    groupTabs.forEach { grp ->
                        val active = selectedGroup == grp
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    haptic(false)
                                    selectedGroup = grp
                                }
                                .padding(horizontal = 11.dp, vertical = 7.dp)
                                .testTag("deck_group_$grp")
                        ) {
                            Text(
                                text = grp,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Edit Mode Toggle
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isEditMode) console.tcpAmber.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surface
                    )
                    .border(
                        1.dp,
                        if (isEditMode) console.tcpAmber else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable {
                        haptic(false)
                        isEditMode = !isEditMode
                    }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("deck_edit_toggle")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = if (isEditMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = if (isEditMode) console.tcpAmber else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(if (isEditMode) R.string.deck_done_editing else R.string.deck_edit_layout),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isEditMode) console.tcpAmber else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Add button
            IconButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .testTag("deck_add_btn")
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.deck_add_button),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(34.dp).testTag("deck_overflow_btn")
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "更多操作")
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("管理 / 新增页面") },
                        leadingIcon = { Icon(Icons.Rounded.Layers, null) },
                        onClick = {
                            showMenu = false
                            onOpenPageManager()
                        }
                    )
                    if (isCustomUserPage && onEditCurrentPage != null) {
                        DropdownMenuItem(
                            text = { Text("编辑当前页面") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                            onClick = {
                                showMenu = false
                                onEditCurrentPage()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("导出当前页 JSON") },
                        leadingIcon = { Icon(Icons.Rounded.Upload, null) },
                        onClick = {
                            showMenu = false
                            val json = onExportJson()
                            clipboard.setText(AnnotatedString(json))
                            onShowToast("已复制当前页面 ${buttons.size} 个按钮配置 JSON")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("导入 JSON 到当前页") },
                        leadingIcon = { Icon(Icons.Rounded.Download, null) },
                        onClick = {
                            showMenu = false
                            importJsonText = ""
                            showImportDialog = true
                        }
                    )
                }
            }
        }

        AnimatedVisibility(visible = isEditMode) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = console.tcpAmber.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, console.tcpAmber.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.DragIndicator,
                        contentDescription = null,
                        tint = console.tcpAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.deck_drag_tip),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Empty State or Draggable Shortcut Grid
        if (localOrder.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Rounded.DashboardCustomize,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isCustomUserPage) "「$pageTitle」暂无按钮"
                        else stringResource(R.string.deck_empty_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.deck_empty_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = { showCreateDialog = true }) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.deck_add_button))
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = localOrder,
                    key = { it.id },
                    span = { GridItemSpan(it.spanColumns.coerceIn(1, 3)) }
                ) { btn ->
                    val isDragging = draggedId == btn.id
                    val accent = deckAccentColor(btn.accentKey)
                    val dragScale by animateFloatAsState(
                        targetValue = if (isDragging) 1.07f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "dragScale"
                    )

                    val tileShape = RoundedCornerShape(16.dp)
                    Box(
                        modifier = Modifier
                            .zIndex(if (isDragging) 10f else 0f)
                            .graphicsLayer {
                                if (isDragging) {
                                    translationX = dragOffset.x
                                    translationY = dragOffset.y
                                }
                                scaleX = dragScale
                                scaleY = dragScale
                            }
                            .onGloballyPositioned { coords ->
                                itemBounds[btn.id] = coords.boundsInRoot()
                            }
                            .height(92.dp)
                            .clip(tileShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        accent.copy(alpha = if (isDragging) 0.28f else 0.14f),
                                        console.keycapBottom
                                    )
                                )
                            )
                            .border(
                                BorderStroke(
                                    if (isDragging || isEditMode) 1.4.dp else 1.dp,
                                    if (isDragging) accent
                                    else if (isEditMode) console.tcpAmber.copy(alpha = 0.6f)
                                    else accent.copy(alpha = 0.36f)
                                ),
                                tileShape
                            )
                            .then(
                                if (isEditMode) {
                                    Modifier.pointerInput(btn.id) {
                                        detectDragGestures(
                                            onDragStart = {
                                                haptic(true)
                                                draggedId = btn.id
                                                dragOffset = Offset.Zero
                                            },
                                            onDragEnd = {
                                                val allIds = buildFullOrderedIds(
                                                    buttons,
                                                    localOrder,
                                                    isCustomUserPage || selectedGroup == allLabel
                                                )
                                                draggedId = null
                                                dragOffset = Offset.Zero
                                                onReorderButtons(allIds)
                                            },
                                            onDragCancel = {
                                                draggedId = null
                                                dragOffset = Offset.Zero
                                            },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                dragOffset += amount
                                                val currentBounds = itemBounds[btn.id] ?: return@detectDragGestures
                                                val movedCenter = currentBounds.center + dragOffset
                                                val targetEntry = itemBounds.entries.firstOrNull { (id, rect) ->
                                                    id != btn.id && rect.contains(movedCenter)
                                                }
                                                if (targetEntry != null) {
                                                    val fromIdx = localOrder.indexOfFirst { it.id == btn.id }
                                                    val toIdx = localOrder.indexOfFirst { it.id == targetEntry.key }
                                                    if (fromIdx != -1 && toIdx != -1 && fromIdx != toIdx) {
                                                        val moved = localOrder.removeAt(fromIdx)
                                                        localOrder.add(toIdx, moved)
                                                        dragOffset = Offset.Zero
                                                        haptic(false)
                                                    }
                                                }
                                            }
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .clickable {
                                if (isEditMode) {
                                    editingButton = btn
                                } else if (btn.requireConfirm) {
                                    haptic(true)
                                    confirmExecuteButton = btn
                                } else {
                                    haptic(false)
                                    onExecuteButton(btn)
                                }
                            }
                            .padding(10.dp)
                            .testTag("deck_tile_${btn.id}")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.Start
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(accent.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = deckIconFor(btn.iconKey),
                                        contentDescription = btn.label,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (isEditMode) {
                                    Icon(
                                        Icons.Rounded.DragIndicator,
                                        contentDescription = "拖动排序",
                                        tint = console.tcpAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else if (!isCustomUserPage && btn.groupName.isNotBlank() && selectedGroup == allLabel) {
                                    Text(
                                        text = btn.groupName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = btn.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = btn.subtitle.ifBlank { btn.payload },
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = accent.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = isEditMode) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(title = stringResource(R.string.deck_templates), icon = Icons.Rounded.Add)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DefaultShortcutTemplates.forEach { tpl ->
                        val tplAccent = deckAccentColor(tpl.accentKey)
                        OutlinedButton(
                            onClick = {
                                haptic(false)
                                onAddFromTemplate(tpl, if (isCustomUserPage) pageTitle else selectedGroup)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, tplAccent.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Icon(
                                deckIconFor(tpl.iconKey),
                                contentDescription = null,
                                tint = tplAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(tpl.label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingButton != null) {
        ButtonEditorDialog(
            initialButton = editingButton,
            defaultGroup = if (isCustomUserPage) pageTitle else selectedGroup,
            existingGroups = existingGroups,
            onSave = { saved ->
                onSaveButton(saved.copy(pageId = editingButton?.pageId ?: pageId))
                showCreateDialog = false
                editingButton = null
            },
            onDelete = if (editingButton != null) {
                { target ->
                    onDeleteButton(target)
                    editingButton = null
                }
            } else null,
            onDismiss = {
                showCreateDialog = false
                editingButton = null
            }
        )
    }

    val confirmBtn = confirmExecuteButton
    if (confirmBtn != null) {
        AlertDialog(
            onDismissRequest = { confirmExecuteButton = null },
            title = { Text("确认触发「${confirmBtn.label}」？") },
            text = { Text("将执行：${confirmBtn.payload}", style = MaterialTheme.typography.labelMedium) },
            confirmButton = {
                Button(onClick = {
                    onExecuteButton(confirmBtn)
                    confirmExecuteButton = null
                }) { Text(stringResource(R.string.dialog_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmExecuteButton = null }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("导入按钮到「$pageTitle」") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "粘贴导出的按钮配置 JSON 数组，将追加至当前页面。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = importJsonText,
                        onValueChange = { importJsonText = it },
                        placeholder = { Text("[{\"label\":\"点赞\",\"payload\":\"Z\"}]") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val count = onImportJson(importJsonText)
                        if (count > 0) showImportDialog = false
                    },
                    enabled = importJsonText.isNotBlank()
                ) { Text("导入") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text(stringResource(R.string.dialog_cancel)) }
            }
        )
    }
}

private fun buildFullOrderedIds(
    allButtons: List<CustomButtonEntity>,
    visibleReordered: List<CustomButtonEntity>,
    showingAll: Boolean
): List<Long> {
    if (showingAll) return visibleReordered.map { it.id }
    val reorderedIds = visibleReordered.map { it.id }
    val iterator = reorderedIds.iterator()
    val visibleSet = reorderedIds.toSet()
    return allButtons.map { btn ->
        if (btn.id in visibleSet && iterator.hasNext()) iterator.next() else btn.id
    }
}
