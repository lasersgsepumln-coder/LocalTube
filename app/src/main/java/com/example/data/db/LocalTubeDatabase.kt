package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        VideoEntity::class,
        LinkedFolderEntity::class,
        PlaylistEntity::class,
        PlaylistVideoCrossRef::class,
        BookmarkEntity::class,
        SmartCollectionEntity::class,
        ChatSessionEntity::class,
        ChatMessageEntity::class,
        BackupRecordEntity::class,
        WatchEventEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LocalTubeDatabase : RoomDatabase() {
    abstract fun dao(): LocalTubeDao

    companion object {
        @Volatile
        private var INSTANCE: LocalTubeDatabase? = null

        fun getInstance(context: Context): LocalTubeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): LocalTubeDatabase {
            return Room.databaseBuilder(
                appContext,
                LocalTubeDatabase::class.java,
                "localtube.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedDefaultSmartCollections(getInstance(appContext).dao())
                        }
                    }
                })
                .fallbackToDestructiveMigration(true)
                .build()
        }

        /**
         * Seeds ONLY automatic rule templates (no sample/internet videos).
         * The library remains strictly populated with user-imported or linked local videos.
         */
        private suspend fun seedDefaultSmartCollections(dao: LocalTubeDao) {
            if (dao.getSmartCollectionsOnce().isNotEmpty()) return
            dao.insertSmartCollection(
                SmartCollectionEntity(
                    name = "Más de 10 minutos",
                    ruleType = "DURATION_GT_MIN",
                    ruleValue = "10",
                    iconKey = "schedule",
                    isDefault = true
                )
            )
            dao.insertSmartCollection(
                SmartCollectionEntity(
                    name = "Añadidos esta semana",
                    ruleType = "ADDED_LAST_DAYS",
                    ruleValue = "7",
                    iconKey = "calendar_today",
                    isDefault = true
                )
            )
            dao.insertSmartCollection(
                SmartCollectionEntity(
                    name = "Por descubrir",
                    ruleType = "UNWATCHED",
                    ruleValue = "",
                    iconKey = "visibility_off",
                    isDefault = true
                )
            )
            dao.insertSmartCollection(
                SmartCollectionEntity(
                    name = "Clips rápidos (< 3 min)",
                    ruleType = "DURATION_LT_MIN",
                    ruleValue = "3",
                    iconKey = "bolt",
                    isDefault = true
                )
            )
        }
    }
}
