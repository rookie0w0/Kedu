package com.rylan.kedu.domain

import com.rylan.kedu.data.Plan

fun parseMinutes(input: String): List<Int>? {
    val values = input.replace('，', ',').split(',')
    if (values.size > 100) return null
    return values.mapIndexed { index, raw ->
        if (index == 0 && raw.trim() == "立即" && values.size > 1) return@mapIndexed 0
        val token = raw.trim().lowercase().replace("分钟", "m").replace("小时", "h").replace("天", "d")
        val number = token.trimEnd { c -> c in "mhd" }.toIntOrNull() ?: return null
        if (number !in 1..5256000) return null
        val factor = when (token.dropWhile(Char::isDigit)) {
            "m" -> 1
            "h" -> 60
            "d", "" -> 1440
            else -> return null
        }
        if (number > 5256000 / factor) return null
        number * factor
    }
}

val Plan.steps get() = parseMinutes(intervals) ?: listOf(1440)

fun durationLabel(minutes: Int) = when {
    minutes == 0 -> "立即"
    minutes % 1440 == 0 -> "${minutes / 1440} 天"
    minutes % 60 == 0 -> "${minutes / 60} 小时"
    else -> "$minutes 分钟"
}

fun elapsedLabel(minutes:Long) = listOfNotNull(
    (minutes/1440).takeIf {it>0}?.let { "${it}天" },
    (minutes%1440/60).takeIf {it>0}?.let { "${it}小时" },
    (minutes%60).takeIf {it>0}?.let { "${it}分钟" }
).joinToString("")
