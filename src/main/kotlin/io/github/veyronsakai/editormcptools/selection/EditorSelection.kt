package io.github.veyronsakai.editormcptools.selection

import com.intellij.openapi.application.EDT
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import io.github.veyronsakai.editormcptools.folding.LineRange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where the user is in an editor. [selectedLines] is empty if nothing is selected, and has several items with multiple carets. */
data class EditorSelection(val file: VirtualFile, val caretLine: Int, val selectedLines: List<LineRange>) {
    companion object {
        /** Reads the active editor of [project]. Returns null if it is not a text editor of a file. */
        suspend fun ofActiveEditor(project: Project): EditorSelection? = withContext(Dispatchers.EDT) {
            FileEditorManager.getInstance(project).selectedTextEditor?.let(::of)
        }

        /** Must be called on the EDT. */
        fun of(editor: Editor): EditorSelection? {
            val document = editor.document
            val file = FileDocumentManager.getInstance().getFile(document) ?: return null
            val selectedLines = editor.caretModel.allCarets.filter { it.hasSelection() }.sortedBy { it.selectionStart }.map {
                // Selecting whole lines ends at the start of the next line, of which nothing is selected.
                // So the last line is the one of the last selected character, not the one of the end offset.
                LineRange(document.getLineNumber(it.selectionStart) + 1, document.getLineNumber(it.selectionEnd - 1) + 1)
            }
            return EditorSelection(file, editor.caretModel.primaryCaret.logicalPosition.line + 1, selectedLines)
        }
    }
}
