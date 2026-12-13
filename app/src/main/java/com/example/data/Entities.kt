package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "hosts")
data class HostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val ipAddress: String,
    val tcpPort: Int = 45678,
    val udpPort: Int = 45679,
    val macAddress: String = "",
    val lastConnectedAt: Long = 0L
)

@Entity(tableName = "custom_pages")
data class CustomPageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val iconKey: String = "apps",
    val accentKey: String = "cyan",
    val sortOrder: Int = 0
)

@Entity(tableName = "custom_buttons")
data class CustomButtonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pageId: Long = 0L, // 0L = 内置「自定义」页面；>0L = 用户新增自定义页面
    val label: String,
    val subtitle: String = "",
    val groupName: String = "办公",
    val actionType: String = ActionType.HOTKEY.name,
    val payload: String,
    val iconKey: String = "keyboard",
    val accentKey: String = "cyan",
    val spanColumns: Int = 1,
    val sortOrder: Int = 0,
    val requireConfirm: Boolean = false
) {
    fun parsedActionType(): ActionType =
        ActionType.entries.firstOrNull { it.name == actionType } ?: ActionType.HOTKEY
}
