package com.example.shiguang

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

@androidx.annotation.Keep
enum class Kind(val label: String) { TODO("待办"), CLASS("课程"), EXAM("考试"), CREDIT("学分") }
val repeats = listOf("不重复", "每天", "每周", "每月")
val priorities = listOf("无", "低", "中", "高")
val weekdays = "一二三四五六日"
fun LocalDate.monday(): LocalDate = minusDays(dayOfWeek.value - 1L)
fun LocalDate.short() = "${monthValue}月${dayOfMonth}日"
fun Double.pretty() = toString().removeSuffix(".0")

data class Entry(
    val kind: Kind, val day: LocalDate, val title: String = "",
    val id: String = UUID.randomUUID().toString(), val time: String = "",
    val end: String = "", val place: String = "", val note: String = "",
    val done: Boolean = false, val priority: Int = 0, val repeat: Int = 0,
    val parent: String = "", val weeks: Int = 16, val interval: Int = 1,
    val credits: Double = 0.0, val term: String = ""
) : java.io.Serializable {
    fun occurs(date: LocalDate): Boolean {
        if (kind == Kind.CREDIT) return false
        if (kind != Kind.CLASS) return day == date
        val n = ChronoUnit.DAYS.between(day,date)
        return n >= 0 && n < weeks*7 && n % (interval*7) == 0L
    }
    fun conflict(other: Entry): Boolean {
        if (id == other.id || kind !in timed || other.kind !in timed) return false
        if (time >= other.end || end <= other.time) return false
        return (0 until (if (kind == Kind.CLASS) weeks else 1) step interval)
            .any { other.occurs(day.plusWeeks(it.toLong())) }
    }
    fun validation(): String? = when {
        title.isBlank() -> "请填写名称"
        kind in timed && (time.isEmpty() || end.isEmpty() || end <= time) -> "结束时间需晚于开始时间"
        kind == Kind.CLASS && weeks !in 1..52 -> "课程持续周数应为 1 至 52"
        kind == Kind.CREDIT && !(credits > 0 && credits <= 999) -> "请输入大于 0 且不超过 999 的学分"
        else -> null
    }
}
val timed = setOf(Kind.CLASS, Kind.EXAM)
fun List<Entry>.toggle(item: Entry): List<Entry> {
    val changed = map { if (it.id == item.id) item.copy(done = !it.done) else it }
    if (item.kind != Kind.TODO || item.repeat == 0) return changed
    if (item.done) return changed.filterNot { it.parent == item.id && !it.done }
    if (any { it.parent == item.id }) return changed
    val next = when (item.repeat) {
        1 -> item.day.plusDays(1)
        2 -> item.day.plusWeeks(1)
        else -> item.day.plusMonths(1)
    }
    return changed + item.copy(id = UUID.randomUUID().toString(), day = next, parent = item.id)
}
fun List<Entry>.rate() = if (isEmpty()) "—" else "${(count { it.done } * 100.0 / size + 0.5).toInt()}%"
fun List<Entry>.total(earned: Boolean) = filter { it.kind == Kind.CREDIT && it.done == earned }
    .sumOf { it.credits.toBigDecimal() }.stripTrailingZeros().toPlainString()



