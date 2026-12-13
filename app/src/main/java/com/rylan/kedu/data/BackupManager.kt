package com.rylan.kedu.data

import android.content.Context
import androidx.room.withTransaction
import android.net.Uri
import android.util.Base64
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * 备份与恢复。
 *
 * 备份文件是一个 JSON，包含全部标签、计划、卡片、内容块、挖空。
 * 图片随卡片导出，恢复时生成新文件名并保留胶带坐标。
 */
object BackupManager {

    private const val VERSION = 3

    suspend fun export(context: Context, uri: Uri, repo: KeduRepository): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cards = repo.allCardsOnce()
                val tags = repo.allTagsOnce()
                val plans = repo.allPlansOnce()

                val ids = cards.mapTo(mutableSetOf()) { it.id }
                val logs = repo.logs().filter { it.cardId in ids }
                val root = JSONObject().apply {
                    put("reviews", JSONArray().apply {
                        logs.forEach { l ->
                            put(JSONArray().put(l.cardId).put(l.rating).put(l.dayKey).put(l.reviewedAt))
                        }
                    })
                    put("version", VERSION)
                    put("exportedAt", System.currentTimeMillis())
                    put("plans", JSONArray().apply {
                        plans.forEach { p ->
                            put(JSONObject().apply {
                                put("id", p.id)
                                put("name", p.name)
                                put("intervals", p.intervals)
                                put("isDefault", p.isDefault)
                                put("isTemplate", p.isTemplate)
                                put("paused", p.paused)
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
                                put("parentId", t.parentId ?: JSONObject.NULL)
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
                                            put("formatting", b.formatting)
                                            if (b.type == BlockType.IMAGE && b.content.isNotEmpty()) {
                                                val name = UUID.fromString(b.content.substringBefore('\n')).toString()
                                                val file = File(context.filesDir, "pictures/$name")
                                                put("picture", Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
                                            }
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

                require(root.optInt("version") in 1..VERSION && root.has("cards") && root.has("plans") && root.has("tags")) {
                    "无法识别备份，请检查文件和版本"
                }
                val old = db.blockDao().pictures()
                val added = mutableListOf<File>()
                val restored = try {
                    db.withTransaction {
                        db.reviewLogDao().clearAll()
                        db.cardDao().clearAll()
                        db.tagDao().clearAll()
                        db.planDao().clearAll()
                        // 计划
                        val plansArr = root.getJSONArray("plans")
                        for (i in 0 until plansArr.length()) {
                            val o = plansArr.getJSONObject(i)
                            db.planDao().insertAll(
                                listOf(
                                    Plan(
                                        id = o.getLong("id"),
                                        name = o.getString("name"),
                                        intervals = o.optString("intervals", "1,2,4,7,15,30"),
                                        isDefault = o.optBoolean("isDefault", false),
                                        isTemplate = o.optBoolean("isTemplate", when (o.getLong("id")) {
                                            1L -> o.getString("name") == "标准曲线"
                                            2L -> o.getString("name") == "密集记忆"
                                            3L -> o.getString("name") == "长期巩固"
                                            else -> false
                                        }),
                                        paused = o.optBoolean("paused"),
                                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                                    ),
                                ),
                            )
                        }

                        // 标签
                        val tagsArr = root.getJSONArray("tags")
                        for (i in 0 until tagsArr.length()) {
                            val o = tagsArr.getJSONObject(i)
                            db.tagDao().insertAll(
                                listOf(
                                    Tag(
                                        id = o.getLong("id"),
                                        name = o.getString("name"),
                                        parentId = if (o.isNull("parentId")) null else o.getLong("parentId"),
                                        colorIndex = o.optInt("colorIndex", 0),
                                        defaultPlanId = if (o.isNull("defaultPlanId")) null
                                        else o.getLong("defaultPlanId"),
                                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                                    ),
                                ),
                            )
                        }

                        // 卡片 + 块 + 挖空
                        val cardsArr = root.getJSONArray("cards")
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
                                var content = bo.optString("content", "")
                                if (type == BlockType.IMAGE && bo.has("picture")) {
                                    val dir = File(context.filesDir, "pictures").apply { mkdirs() }
                                    val file = File(dir, UUID.randomUUID().toString())
                                    added.add(file)
                                    file.writeBytes(Base64.decode(bo.getString("picture"), Base64.DEFAULT))
                                    content = file.name + "\n" + content.substringAfter('\n', "[]")
                                }
                                val blockId = db.blockDao().insert(
                                    Block(
                                        cardId = cardId,
                                        type = type,
                                        content = content,
                                        formatting = bo.optString("formatting", ""),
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
                        val logs = root.optJSONArray("reviews") ?: JSONArray()
                        for (i in 0 until logs.length()) {
                            val row = logs.getJSONArray(i)
                            db.reviewLogDao().insert(ReviewLog(cardId = row.getLong(0), rating = row.getString(1),
                                dayKey = row.getInt(2), reviewedAt = row.getLong(3)))
                        }
                        count
                    }
                } catch (e: Exception) {
                    added.forEach { it.delete() }
                    throw e
                }
                val retained = db.blockDao().pictures().map { it.substringBefore('\n') }.toSet()
                old.map { it.substringBefore('\n') }.filterNot(retained::contains).forEach { name ->
                    if (runCatching { UUID.fromString(name).toString() }.getOrNull() == name)
                        File(context.filesDir, "pictures/$name").delete()
                }
                restored
            }
        }

    /** 生成备份文件名，如 kedu-backup-20261213-1945.json */
    fun suggestFileName(): String {
        val now = java.util.Calendar.getInstance()
        val fmt = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
        return "kedu-backup-${fmt.format(now.time)}.json"
    }
}
