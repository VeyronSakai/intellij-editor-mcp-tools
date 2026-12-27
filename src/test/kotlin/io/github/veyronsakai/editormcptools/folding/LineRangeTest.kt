package io.github.veyronsakai.editormcptools.folding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LineRangeTest {
    @Test
    fun `parses ranges and single lines`() {
        assertEquals(listOf(LineRange(36, 53), LineRange(80, 80)), LineRange.parseList(" 36-53, 80 "))
        assertEquals(emptyList<LineRange>(), LineRange.parseList(" "))
    }

    @Test
    fun `rejects invalid ranges`() {
        for (text in listOf("a", "0-3", "5-3", "1-2-3", "-4", "1,,2", "1-99999999999")) {
            assertThrows(text, LineRange.InvalidException::class.java) { LineRange.parseList(text) }
        }
    }
}
