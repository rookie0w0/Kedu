package com.rylan.kedu.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * 备份与恢复。
 *
 * 备份文件是一个 JSON，包含全部标签、计划、卡片、内容块、挖空。
 * 图片等二进制资源暂不打包（当前版本图片块只存路径）。
 */
object BackupManager {

    private const val VERSION = 1

    suspend fun export(context: Context, uri: Uri, repo: KeduRepository): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cards = repo.allCardsOnce()
                val tags = repo.allTagsOnce()
                val plans = repo.allPlansOnce()

                val root = JSONObject().apply {
                    put("version", VERSION)
                    put("exportedAt", System.currentTimeMillis())
                    put("plans", JSONArray().apply {
                        plans.forEach { p ->
                            put(JSONObject().apply {
                                put("id", p.id)
                                put("name", p.name)
                                put("intervals", p.intervals)
                                put("isDefault", p.isDefault)
                                put("createdAt", p.createdAt)
                            })
                        }
                    })
                    put("tags", JSONArray().apply {
                        tags.forEach { t ->
                            put(JSONObject().apply {
                                put("id", t.id)
                                put("name", t.name)
                                put("colorIndex", t.colorIndex)
                                put("defaultPlanId", t.defaultPlanId ?: JSONObject.NULL)
                                put("createdAt", t.createdAt)
                            })
                        }
                    })
                    put("cards", JSONArray().apply {
                        cards.forEach { c ->
                            val detail = repo.loadDetail(c.id)
                            val blocks = detail?.blocks ?: emptyList()
                            val clozes = detail?.clozes ?: emptyList()
                            put(JSONObject().apply {
                                put("id", c.id)
                                put("title", c.title)
                                put("tagId", c.tagId ?: JSONObject.NULL)
                                put("planId", c.planId ?: JSONObject.NULL)
                                put("isFavorite", c.isFavorite)
                                put("currentStage", c.currentStage)
                                put("reviewCount", c.reviewCount)
                                put("nextReviewAt", c.nextReviewAt ?: JSONObject.NULL)
                                put("lastReviewedAt", c.lastReviewedAt ?: JSONObject.NULL)
                                put("createdAt", c.createdAt)
                                put("blocks", JSONArray().apply {
                                    blocks.forEach { b ->
                                        put(JSONObject().apply {
                                            put("type", b.type.name)
                                            put("content", b.content)
                                            put("orderIndex", b.orderIndex)
                                            put("clozes", JSONArray().apply {
                                                clozes.filter { it.blockId == b.id }.forEach { cl ->
                                                    put(JSONObject().apply {
                                                        put("start", cl.startIndex)
                                                        put("end", cl.endIndex)
                                                    })
                                                }
                                            })
                                        })
                                    }
                                })
                            })
                        }
                    })
                }

                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                } ?: error("无法打开输出文件")

                cards.size
            }
        }

    /** 导入：清空现有数据后写入备份内容。返回恢复的卡片数。 */
    suspend fun import(context: Context, uri: Uri, db: KeduDatabase): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.readBytes().toString(Charsets.UTF_8)
                } ?: error("无法读取文件")

                val root = JSONObject(text)

                db.clearAllTables()

                // 计划
                val plansArr = root.optJSONArray("plans") ?: JSONArray()
                for (i in 0 until plansArr.length()) {
                    val o = plansArr.getJSONObject(i)
                    db.planDao().insertAll(
                        listOf(
                            Plan(
                                id = o.getLong("id"),
                                name = o.getString("name"),
                                intervals = o.optString("intervals", "1,2,4,7,15,30"),
                                isDefault = o.optBoolean("isDefault", false),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            ),
                        ),
                    )
                }

                // 标签
                val tagsArr = root.optJSONArray("tags") ?: JSONArray()
                for (i in 0 until tagsArr.length()) {
                    val o = tagsArr.getJSONObject(i)
                    db.tagDao().insertAll(
                        listOf(
                            Tag(
                                id = o.getLong("id"),
                                name = o.getString("name"),
                                colorIndex = o.optInt("colorIndex", 0),
                                defaultPlanId = if (o.isNull("defaultPlanId")) null
                                else o.getLong("defaultPlanId"),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            ),
                        ),
                    )
                }

                // 卡片 + 块 + 挖空
                val cardsArr = root.optJSONArray("cards") ?: JSONArray()
                var count = 0
                for (i in 0 until cardsArr.length()) {
                    val o = cardsArr.getJSONObject(i)
                    val cardId = o.getLong("id")
                    db.cardDao().insertAll(
                        listOf(
                            Card(
                                id = cardId,
                                title = o.getString("title"),
                                tagId = if (o.isNull("tagId")) null else o.getLong("tagId"),
                                planId = if (o.isNull("planId")) null else o.getLong("planId"),
                                isFavorite = o.optBoolean("isFavorite", false),
                                currentStage = o.optInt("currentStage", 0),
                                reviewCount = o.optInt("reviewCount", 0),
                                nextReviewAt = if (o.isNull("nextReviewAt")) null
                                else o.getLong("nextReviewAt"),
                                lastReviewedAt = if (o.isNull("lastReviewedAt")) null
                                else o.getLong("lastReviewedAt"),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            ),
                        ),
                    )

                    val blocksArr = o.optJSONArray("blocks") ?: JSONArray()
                    for (j in 0 until blocksArr.length()) {
                        val bo = blocksArr.getJSONObject(j)
                        val type = runCatching {
                            BlockType.valueOf(bo.optString("type", "TEXT"))
                        }.getOrDefault(BlockType.TEXT)
                        val blockId = db.blockDao().insert(
                            Block(
                                cardId = cardId,
                                type = type,
                                content = bo.optString("content", ""),
                                orderIndex = bo.optInt("orderIndex", j),
                            ),
                        )
                        val clozesArr = bo.optJSONArray("clozes") ?: JSONArray()
                        for (k in 0 until clozesArr.length()) {
                            val co = clozesArr.getJSONObject(k)
                            db.clozeDao().insertAll(
                                listOf(
                                    Cloze(
                                        blockId = blockId,
                                        startIndex = co.getInt("start"),
                                        endIndex = co.getInt("end"),
                                    ),
                                ),
                            )
                        }
                    }
                    count++
                }
                count
            }
        }

    /** 生成备份文件名，如 kedu-backup-20261213-1945.json */
    fun suggestFileName(): String {
        val now = java.util.Calendar.getInstance()
        val fmt = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
        return "kedu-backup-${fmt.format(now.time)}.json"
    }
}
