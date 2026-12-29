package io.github.veyronsakai.editormcptools.selection

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import io.github.veyronsakai.editormcptools.folding.LineRange
import io.github.veyronsakai.editormcptools.toolsets.toJson
import java.nio.file.Path

class EditorSelectionTest : BasePlatformTestCase() {
    fun `test part of a line`() {
        assertEquals(listOf(LineRange(2, 2)), read("one\nt<selection>wo</selection>\nthree").selectedLines)
    }

    fun `test whole lines do not include the next line`() {
        assertEquals(listOf(LineRange(1, 2)), read("<selection>one\ntwo\n<caret></selection>three").selectedLines)
    }

    fun `test no selection returns the line of the caret`() {
        val selection = read("one\ntwo\nth<caret>ree")
        assertEquals(3, selection.caretLine)
        assertEmpty(selection.selectedLines)
    }

    fun `test multiple carets`() {
        val selection = read("<selection>one<caret></selection>\ntwo\n<selection>three<caret></selection>")
        assertEquals(listOf(LineRange(1, 1), LineRange(3, 3)), selection.selectedLines)
    }

    fun `test json of a selection has neither the code nor the caret`() {
        val json = toJson(read("<selection>one\ntwo<caret></selection>"), Path.of("/project")).toString()
        assertTrue(json, json.endsWith("""a.txt","selectedLines":["1-2"]}"""))
    }

    fun `test json without a selection has the caret`() {
        val json = toJson(read("one\nt<caret>wo"), Path.of("/project")).toString()
        assertTrue(json, json.endsWith("""a.txt","caretLine":2}"""))
    }

    private fun read(text: String): EditorSelection {
        myFixture.configureByText("a.txt", text)
        return EditorSelection.of(myFixture.editor)!!
    }
}
