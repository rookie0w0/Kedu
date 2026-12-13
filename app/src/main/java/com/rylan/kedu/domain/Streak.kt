package com.rylan.kedu.domain

import java.util.Calendar

/**
 * 复习统计：连续天数、累计天数、今日已复习。
 *
 * 只依赖「有复习记录的日期集合」，不关心具体卡片的复习内容。
 */
object Streak {

    /** 把时间戳折成 20261213 这样的日期整数 */
    fun dayKeyOf(timeMs: Long): Int {
        val c = Calendar.getInstance().apply { timeInMillis = timeMs }
        val y = c.get(Calendar.YEAR)
        val m = c.get(Calendar.MONTH) + 1
        val d = c.get(Calendar.DAY_OF_MONTH)
        return y * 10000 + m * 100 + d
    }

    fun todayKey(now: Long = System.currentTimeMillis()): Int = dayKeyOf(now)

    /** 日期整数往前推一天，处理跨月跨年 */
    private fun minusOneDay(dayKey: Int): Int {
        val c = Calendar.getInstance().apply {
            set(dayKey / 10000, dayKey / 100 % 100 - 1, dayKey % 100)
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return c.get(Calendar.YEAR) * 10000 +
            (c.get(Calendar.MONTH) + 1) * 100 +
            c.get(Calendar.DAY_OF_MONTH)
    }

    /**
     * 计算连续复习天数。
     *
     * 规则：
     * - 今天有记录 → 从今天往前数
     * - 今天没记录但昨天有 → 从昨天往前数（保护当天还没开始复习的情况，
     *   否则每天凌晨打开 App 都会看到「连续 0 天」，体验很差）
     * - 今天和昨天都没有 → 0
     */
    fun current(days: Set<Int>, now: Long = System.currentTimeMillis()): Int {
        if (days.isEmpty()) return 0
        val today = todayKey(now)
        val yesterday = minusOneDay(today)

        var cursor = when {
            days.contains(today) -> today
            days.contains(yesterday) -> yesterday
            else -> return 0
        }

        var count = 0
        while (days.contains(cursor)) {
            count++
            cursor = minusOneDay(cursor)
        }
        return count
    }

    /** 历史最长连续天数 */
    fun longest(days: Set<Int>): Int {
        if (days.isEmpty()) return 0
        val sorted = days.sorted()
        var best = 1
        var run = 1
        for (i in 1 until sorted.size) {
            if (sorted[i] == nextDay(sorted[i - 1])) {
                run++
                best = maxOf(best, run)
            } else if (sorted[i] != sorted[i - 1]) {
                run = 1
            }
        }
        return best
    }

    private fun nextDay(dayKey: Int): Int {
        val c = Calendar.getInstance().apply {
            set(dayKey / 10000, dayKey / 100 % 100 - 1, dayKey % 100)
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return c.get(Calendar.YEAR) * 10000 +
            (c.get(Calendar.MONTH) + 1) * 100 +
            c.get(Calendar.DAY_OF_MONTH)
    }
}
