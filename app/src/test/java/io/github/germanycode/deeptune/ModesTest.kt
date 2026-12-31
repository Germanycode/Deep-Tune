package io.github.germanycode.deeptune

import org.junit.Assert.assertEquals
import org.junit.Test

class ModesTest {
    @Test fun subfolderNamedAfterTheMode() {
        val dirs = listOf("Nhac hoc", "Ngủ", "Deep Work", "Thiền buổi tối", "Thư giãn", "light", "Linh tinh")
        assertEquals(
            listOf("dir:Deep Work", "dir:Nhac hoc", "dir:light", "dir:Thư giãn", "dir:Thiền buổi tối", "dir:Ngủ"),
            listOf("deep", "learn", "light", "relax", "med", "sleep").map { Modes.groupFor(it, dirs) }
        )
        assertEquals("all", Modes.groupFor("deep", listOf("Deep Sleep", "Highlight")))
        assertEquals("all", Modes.groupFor("light", listOf("Highlight")))
        assertEquals("dir:Deep Sleep", Modes.groupFor("sleep", listOf("Deep Sleep", "Deep Work")))
        assertEquals("all", Modes.groupFor("sleep", listOf("")))
    }
}
