package com.mhmmtbg.x5reframe

import com.mhmmtbg.x5reframe.ui.timeAgo
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeAgoTest {
    @Test fun turkish() {
        val n = 1_800_000_000_000L; val m = 60_000L
        assertEquals("az önce", timeAgo(n - 5_000, n))
        assertEquals("5 dk önce", timeAgo(n - 5 * m, n))
        assertEquals("3 saat önce", timeAgo(n - 190 * m, n))
        assertEquals("dün", timeAgo(n - 30 * 60 * m, n))
        assertEquals("4 gün önce", timeAgo(n - 4 * 1440 * m, n))
    }
}
