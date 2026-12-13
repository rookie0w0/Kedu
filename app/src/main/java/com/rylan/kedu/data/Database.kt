package com.rylan.kedu.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase

class Converters {
    @TypeConverter
    fun blockTypeToString(type: BlockType): String = type.name

    @TypeConverter
    fun stringToBlockType(value: String): BlockType =
        runCatching { BlockType.valueOf(value) }.getOrDefault(BlockType.TEXT)
}

@Database(
    entities = [Card::class, Block::class, Cloze::class, Tag::class, Plan::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class KeduDatabase : RoomDatabase() {

    abstract fun cardDao(): CardDao
    abstract fun blockDao(): BlockDao
    abstract fun clozeDao(): ClozeDao
    abstract fun tagDao(): TagDao
    abstract fun planDao(): PlanDao

    companion object {
        @Volatile
        private var INSTANCE: KeduDatabase? = null

        fun get(context: Context): KeduDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KeduDatabase::class.java,
                    "kedu.db",
                )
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
