package com.rylan.kedu.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 标签：卡片的分类 */
@Entity(tableName = "tags")
data class Tag(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** 颜色索引，对应调色板 */
    val colorIndex: Int = 0,
    /** 该标签下的新卡片默认使用的复习计划 */
    val defaultPlanId: Long? = null,
    val parentId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/** 复习计划：一条遗忘曲线时间表，例如 1,2,4,7,15,30 天 */
@Entity(tableName = "plans")
data class Plan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** 复习间隔，纯数字按天计，逗号分隔，如 "1,2,4,7,15,30" */
    val intervals: String = "1,2,4,7,15,30",
    val isDefault: Boolean = false,
    @androidx.room.ColumnInfo(defaultValue = "0") val isTemplate: Boolean = false,
    @androidx.room.ColumnInfo(defaultValue = "0") val paused: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

/** 卡片 */
@Entity(
    tableName = "cards",
    foreignKeys = [
        ForeignKey(
            entity = Tag::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = Plan::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("tagId"), Index("planId"), Index("nextReviewAt")],
)
data class Card(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val tagId: Long? = null,
    val planId: Long? = null,
    val isFavorite: Boolean = false,
    @androidx.room.ColumnInfo(defaultValue = "0") val mark: Int = 0,
    @androidx.room.ColumnInfo(defaultValue = "''") val folder: String = "",
    @androidx.room.ColumnInfo(defaultValue = "0") val completed: Boolean = false,
    val isDeleted: Boolean = false,
    /** 下次复习时间戳；null 表示尚未开始 */
    val nextReviewAt: Long? = null,
    /** 当前处在计划的第几档（0-based） */
    val currentStage: Int = 0,
    /** 累计复习次数 */
    val reviewCount: Int = 0,
    val lastReviewedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/** 内容块类型 */
enum class BlockType {
    TEXT,
    IMAGE,
    CODE,
    MATH,
    DIVIDER,
    FLIP,
    LINK,
    PDF,
    ATTACHMENT,
    SCAN,
}

/** 内容块：卡片由若干块组成 */
@Entity(
    tableName = "blocks",
    foreignKeys = [
        ForeignKey(
            entity = Card::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("cardId")],
)
data class Block(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardId: Long,
    val type: BlockType = BlockType.TEXT,
    /** 文本内容；图片块存本地路径；代码/公式存原文 */
    val content: String = "",
    val orderIndex: Int = 0,
    @androidx.room.ColumnInfo(defaultValue = "''") val formatting: String = "",
)

/** 挖空：记录文本块中被遮挡的字符区间 */
@Entity(
    tableName = "clozes",
    foreignKeys = [
        ForeignKey(
            entity = Block::class,
            parentColumns = ["id"],
            childColumns = ["blockId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("blockId")],
)
data class Cloze(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val blockId: Long,
    /** 起始字符位置（含） */
    val startIndex: Int,
    /** 结束字符位置（不含） */
    val endIndex: Int,
)

/**
 * 复习流水账：每点评一次就写一条。
 *
 * 卡片上只存「最后一次复习时间」，无法算出连续复习天数
 * （比如昨天复习了但今天没复习，单看 lastReviewedAt 区分不出中间断没断）。
 * 所以单独记一行日志。dayKey 存当天的 yyyyMMdd 整数，方便按天去重与比较。
 */
@Entity(
    tableName = "review_logs",
    indices = [Index("dayKey"), Index("cardId")],
)
data class ReviewLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardId: Long,
    /** 评分：AGAIN / HARD / GOOD / EASY */
    val rating: String,
    /** 当天日期，形如 20261213 */
    val dayKey: Int,
    val reviewedAt: Long = System.currentTimeMillis(),
    @androidx.room.ColumnInfo(defaultValue = "0") val elapsedMs: Long = 0,
)

val BlockType.hasFile get() = this == BlockType.IMAGE || this == BlockType.PDF ||
    this == BlockType.ATTACHMENT || this == BlockType.SCAN
