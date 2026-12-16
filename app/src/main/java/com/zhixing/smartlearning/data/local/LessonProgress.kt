package com.zhixing.smartlearning.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert

/**
 * 本地学习进度缓存。仅用于播放页快速展示 / 断点续播，
 * 最终进度以服务端 GET /progress 返回值为准。
 */
@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val positionSeconds: Long,
    val watchedSeconds: Long,
    val completed: Boolean,
    val updatedAt: Long
)

@Dao
interface LessonProgressDao {
    @Query("SELECT * FROM lesson_progress WHERE lessonId = :lessonId LIMIT 1")
    suspend fun get(lessonId: String): LessonProgressEntity?

    @Upsert
    suspend fun upsert(entity: LessonProgressEntity)

    @Query("DELETE FROM lesson_progress")
    suspend fun clearAll()
}

@Database(
    entities = [LessonProgressEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun lessonProgressDao(): LessonProgressDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "smartlearning.db"
                ).build().also { instance = it }
            }
    }
}
