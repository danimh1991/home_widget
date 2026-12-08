package com.danieta.homewidgets.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "collections")
data class CollectionEntity(
    @androidx.room.PrimaryKey val id: String,
    val homeId: String,
    val name: String,
    val revision: Long,
    val payloadJson: String,
    val updatedAt: Long,
)

@Entity(tableName = "entity_states")
data class EntityStateEntity(
    @androidx.room.PrimaryKey val entityId: String,
    val state: String,
    val friendlyName: String,
    val attributesJson: String,
    val lastUpdated: Long,
    val stale: Boolean,
)

@Entity(tableName = "widget_bindings")
data class WidgetBindingEntity(
    @androidx.room.PrimaryKey val appWidgetId: Int,
    val collectionId: String,
    val appearanceJson: String = "{}",
)

@Dao interface DanietaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertCollections(items: List<CollectionEntity>)
    @Query("DELETE FROM collections WHERE homeId=:homeId AND id NOT IN (:activeIds)") suspend fun deleteMissingCollections(homeId: String, activeIds: List<String>)
    @Query("SELECT * FROM collections ORDER BY name") fun observeCollections(): Flow<List<CollectionEntity>>
    @Query("SELECT * FROM collections ORDER BY name") suspend fun collections(): List<CollectionEntity>
    @Query("SELECT * FROM collections WHERE id=:id") suspend fun collection(id: String): CollectionEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertStates(items: List<EntityStateEntity>)
    @Query("SELECT * FROM entity_states WHERE entityId IN (:ids)") suspend fun states(ids: List<String>): List<EntityStateEntity>
    @Query("UPDATE entity_states SET stale=1") suspend fun markAllStale()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun bindWidget(binding: WidgetBindingEntity)
    @Query("SELECT * FROM widget_bindings WHERE appWidgetId=:id") suspend fun widget(id: Int): WidgetBindingEntity?
    @Query("DELETE FROM widget_bindings WHERE appWidgetId=:id") suspend fun deleteWidget(id: Int)
    @Query("SELECT COUNT(*) FROM widget_bindings") suspend fun widgetCount(): Int
}

@Database(entities = [CollectionEntity::class, EntityStateEntity::class, WidgetBindingEntity::class], version = 1, exportSchema = true)
abstract class DanietaDatabase : RoomDatabase() {
    abstract fun dao(): DanietaDao
    companion object {
        @Volatile private var instance: DanietaDatabase? = null
        fun get(context: Context): DanietaDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, DanietaDatabase::class.java, "danieta.db")
                .build().also { instance = it }
        }
    }
}

