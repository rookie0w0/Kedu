package com.rylan.kedu.domain

fun main() {
    val text = "答：地球。"
    fun shift(after: String) = TextEdit(text, after).relocate(2, 4)
    check(shift("参考答：地球。") == 4 to 6)
    check(shift("地球。") == 0 to 2)
    check(shift("答：火星。") == 2 to 4)
    check(shift("答：。") == null)
    check(shift("答：地球。下一题") == 2 to 4)
    check(shift("答：地球仪。") == 2 to 4)
    check(shift("答：地和球。") == 2 to 5)
    check(shift("🌍答：地球。") == 4 to 6)
    check(nearStroke(5f,5f,0f,0f,10f,10f,1f))
    check(!nearStroke(5f,8f,0f,0f,10f,10f,1f))
    check(!nearStroke(12f,12f,0f,0f,10f,10f,1f))
    check(nearStroke(2f,2f,2f,2f,2f,2f,1f))
    check(nearStroke(4f,3f,10f,0f,0f,0f,3f))
    println("13 annotation checks passed")
}
