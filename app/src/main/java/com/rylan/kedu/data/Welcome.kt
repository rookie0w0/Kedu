package com.rylan.kedu.data

import androidx.sqlite.db.SupportSQLiteDatabase

internal const val GUIDE_TITLE = "刻度使用指南 · 做一张会提醒你的卡片"

// Run only inside Room's creation or upgrade transaction. A deleted guide stays deleted.
internal fun insertGuide(db: SupportSQLiteDatabase) {
    val card = db.compileStatement("""
        INSERT INTO cards(title,isFavorite,isDeleted,currentStage,reviewCount,createdAt)
        VALUES (?,0,0,0,0,?)
    """).use {
        it.bindString(1, GUIDE_TITLE)
        it.bindLong(2, System.currentTimeMillis())
        it.executeInsert()
    }
    var index = 0
    fun section(text: String, type: String = "TEXT", answer: String? = null) {
        val block = db.compileStatement("""
            INSERT INTO blocks(cardId,type,content,orderIndex,formatting) VALUES(?,?,?,?,?)
        """).use {
            it.bindLong(1, card)
            it.bindString(2, type)
            it.bindString(3, text)
            it.bindLong(4, (index++).toLong())
            val heading = text.indexOf('\n')
            it.bindString(5, if (type == "TEXT" && heading > 0) "0,$heading,33" else "")
            it.executeInsert()
        }
        if (answer != null) {
            val start = text.indexOf(answer)
            require(start >= 0)
            db.execSQL("INSERT INTO clozes(blockId,startIndex,endIndex) VALUES(?,?,?)",
                arrayOf<Any>(block,start,start+answer.length))
        }
    }
    section("先试一下，下划线里藏着什么？\n水在一个标准大气压下的沸点是 100 ℃。先回想，再点下划线核对答案。", answer="100 ℃")
    section("卡片到期后，去哪里复习？\n点底栏的太阳，进入「今日」。点一张卡单独复习，或点「开始复习」连续练习。", "FLIP")
    section("01   新建一张卡\n点右下角 ＋，先写标题，按下一步输入正文。选中文字，点「挖空」。想做翻面题，点编辑栏的 ＋，选择「翻面问答」。点绿色 ✓ 完成。")
    section("02   给图片贴胶带\n点图片按钮选图，或把截图拖进编辑器。在图片上方选「矩形」，拖过要遮住的答案。切回「浏览」，点胶带就能揭开。")
    section("03   用笔写和画\n图片上的「标注」会保存。要画思维导图，点编辑页的 ⋯ → 手写插入。复习时从 ⋯ 打开「卡面书写」或「草稿」，这些临时笔迹会在退出时清空。")
    section("04   决定下次什么时候看\n点卡片右上角 ⓘ，选择复习计划并保存。复习时先回忆，再按实际情况选「认识」「模糊」或「忘记」。按钮下方是下次间隔，也可以点「更多复习选项」自己选。")
    section("05   整理与备份\n爱心可以标记重点。底栏最右侧的菜单里能管理标签、计划和废纸篓。在「设置与备份导入」中导出备份，换设备或卸载前记得把备份存到应用外。")
    section("这张指南没有复习计划。读完后，可以点 ⓘ 里的垃圾桶把它移到废纸篓。")
}

internal const val MEMORY_NAME = "艾宾浩斯记忆曲线"
// Stages 9–14 retain the previous Kedu example until confirmed.
internal const val MEMORY_STEPS = "立即,30m,12h,1,2,3,5,8,13,21,30,60,90,180"

internal fun addMemoryPlan(db: SupportSQLiteDatabase) {
    // Never repoint old cards or override a user-selected custom default.
    db.execSQL("""UPDATE plans SET isDefault=0 WHERE isTemplate=1 AND isDefault=1
        AND name='标准曲线' AND intervals='1,2,4,7,15,30'""")
    db.execSQL("""INSERT INTO plans(name,intervals,isDefault,isTemplate,paused,createdAt)
        SELECT ?,?,NOT EXISTS(SELECT 1 FROM plans WHERE isDefault=1),1,0,?""",
        arrayOf<Any>(MEMORY_NAME,MEMORY_STEPS,System.currentTimeMillis()))
}
