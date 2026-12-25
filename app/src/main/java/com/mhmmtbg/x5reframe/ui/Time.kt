package com.mhmmtbg.x5reframe.ui

import java.text.SimpleDateFormat
import java.util.Locale

/** "az önce", "5 dk önce", "3 saat önce", "dün", "4 gün önce", "12 Eki 2026": cihazın dilinden bağımsız Türkçe. */
fun timeAgo(then: Long, now: Long = System.currentTimeMillis()): String {
    val min = (now - then) / 60_000
    return when {
        min < 1 -> "az önce"
        min < 60 -> "$min dk önce"
        min < 24 * 60 -> "${min / 60} saat önce"
        min < 48 * 60 -> "dün"
        min < 7 * 24 * 60 -> "${min / 1440} gün önce"
        else -> SimpleDateFormat("d MMM yyyy", Locale("tr")).format(then)
    }
}
