package com.rylan.kedu.data

import android.content.Context
import androidx.room.withTransaction
import android.net.Uri
import android.util.Base64
import java.io.File
import java.util.UUID
import java.util.zip.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * 备份与恢复。
 *
 * ZIP 中的 JSON 保存结构数据，媒体文件逐个读写，兼容旧版纯 JSON。
 * 图片随卡片导出，恢复时生成新文件名并保留胶带坐标。
 */
object BackupManager {

    private const val VERSION = 5

    suspend fun export(context: Context, uri: Uri, repo: KeduRepository): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val media = linkedMapOf<String, File>()
                val cards = repo.allCardsOnce()
                val tags = repo.allTagsOnce()
                val plans = repo.allPlansOnce()

                val ids = cards.mapTo(mutableSetOf()) { it.id }
                val logs = repo.logs().filter { it.cardId in ids }
                val root = JSONObject().apply {
                    put("reviews", JSONArray().apply {
                        logs.forEach { l ->
                            put(JSONArray().put(l.cardId).put(l.rating).put(l.dayKey).put(l.reviewedAt).put(l.elapsedMs))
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
                                put("mark", c.mark)
                                put("folder", c.folder)
                                put("completed", c.completed)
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
                                            if (b.type.hasFile && b.content.isNotEmpty()) {
                                                val name = UUID.fromString(b.content.substringBefore('\n')).toString()
                                                val file = File(context.filesDir, "pictures/$name")
                                                require(file.isFile) { "附件丢失，无法生成完整备份" }
                                                media[name] = file
                                                put("media", name)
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
                    ZipOutputStream(out.buffered()).use { zip ->
                        zip.putNextEntry(ZipEntry("cards.json"))
                        zip.write(root.toString().toByteArray())
                        zip.closeEntry()
                        media.forEach { (name,file) ->
                            zip.putNextEntry(ZipEntry("media/$name"))
                            file.inputStream().use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                } ?: error("无法打开输出文件")

                cards.size
            }
        }

    /** 导入：清空现有数据后写入备份内容。返回恢复的卡片数。 */
    suspend fun import(context: Context, uri: Uri, db: KeduDatabase): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val old = db.blockDao().pictures()
                val added = mutableListOf<File>()
                val restored = try {
                    val media = mutableMapOf<String, File>()
                    val root = readArchive(context, uri, media, added)
                    require(root.optInt("version") in 1..VERSION && root.has("cards") && root.has("plans") && root.has("tags")) {
                        "无法识别备份，请检查文件和版本"
                    }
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
                                        mark = o.optInt("mark", if (o.optBoolean("isFavorite")) 5 else 0).coerceIn(0,7),
                                        folder = o.optString("folder",""),
                                        completed = o.optBoolean("completed"),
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
                                if (type.hasFile && bo.has("media")) {
                                    val imported = requireNotNull(media[bo.getString("media")]) { "备份缺少附件" }
                                    content = imported.name + content.removePrefix(content.substringBefore('\n'))
                                } else if (type == BlockType.IMAGE && bo.has("picture")) {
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
                                dayKey = row.getInt(2), reviewedAt = row.getLong(3), elapsedMs = row.optLong(4, 0)))
                        }
                        count
                    }
                } catch (e: Exception) {
                    added.forEach { it.delete() }
                    throw e
                }
                val retained = db.blockDao().pictures().map { it.substringBefore('\n') }.toSet()
                added.filterNot { it.name in retained }.forEach { it.delete() }
                old.map { it.substringBefore('\n') }.filterNot(retained::contains).forEach { name ->
                    if (runCatching { UUID.fromString(name).toString() }.getOrNull() == name)
                        File(context.filesDir, "pictures/$name").delete()
                }
                restored
            }
        }

    private fun readArchive(context: Context, uri: Uri, media: MutableMap<String, File>,
                            added: MutableList<File>): JSONObject {
        val source = requireNotNull(context.contentResolver.openInputStream(uri))
        source.buffered().use { input ->
            input.mark(4)
            val packed = input.read() == 80 && input.read() == 75
            input.reset()
            if (!packed) return JSONObject(input.reader().readText())
            ZipInputStream(input).use { zip ->
                require(zip.nextEntry?.name == "cards.json") { "不是刻度备份" }
                val root = JSONObject(zip.reader().readText())
                val dir = File(context.filesDir, "pictures").apply { mkdirs() }
                while (true) {
                    val item = zip.nextEntry ?: break
                    require(item.name.startsWith("media/"))
                    val name = UUID.fromString(item.name.removePrefix("media/")).toString()
                    require(name !in media)
                    val target = File(dir, UUID.randomUUID().toString())
                    added.add(target)
                    target.outputStream().use { zip.copyTo(it) }
                    media[name] = target
                }
                return root
            }
        }
    }

    /** 生成可与旧 JSON 区分的备份文件名。 */
    fun suggestFileName(): String {
        val now = java.util.Calendar.getInstance()
        val fmt = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
        return "kedu-backup-${fmt.format(now.time)}.zip"
    }
}
