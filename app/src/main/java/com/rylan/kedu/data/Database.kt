package com.rylan.kedu.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class Converters {
    @TypeConverter
    fun blockTypeToString(type: BlockType): String = type.name

    @TypeConverter
    fun stringToBlockType(value: String): BlockType =
        runCatching { BlockType.valueOf(value) }.getOrDefault(BlockType.TEXT)
}

@Database(
    entities = [Card::class, Block::class, Cloze::class, Tag::class, Plan::class, ReviewLog::class],
    version = 2,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class KeduDatabase : RoomDatabase() {

    abstract fun cardDao(): CardDao
    abstract fun blockDao(): BlockDao
    abstract fun clozeDao(): ClozeDao
    abstract fun tagDao(): TagDao
    abstract fun planDao(): PlanDao
    abstract fun reviewLogDao(): ReviewLogDao

    companion object {
        @Volatile
        private var INSTANCE: KeduDatabase? = null

        /**
         * v1 -> v2：新增 review_logs 表。
         *
         * 必须用迁移而不是 fallbackToDestructiveMigration，
         * 否则用户升级 App 时卡片会全部丢失。
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `review_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `cardId` INTEGER NOT NULL,
                        `rating` TEXT NOT NULL,
                        `dayKey` INTEGER NOT NULL,
                        `reviewedAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_logs_dayKey` ON `review_logs` (`dayKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_logs_cardId` ON `review_logs` (`cardId`)")
            }
        }

        fun get(context: Context): KeduDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KeduDatabase::class.java,
                    "kedu.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(SeedCallback)
                    .build()
                    .also { INSTANCE = it }
            }

        /** 首次创建数据库时写入默认数据 */
        private object SeedCallback : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                val now = System.currentTimeMillis()
                db.execSQL(
                    "INSERT INTO plans (name, intervals, isDefault, createdAt) " +
                        "VALUES ('标准曲线', '1,2,4,7,15,30', 1, $now)",
                )
                db.execSQL(
                    "INSERT INTO plans (name, intervals, isDefault, createdAt) " +
                        "VALUES ('密集记忆', '1,2,3,5,8,13,21', 0, $now)",
                )
                db.execSQL(
                    "INSERT INTO plans (name, intervals, isDefault, createdAt) " +
                        "VALUES ('长期巩固', '2,7,15,30,60,120', 0, $now)",
                )
            }
        }
    }
}
