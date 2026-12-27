@file:Suppress("FunctionName", "unused")

package io.github.veyronsakai.editormcptools.toolsets

import com.intellij.mcpserver.McpToolset
import com.intellij.mcpserver.annotations.McpDescription
import com.intellij.mcpserver.annotations.McpTool
import com.intellij.mcpserver.mcpFail
import com.intellij.mcpserver.project
import com.intellij.mcpserver.util.resolveInProject
import com.intellij.openapi.vfs.LocalFileSystem
import io.github.veyronsakai.editormcptools.folding.EditorFoldings
import io.github.veyronsakai.editormcptools.folding.FoldingPlan
import io.github.veyronsakai.editormcptools.folding.LineRange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.putJsonArray

private const val FILE_PATH_DESCRIPTION = "Path relative to the project root."

private const val RANGES_FORMAT = "1-based inclusive line ranges, e.g. \"36-53,80-92\"."

class FoldingToolset : McpToolset {
    @McpTool
    @McpDescription(
        """
        |Shows only the given lines of a file in the IDE editor: opens the file, expands the blocks that overlap the lines
        |and folds all others, even inside the same method. To show a whole method, pass all of its lines.
        |The file is not modified. Returns JSON: {"collapsed": ["12-15", ...]}, the line ranges of the folded blocks.
        """
    )
    suspend fun editor_fold_except(
        @McpDescription(FILE_PATH_DESCRIPTION)
        filePath: String,
        @McpDescription("Lines to keep visible: $RANGES_FORMAT")
        keepRanges: String,
    ): String = failOnInvalidRange {
        val keep = parseRequired(keepRanges, "keepRanges")
        val states = foldings(filePath, open = true).apply(keep, scrollTo = keep.minBy { it.start }) { FoldingPlan.foldExcept(it, keep) }
        toJson(states.filter { it.collapsed }, includeExpanded = false)
    }

    @McpTool
    @McpDescription(
        """
        |Folds the blocks that are entirely in the given lines of a file in the IDE editor (opened if needed).
        |Other blocks stay as they are. The file is not modified.
        |Returns JSON: {"collapsed": ["12-15", ...]}, the line ranges of the folded blocks.
        """
    )
    suspend fun editor_fold(
        @McpDescription(FILE_PATH_DESCRIPTION)
        filePath: String,
        @McpDescription("Lines to fold: $RANGES_FORMAT")
        ranges: String,
    ): String = failOnInvalidRange {
        val lines = parseRequired(ranges, "ranges")
        val states = foldings(filePath, open = true).apply(lines) { FoldingPlan.fold(it, lines) }
        if (states.isEmpty()) {
            mcpFail("No foldable block is entirely in lines $ranges. See editor_get_folding with includeExpanded for the blocks.")
        }
        toJson(states.filter { it.collapsed }, includeExpanded = false)
    }

    @McpTool
    @McpDescription(
        """
        |Unfolds the blocks that overlap the given lines, or all blocks, of a file in the IDE editor (opened if needed).
        |The file is not modified. Returns JSON: {"collapsed": ["12-15", ...]}, the line ranges of the blocks still folded in the file.
        """
    )
    suspend fun editor_unfold(
        @McpDescription(FILE_PATH_DESCRIPTION)
        filePath: String,
        @McpDescription("Lines to unfold: $RANGES_FORMAT Default: the whole file.")
        ranges: String = "",
    ): String = failOnInvalidRange {
        val lines = LineRange.parseList(ranges)
        val foldings = foldings(filePath, open = true)
        foldings.apply(lines) { FoldingPlan.unfold(it, lines) }
        toJson(foldings.states(emptyList()).filter { it.collapsed }, includeExpanded = false)
    }

    @McpTool
    @McpDescription(
        """
        |Returns the folded blocks of a file that is open in the IDE editor. Read-only.
        |Returns JSON: {"collapsed": ["12-15", ...], "expanded": [...]}, line ranges; "expanded" only with includeExpanded.
        """
    )
    suspend fun editor_get_folding(
        @McpDescription(FILE_PATH_DESCRIPTION)
        filePath: String,
        @McpDescription("Only blocks that overlap these lines: $RANGES_FORMAT Default: the whole file.")
        ranges: String = "",
        @McpDescription("Also return the blocks that are not folded. Default: false.")
        includeExpanded: Boolean = false,
    ): String = failOnInvalidRange {
        val lines = LineRange.parseList(ranges)
        toJson(foldings(filePath, open = false).states(lines), includeExpanded)
    }

    private suspend fun foldings(filePath: String, open: Boolean): EditorFoldings {
        val project = currentCoroutineContext().project
        val path = project.resolveInProject(filePath)
        val file = withContext(Dispatchers.IO) { LocalFileSystem.getInstance().refreshAndFindFileByNioFile(path) }
        if (file == null || file.isDirectory) mcpFail("File $filePath does not exist.")
        return when (val result = EditorFoldings.of(project, file, open)) {
            is EditorFoldings.Result.Ready -> result.foldings
            EditorFoldings.Result.NoTextEditor -> mcpFail(
                if (open) "$filePath cannot be shown in a text editor." else "$filePath is not open in the editor. Open it first."
            )
            EditorFoldings.Result.NotReady -> mcpFail(
                "The IDE has not finished analyzing $filePath, so its blocks are not known yet and nothing was changed. " +
                    "Try again after a while. If it keeps failing, ask the user to close and reopen the file."
            )
        }
    }

    private fun parseRequired(text: String, name: String): List<LineRange> =
        LineRange.parseList(text).ifEmpty { mcpFail("$name is required, e.g. \"36-53,80-92\".") }

    private inline fun failOnInvalidRange(action: () -> String): String =
        try {
            action()
        }
        catch (e: LineRange.InvalidException) {
            mcpFail(e.message ?: "Invalid line range.")
        }

    private fun toJson(states: List<EditorFoldings.State>, includeExpanded: Boolean): String {
        val (collapsed, expanded) = states.sortedWith(compareBy({ it.lines.start }, { -it.lines.end })).partition { it.collapsed }
        return buildJsonObject {
            putJsonArray("collapsed") { collapsed.forEach { add(JsonPrimitive(it.lines.toString())) } }
            if (includeExpanded) putJsonArray("expanded") { expanded.forEach { add(JsonPrimitive(it.lines.toString())) } }
        }.toString()
    }
}
