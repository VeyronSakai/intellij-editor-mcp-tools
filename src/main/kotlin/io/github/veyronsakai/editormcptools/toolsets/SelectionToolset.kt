@file:Suppress("FunctionName", "unused")

package io.github.veyronsakai.editormcptools.toolsets

import com.intellij.mcpserver.McpToolset
import com.intellij.mcpserver.annotations.McpDescription
import com.intellij.mcpserver.annotations.McpTool
import com.intellij.mcpserver.mcpFail
import com.intellij.mcpserver.project
import com.intellij.mcpserver.util.projectDirectory
import com.intellij.openapi.vfs.VirtualFile
import io.github.veyronsakai.editormcptools.selection.EditorSelection
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.nio.file.Path

class SelectionToolset : McpToolset {
    @McpTool
    @McpDescription(
        """
        |Returns which lines the user has selected in the active editor of the IDE. Read-only.
        |Use this tool when the user refers to the selected code or lines, e.g. "explain the selection" or "fix this part",
        |then read those lines from the file. The code itself is not returned.
        |Returns JSON: {"filePath": "...", "selectedLines": ["12-15", ...]}, or {"filePath": "...", "caretLine": 12} if nothing is selected.
        |"filePath" is relative to the project root, or absolute if the file is outside of it. Lines are 1-based and inclusive.
        """
    )
    suspend fun editor_get_selection(): String {
        val project = currentCoroutineContext().project
        val selection = EditorSelection.ofActiveEditor(project)
            ?: mcpFail("No file is active in a text editor. Ask the user to open the file and select the code.")
        return toJson(selection, project.projectDirectory)
    }
}

internal fun toJson(selection: EditorSelection, projectDirectory: Path): String = buildJsonObject {
    put("filePath", pathOf(selection.file, projectDirectory))
    // The caret can be outside of the selection, e.g. below it if whole lines are selected, so it would only be misleading
    if (selection.selectedLines.isEmpty()) put("caretLine", selection.caretLine)
    else putJsonArray("selectedLines") { selection.selectedLines.forEach { add(JsonPrimitive(it.toString())) } }
}.toString()

private fun pathOf(file: VirtualFile, projectDirectory: Path): String {
    val path = file.fileSystem.getNioPath(file) ?: return file.path
    return if (path.startsWith(projectDirectory)) projectDirectory.relativize(path).joinToString("/") else path.toString()
}
