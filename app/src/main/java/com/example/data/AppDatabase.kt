package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Dao
interface HostDao {
    @Query("SELECT * FROM hosts ORDER BY lastConnectedAt DESC, id ASC")
    fun observeAll(): Flow<List<HostEntity>>

    @Query("SELECT * FROM hosts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): HostEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(host: HostEntity): Long

    @Update
    suspend fun update(host: HostEntity)

    @Delete
    suspend fun delete(host: HostEntity)

    @Query("UPDATE hosts SET lastConnectedAt = :ts WHERE id = :id")
    suspend fun touchLastConnected(id: Long, ts: Long)
}

@Dao
interface CustomPageDao {
    @Query("SELECT * FROM custom_pages ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CustomPageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(page: CustomPageEntity): Long

    @Update
    suspend fun update(page: CustomPageEntity)

    @Delete
    suspend fun delete(page: CustomPageEntity)

    @Query("UPDATE custom_pages SET sortOrder = :order WHERE id = :id")
    suspend fun updateSortOrder(id: Long, order: Int)

    @Transaction
    suspend fun updateOrders(orderedIds: List<Long>) {
        orderedIds.forEachIndexed { index, id ->
            updateSortOrder(id, index)
        }
    }
}

@Dao
interface CustomButtonDao {
    @Query("SELECT * FROM custom_buttons ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CustomButtonEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(button: CustomButtonEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(buttons: List<CustomButtonEntity>)

    @Update
    suspend fun update(button: CustomButtonEntity)

    @Delete
    suspend fun delete(button: CustomButtonEntity)

    @Query("DELETE FROM custom_buttons WHERE pageId = :pageId")
    suspend fun deleteByPageId(pageId: Long)

    @Query("UPDATE custom_buttons SET sortOrder = :order WHERE id = :id")
    suspend fun updateSortOrder(id: Long, order: Int)

    @Query("SELECT COUNT(*) FROM custom_buttons")
    suspend fun count(): Int

    @Transaction
    suspend fun updateOrders(orderedIds: List<Long>) {
        orderedIds.forEachIndexed { index, id ->
            updateSortOrder(id, index)
        }
    }
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `custom_pages` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `iconKey` TEXT NOT NULL,
                `accentKey` TEXT NOT NULL,
                `sortOrder` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "ALTER TABLE `custom_buttons` ADD COLUMN `pageId` INTEGER NOT NULL DEFAULT 0"
        )
    }
}

@Database(
    entities = [HostEntity::class, CustomPageEntity::class, CustomButtonEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun hostDao(): HostDao
    abstract fun customPageDao(): CustomPageDao
    abstract fun customButtonDao(): CustomButtonDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "lanpad_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                                seedInitialData(getInstance(context))
                            }
                        }
                    })
                    .build().also { INSTANCE = it }
            }
        }

        private suspend fun seedInitialData(database: AppDatabase) {
            val buttonDao = database.customButtonDao()
            if (buttonDao.count() > 0) return

            val starterButtons = listOf(
                CustomButtonEntity(
                    pageId = 0L,
                    label = "任务管理器",
                    subtitle = "CTRL+SHIFT+ESC",
                    groupName = "办公",
                    actionType = ActionType.HOTKEY.name,
                    payload = "CTRL+SHIFT+ESC",
                    iconKey = "speed",
                    accentKey = "cyan",
                    spanColumns = 2,
                    sortOrder = 0
                ),
                CustomButtonEntity(
                    pageId = 0L,
                    label = "区域截屏",
                    subtitle = "WIN+SHIFT+S",
                    groupName = "办公",
                    actionType = ActionType.HOTKEY.name,
                    payload = "WIN+SHIFT+S",
                    iconKey = "screenshot",
                    accentKey = "indigo",
                    spanColumns = 1,
                    sortOrder = 1
                ),
                CustomButtonEntity(
                    pageId = 0L,
                    label = "文件管理器",
                    subtitle = "WIN+E",
                    groupName = "办公",
                    actionType = ActionType.HOTKEY.name,
                    payload = "WIN+E",
                    iconKey = "folder",
                    accentKey = "amber",
                    spanColumns = 1,
                    sortOrder = 2
                ),
                CustomButtonEntity(
                    pageId = 0L,
                    label = "刷新",
                    subtitle = "F5",
                    groupName = "办公",
                    actionType = ActionType.HOTKEY.name,
                    payload = "F5",
                    iconKey = "refresh",
                    accentKey = "sky",
                    spanColumns = 1,
                    sortOrder = 3
                ),
                CustomButtonEntity(
                    pageId = 0L,
                    label = "恢复标签",
                    subtitle = "CTRL+SHIFT+T",
                    groupName = "办公",
                    actionType = ActionType.HOTKEY.name,
                    payload = "CTRL+SHIFT+T",
                    iconKey = "history",
                    accentKey = "emerald",
                    spanColumns = 1,
                    sortOrder = 4
                ),
                CustomButtonEntity(
                    pageId = 0L,
                    label = "运行 / 调试",
                    subtitle = "F5",
                    groupName = "编程",
                    actionType = ActionType.HOTKEY.name,
                    payload = "F5",
                    iconKey = "play",
                    accentKey = "emerald",
                    spanColumns = 1,
                    sortOrder = 5
                ),
                CustomButtonEntity(
                    pageId = 0L,
                    label = "格式化代码",
                    subtitle = "SHIFT+ALT+F",
                    groupName = "编程",
                    actionType = ActionType.HOTKEY.name,
                    payload = "SHIFT+ALT+F",
                    iconKey = "code",
                    accentKey = "cyan",
                    spanColumns = 1,
                    sortOrder = 6
                ),
                CustomButtonEntity(
                    pageId = 0L,
                    label = "终端窗口",
                    subtitle = "wt",
                    groupName = "编程",
                    actionType = ActionType.COMMAND.name,
                    payload = "wt",
                    iconKey = "terminal",
                    accentKey = "violet",
                    spanColumns = 1,
                    sortOrder = 7
                ),
                CustomButtonEntity(
                    pageId = 0L,
                    label = "快速注释",
                    subtitle = "CTRL+/",
                    groupName = "编程",
                    actionType = ActionType.HOTKEY.name,
                    payload = "CTRL+/",
                    iconKey = "edit",
                    accentKey = "slate",
                    spanColumns = 1,
                    sortOrder = 8
                ),
                CustomButtonEntity(
                    pageId = 0L,
                    label = "分割片段",
                    subtitle = "CTRL+B",
                    groupName = "剪辑",
                    actionType = ActionType.HOTKEY.name,
                    payload = "CTRL+B",
                    iconKey = "cut",
                    accentKey = "amber",
                    spanColumns = 1,
                    sortOrder = 9
                ),
                CustomButtonEntity(
                    pageId = 0L,
                    label = "导出成片",
                    subtitle = "CTRL+M",
                    groupName = "剪辑",
                    actionType = ActionType.HOTKEY.name,
                    payload = "CTRL+M",
                    iconKey = "movie",
                    accentKey = "coral",
                    spanColumns = 1,
                    sortOrder = 10
                ),
                CustomButtonEntity(
                    pageId = 0L,
                    label = "游戏叠层",
                    subtitle = "WIN+G",
                    groupName = "游戏",
                    actionType = ActionType.HOTKEY.name,
                    payload = "WIN+G",
                    iconKey = "gamepad",
                    accentKey = "indigo",
                    spanColumns = 2,
                    sortOrder = 11
                ),
                CustomButtonEntity(
                    pageId = 0L,
                    label = "复制并切换",
                    subtitle = "宏 · 2步",
                    groupName = "办公",
                    actionType = ActionType.MACRO.name,
                    payload = "CTRL+C|80|ALT+TAB",
                    iconKey = "zap",
                    accentKey = "amber",
                    spanColumns = 1,
                    sortOrder = 12
                )
            )
            buttonDao.insertAll(starterButtons)
        }
    }
}

class LanPadRepository(private val database: AppDatabase) {
    private val hostDao = database.hostDao()
    private val pageDao = database.customPageDao()
    private val buttonDao = database.customButtonDao()

    val hosts: Flow<List<HostEntity>> = hostDao.observeAll()
    val pages: Flow<List<CustomPageEntity>> = pageDao.observeAll()
    val buttons: Flow<List<CustomButtonEntity>> = buttonDao.observeAll()

    suspend fun saveHost(host: HostEntity): Long = hostDao.insert(host)
    suspend fun updateHost(host: HostEntity) = hostDao.update(host)
    suspend fun deleteHost(host: HostEntity) = hostDao.delete(host)
    suspend fun touchHost(id: Long) = hostDao.touchLastConnected(id, System.currentTimeMillis())

    suspend fun savePage(page: CustomPageEntity): Long = pageDao.insert(page)
    suspend fun updatePage(page: CustomPageEntity) = pageDao.update(page)
    suspend fun deletePageWithButtons(page: CustomPageEntity) {
        buttonDao.deleteByPageId(page.id)
        pageDao.delete(page)
    }
    suspend fun reorderPages(orderedIds: List<Long>) = pageDao.updateOrders(orderedIds)

    suspend fun saveButton(button: CustomButtonEntity): Long = buttonDao.insert(button)
    suspend fun updateButton(button: CustomButtonEntity) = buttonDao.update(button)
    suspend fun deleteButton(button: CustomButtonEntity) = buttonDao.delete(button)
    suspend fun reorderButtons(orderedIds: List<Long>) = buttonDao.updateOrders(orderedIds)
    suspend fun importButtons(buttons: List<CustomButtonEntity>) = buttonDao.insertAll(buttons)
}
