package io.github.veyronsakai.editormcptools.folding

import com.intellij.openapi.application.EDT
import com.intellij.openapi.editor.CustomFoldRegion
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.FoldRegion
import com.intellij.openapi.editor.LogicalPosition
import com.intellij.openapi.editor.ScrollType
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.TextEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The foldings of a file in the editors that show it (more than one if the editor is split). */
class EditorFoldings private constructor(private val editors: List<Editor>) {
    data class State(val lines: LineRange, val collapsed: Boolean)

    /** Applies the plan that [createPlan] makes from the blocks, and returns the resulting state of the planned blocks. */
    suspend fun apply(
        ranges: List<LineRange>,
        scrollTo: LineRange? = null,
        createPlan: (List<Block>) -> FoldingPlan,
    ): List<State> = withContext(Dispatchers.EDT) {
        checkRanges(ranges)
        editors.map { editor ->
            val regions = editor.regions()
            val plan = createPlan(regions.keys.toList())
            // Moves the caret out of the blocks to collapse; otherwise the block with the caret stays expanded
            editor.foldingModel.runBatchFoldingOperation({
                plan.collapse.forEach { regions.getValue(it).isExpanded = false }
                plan.expand.forEach { regions.getValue(it).isExpanded = true }
            }, true, true)
            if (scrollTo != null) {
                editor.scrollingModel.scrollTo(LogicalPosition(scrollTo.start - 1, 0), ScrollType.MAKE_VISIBLE)
            }
            (plan.collapse + plan.expand).mapNotNull { block -> regions.getValue(block).takeIf { it.isValid }?.let { State(block.lines, !it.isExpanded) } }
        }.first()
    }

    /** The state of all blocks that overlap [ranges], or of all blocks if it is empty. */
    suspend fun states(ranges: List<LineRange>): List<State> = withContext(Dispatchers.EDT) {
        checkRanges(ranges)
        editors.first().regions()
            .filterKeys { block -> ranges.isEmpty() || ranges.any(block.lines::overlaps) }
            .map { (block, region) -> State(block.lines, !region.isExpanded) }
    }

    private fun checkRanges(ranges: List<LineRange>) {
        val lineCount = editors.first().document.lineCount
        ranges.find { it.start > lineCount }?.let {
            throw LineRange.InvalidException("Line range $it is outside of the file, which has $lineCount lines.")
        }
    }

    private fun Editor.regions(): Map<Block, FoldRegion> = foldingModel.allFoldRegions
        // Custom regions (e.g. rendered doc comments) and regions that never expand are not blocks the user can open and close
        .filter { it.isValid && it !is CustomFoldRegion && !it.shouldNeverExpand() }
        .associateBy { region ->
            val lines = LineRange(document.getLineNumber(region.startOffset) + 1, document.getLineNumber(region.endOffset) + 1)
            Block(lines, region.startOffset, region.endOffset)
        }

    sealed interface Result {
        class Ready(val foldings: EditorFoldings) : Result
        data object NoTextEditor : Result
        data object NotReady : Result
    }

    companion object {
        /** Opens [file] if [open], without moving the focus, and waits until its foldings are complete. */
        suspend fun of(project: Project, file: VirtualFile, open: Boolean): Result {
            val editors = withContext(Dispatchers.EDT) {
                val manager = FileEditorManager.getInstance(project)
                if (open) manager.openFile(file, false)
                manager.getAllEditors(file).filterIsInstance<TextEditor>().map { it.editor }.distinct()
            }
            if (editors.isEmpty()) return Result.NoTextEditor
            if (!editors.all { FoldingReadiness.await(it, file) }) return Result.NotReady
            return Result.Ready(EditorFoldings(editors))
        }
    }
}
