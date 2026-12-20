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
    version = 6,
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

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE plans ADD COLUMN isTemplate INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE plans ADD COLUMN paused INTEGER NOT NULL DEFAULT 0")
                db.execSQL("""UPDATE plans SET isTemplate = 1 WHERE
                    (id = 1 AND name = '标准曲线' AND intervals = '1,2,4,7,15,30') OR
                    (id = 2 AND name = '密集记忆' AND intervals = '1,2,3,5,8,13,21') OR
                    (id = 3 AND name = '长期巩固' AND intervals = '2,7,15,30,60,120')""")
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tags ADD COLUMN parentId INTEGER")
                db.execSQL("ALTER TABLE blocks ADD COLUMN formatting TEXT NOT NULL DEFAULT ''")
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cards ADD COLUMN mark INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cards ADD COLUMN folder TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cards ADD COLUMN completed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE cards SET mark = 5 WHERE isFavorite = 1")
                db.execSQL("ALTER TABLE review_logs ADD COLUMN elapsedMs INTEGER NOT NULL DEFAULT 0")
            }
        }

        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                insertGuide(db)
                addMemoryPlan(db)
            }
        }

        fun get(context: Context): KeduDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KeduDatabase::class.java,
                    "kedu.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .addCallback(SeedCallback)
                    .build()
                    .also { INSTANCE = it }
            }

        /** 首次创建数据库时写入默认数据 */
        private object SeedCallback : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                insertGuide(db)
                addMemoryPlan(db)
                val now = System.currentTimeMillis()
                db.execSQL(
                    "INSERT INTO plans (name, intervals, isDefault, createdAt, isTemplate) " +
                        "VALUES ('标准曲线', '1,2,4,7,15,30', 0, $now, 1)",
                )
                db.execSQL(
                    "INSERT INTO plans (name, intervals, isDefault, createdAt, isTemplate) " +
                        "VALUES ('密集记忆', '1,2,3,5,8,13,21', 0, $now, 1)",
                )
                db.execSQL(
                    "INSERT INTO plans (name, intervals, isDefault, createdAt, isTemplate) " +
                        "VALUES ('长期巩固', '2,7,15,30,60,120', 0, $now, 1)",
                )
            }
        }
    }
}
