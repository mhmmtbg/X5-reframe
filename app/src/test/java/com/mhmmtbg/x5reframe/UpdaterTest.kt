package com.mhmmtbg.x5reframe

import com.mhmmtbg.x5reframe.update.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdaterTest {
    @Test fun parsesVersionLine() {
        val i = Updater.parse("49 5.0.0\n")!!
        assertEquals(49L, i.code); assertEquals("5.0.0", i.name)
    }

    @Test fun rejectsHtml() { assertNull(Updater.parse("<html>404</html>")); assertNull(Updater.parse("")) }
}
