package com.phoneclear.data

import java.util.Locale

fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "0 Б"
    val units = arrayOf("Б", "КБ", "МБ", "ГБ", "ТБ")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return if (unit == 0) "${bytes} Б"
    else String.format(Locale("ru"), if (value >= 100) "%.0f %s" else "%.1f %s", value, units[unit])
}

fun daysWord(days: Long): String {
    val n = days % 100
    val word = when {
        n in 11..14 -> "дней"
        n % 10 == 1L -> "день"
        n % 10 in 2..4 -> "дня"
        else -> "дней"
    }
    return "$days $word"
}
