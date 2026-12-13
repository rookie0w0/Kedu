package com.rylan.kedu

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.buildAnnotatedString
import androidx.room.Room
import com.rylan.kedu.data.*
import com.rylan.kedu.domain.TagTree
import com.rylan.kedu.ui.components.*
import com.rylan.kedu.ui.screens.*
import java.io.File
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MaterialsTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    @Test fun stackedFormattingTracksText() {
        var style = changeFormat("", 6, 1, 5, Format.Bold)
        style = changeFormat(style, 6, 2, 4, Format.Italic)
        assertEquals(listOf(Run(1,2,1), Run(2,4,3), Run(4,5,1)), readRuns(style, 6))
        val moved = moveFormat(style, "abcdef", "中文abcdef")
        assertEquals(Run(4,6,3), readRuns(moved,8)[1])
        assertEquals("",changeFormat(moved,8,0,8,Format.Clear))
    }

    @Test fun codeColorsAndComments() {
        val text = "fun run() = 12 // comment"
        val styled = buildAnnotatedString { append(text); decorate(text, "", true, Color.Black) }
        assertEquals(4, styled.spanStyles.map { it.item.color }.distinct().size)
        assertEquals(text, styled.text)
    }

    @Test fun cyclicTagsTerminate() {
        val tree = TagTree(listOf(Tag(1,"A",parentId=2), Tag(2,"B",parentId=1)))
        assertEquals("B / A", tree.path(1))
        assertEquals(setOf(1L,2L), tree.subtree(2))
    }

    @Test fun restoreMediaTreeAndStyles() {
        val db = Room.inMemoryDatabaseBuilder(ctx,KeduDatabase::class.java).build()
        try {
            runBlocking(Dispatchers.IO) {
                val repo = KeduRepository(db,ctx.filesDir)
                val first = repo.createTag("医学", 1)
                val second = repo.createTag("内科", 2, parentId = first)
                val third = repo.createTag("循环", 3, parentId = second)
                val id = repo.createCard("问答",third,null)
                val text = repo.loadDetail(id)!!.blocks.single()
                repo.updateBlock(text.copy(content="心脏",formatting="0,2,1"))
                repo.addCloze(text.id,0,2)
                val old = newMedia(ctx)
                val bytes = ByteArray(100000) { it.toByte() }
                old.writeBytes(bytes)
                repo.addBlock(id,BlockType.ATTACHMENT,old.name+"\napplication/octet-stream\n复习.bin")
                val archive = File(ctx.cacheDir,"materials.zip")
                assertEquals(1, BackupManager.export(ctx,Uri.fromFile(archive),repo).getOrThrow())
                assertEquals(1, BackupManager.import(ctx,Uri.fromFile(archive),db).getOrThrow())
                val detail = repo.loadDetail(id)!!
                val tree = TagTree(repo.allTagsOnce())
                assertEquals("医学 / 内科 / 循环", tree.path(detail.card.tagId))
                assertEquals(3, tree.subtree(first).size)
                assertEquals("0,2,1",detail.blocks.first().formatting)
                assertEquals(2,detail.clozes.single().endIndex)
                val data = detail.blocks.last().content
                assertTrue(data.endsWith("复习.bin"))
                val restored = File(ctx.filesDir,"pictures/"+data.substringBefore('\n'))
                assertFalse(old.exists())
                assertArrayEquals(bytes,restored.readBytes())
                repo.hardDeleteCard(id)
                assertFalse(restored.exists())
            }
        } finally { db.close() }
    }

    @Test fun scanRectifiesAndRejectsInvalidCrop() {
        val input = Bitmap.createBitmap(400,300,Bitmap.Config.ARGB_8888)
        input.eraseColor(android.graphics.Color.RED)
        val crop = listOf(Offset(.25f,.1f), Offset(.75f,.1f), Offset(.8f,.9f), Offset(.2f,.9f))
        val result = straighten(input,crop,true)
        assertEquals(240,result.width)
        val pixel = result.getPixel(100,100)
        assertEquals(android.graphics.Color.red(pixel), android.graphics.Color.green(pixel))
        assertTrue(runCatching { straighten(input,crop.reversed(),false) }.isFailure)
    }

    @Test fun pdfFileRoundTrip() {
        val input = File(ctx.cacheDir, "lecture.pdf")
        // Minimal two-page document. The first page is blue, the second red.
        val pdf = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        fun obj(body: String) {
            offsets.add(pdf.length)
            pdf.append("${offsets.size} 0 obj\n$body\nendobj\n")
        }
        obj("<< /Type /Catalog /Pages 2 0 R >>")
        obj("<< /Type /Pages /Kids [3 0 R 4 0 R] /Count 2 >>")
        for (n in 5..6) obj("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 400] /Resources << >> /Contents $n 0 R >>")
        for (rgb in listOf("0 0 1", "1 0 0")) {
            val paint = "$rgb rg 0 0 300 400 re f\n"
            obj("<< /Length ${paint.length} >>\nstream\n${paint}endstream")
        }
        val xref = pdf.length
        pdf.append("xref\n0 7\n0000000000 65535 f \n")
        offsets.forEach { pdf.append(it.toString().padStart(10,'0') + " 00000 n \n") }
        pdf.append("trailer\n<< /Size 7 /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        input.writeText(pdf.toString())
        val db = Room.inMemoryDatabaseBuilder(ctx,KeduDatabase::class.java).build()
        try {
            runBlocking(Dispatchers.IO) {
                val repo = KeduRepository(db,ctx.filesDir)
                val id = repo.createCard("PDF",null,null)
                val file = newMedia(ctx)
                input.copyTo(file)
                repo.addBlock(id,BlockType.PDF,file.name+"\napplication/pdf\nlecture.pdf")
                val uri = Uri.fromFile(File(ctx.cacheDir,"pdf.zip"))
                assertEquals(1, BackupManager.export(ctx,uri,repo).getOrThrow())
                assertEquals(1, BackupManager.import(ctx,uri,db).getOrThrow())
                val block = repo.loadDetail(id)!!.blocks.last()
                assertEquals(BlockType.PDF, block.type)
                assertArrayEquals(input.readBytes(), File(ctx.filesDir,"pictures/"+block.content.substringBefore('\n')).readBytes())
            }
        } finally { db.close() }
    }

    @Test fun upgradeExistingTagsAndBlocks() {
        val db = Room.inMemoryDatabaseBuilder(ctx,KeduDatabase::class.java).build()
        try {
            runBlocking(Dispatchers.IO) {
                val repo = KeduRepository(db,ctx.filesDir)
                val tag = repo.createTag("已有分组", 2)
                val card = repo.createCard("旧卡片",tag,null)
                val text = repo.loadDetail(card)!!.blocks.single()
                repo.updateBlock(text.copy(content="保留内容"))
                repo.addCloze(text.id,2,4)
                val sql = db.openHelper.writableDatabase
                sql.execSQL("ALTER TABLE tags DROP COLUMN parentId")
                sql.execSQL("ALTER TABLE blocks DROP COLUMN formatting")
                KeduDatabase.MIGRATION_3_4.migrate(sql)
                val after = repo.loadDetail(card)!!
                assertEquals(tag,after.tag!!.id)
                assertNull(after.tag!!.parentId)
                assertEquals("",after.blocks.single().formatting)
                assertEquals("保留内容",after.blocks.single().content)
                assertEquals(2,after.clozes.single().startIndex)
            }
        } finally { db.close() }
    }

    @Test fun legacyJsonImport() {
        val db = Room.inMemoryDatabaseBuilder(ctx,KeduDatabase::class.java).build()
        try {
            runBlocking(Dispatchers.IO) {
                val file = File(ctx.cacheDir,"old-study.json")
                file.writeText("""{"version":2,"plans":[],"tags":[{"id":2,"name":"考试"}],"cards":[{"id":1,"title":"复习","tagId":2,"blocks":[{"type":"IMAGE","content":"old","picture":"AQID"}]}]}""")
                assertEquals(1,BackupManager.import(ctx,Uri.fromFile(file),db).getOrThrow())
                val repo = KeduRepository(db,ctx.filesDir)
                val detail = repo.loadDetail(1)!!
                assertEquals("考试",detail.tag!!.name)
                val name = detail.blocks.single().content.substringBefore('\n')
                assertArrayEquals(byteArrayOf(1,2,3),File(ctx.filesDir,"pictures/$name").readBytes())
                repo.hardDeleteCard(1)
            }
        } finally { db.close() }
    }
}
