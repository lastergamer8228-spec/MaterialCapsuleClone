package com.yourname.capsule.data

import android.content.Context
import androidx.room.*
import androidx.room.RoomDatabase

enum class CardType { MEDIA, NOTIFICATIONS, PROGRESS, CALL, TIMER, CHARGING, FLASHLIGHT, SHORTCUTS, SLIDER, BARCODE, WIDGET, SEARCH }

@Entity(tableName = "card_item")
data class CardItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val isDynamic: Boolean = false,
    val enabled: Boolean = true,
    val priority: Int = 0,
    val gestureBinding: String = "NONE",   // TAP, DOUBLE_TAP, LONG_PRESS, SWIPE_L, SWIPE_R, NONE
    val dayColor: Long = 0xE611111111,
    val nightColor: Long = 0xE611111111,
    val design: String = "EXPRESSIVE",     // CLASSIC / EXPRESSIVE
    val settingsJson: String = "{}"
)

@Entity(tableName = "shortcut")
data class Shortcut(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardId: Long,
    val kind: String,          // APP / CONTACT / BROADCAST
    val target: String,        // package / contact uri / broadcast action
    val extrasJson: String? = null,
    val label: String = "",
    val iconUri: String? = null,
    val scale: Float = 1f,
    val vibrate: Boolean = true
)

@Entity(tableName = "notification_app")
data class NotificationApp(@PrimaryKey val packageName: String, val enabled: Boolean = true)

@Database(entities = [CardItem::class, Shortcut::class, NotificationApp::class], version = 1)
abstract class CapsuleDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao
    companion object {
        @Volatile private var inst: CapsuleDatabase? = null
        fun get(ctx: Context): CapsuleDatabase = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, CapsuleDatabase::class.java, "capsule.db")
                .fallbackToDestructiveMigration().build().also { inst = it }
        }
    }
}

@Dao
interface CardDao {
    @Query("SELECT * FROM card_item") suspend fun all(): List<CardItem>
    @Query("SELECT * FROM card_item WHERE type = :type LIMIT 1") suspend fun byType(type: String): CardItem?
    @Insert suspend fun insert(c: CardItem): Long
    @Update suspend fun update(c: CardItem)
    @Query("DELETE FROM card_item WHERE id = :id") suspend fun delete(id: Long)
    @Insert suspend fun insertShortcut(s: Shortcut): Long
    @Query("SELECT * FROM shortcut WHERE cardId = :cardId") suspend fun shortcuts(cardId: Long): List<Shortcut>
    @Query("SELECT * FROM notification_app WHERE enabled = 1") suspend fun notifApps(): List<NotificationApp>
    @Query("SELECT * FROM notification_app WHERE enabled = 0") suspend fun disabledNotifApps(): List<NotificationApp>
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE) suspend fun upsertApp(a: NotificationApp)
}
