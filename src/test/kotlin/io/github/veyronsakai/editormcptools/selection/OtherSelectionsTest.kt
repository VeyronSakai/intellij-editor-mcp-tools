package io.github.veyronsakai.editormcptools.selection

import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.FileEditorManagerTestCase
import com.intellij.testFramework.PlatformTestUtil
import io.github.veyronsakai.editormcptools.folding.LineRange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.CompletableFuture
import javax.swing.SwingConstants

/** Uses the real editor tabs and splits of the IDE. */
class OtherSelectionsTest : FileEditorManagerTestCase() {
    fun `test selection in a background tab`() {
        open("a.txt")
        select(0, 5)
        open("b.txt")

        assertEquals("b.txt", active().file.name)
        val other = others().single()
        assertEquals("a.txt", other.file.name)
        assertEquals(listOf(LineRange(1, 2)), other.selectedLines)
    }

    fun `test selection in a visible split`() {
        open("a.txt")
        val b = open("b.txt")
        select(0, 1)
        val managerEx = FileEditorManagerEx.getInstanceEx(project)
        val c = file("c.txt")
        managerEx.currentWindow!!.split(SwingConstants.VERTICAL, true, c, true)
        // The editor of the new split is created asynchronously
        PlatformTestUtil.waitWithEventsDispatching("c.txt is not active", { managerEx.selectedTextEditor?.virtualFile == c }, 10)

        assertSameElements(managerEx.selectedFiles.toList(), b, c)
        assertEquals("c.txt", active().file.name)
        val other = others().single()
        assertEquals("b.txt", other.file.name)
    }

    fun `test files without a selection and the active file are not returned`() {
        open("a.txt")
        open("b.txt")
        select(0, 1)
        assertEmpty(others())
    }

    private fun file(name: String): VirtualFile =
        myFixture.findFileInTempDir(name) ?: myFixture.addFileToProject(name, "one\ntwo\nthree").virtualFile

    private fun open(name: String): VirtualFile = file(name).also { manager!!.openFile(it, true) }

    private fun select(start: Int, end: Int) = manager!!.selectedTextEditor!!.selectionModel.setSelection(start, end)

    private fun active() = await { EditorSelection.ofActiveEditor(project) }!!

    private fun others() = await { EditorSelection.ofOtherEditors(project) }

    /** Runs [action] while the test, which is on the EDT, keeps dispatching events. */
    private fun <T> await(action: suspend () -> T): T {
        val scope = CoroutineScope(Dispatchers.Default)
        val future = CompletableFuture<T>()
        scope.launch { runCatching { action() }.fold(future::complete, future::completeExceptionally) }
        try {
            return PlatformTestUtil.waitForFuture(future, 10_000)!!
        }
        finally {
            scope.cancel()
        }
    }
}
