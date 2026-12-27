// onFoldInitializationStatusChanged is the only notification of the foldings of Rider's backend.
@file:Suppress("UnstableApiUsage")

package io.github.veyronsakai.editormcptools.folding

import com.intellij.lang.folding.LanguageFolding
import com.intellij.openapi.application.EDT
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.event.EditorFactoryEvent
import com.intellij.openapi.editor.event.EditorFactoryListener
import com.intellij.openapi.editor.ex.FoldingListener
import com.intellij.openapi.editor.ex.FoldingModelEx
import com.intellij.openapi.editor.ex.util.EditorUtil
import com.intellij.openapi.fileTypes.LanguageFileType
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.Key
import com.intellij.openapi.vfs.VirtualFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private enum class BackendFoldings { PENDING, ARRIVING, READY }

private val BACKEND_FOLDINGS = Key.create<MutableStateFlow<BackendFoldings>>("editormcptools.backendFoldings")

/**
 * Records when the foldings of Rider's backend arrive in an editor.
 * This cannot be asked later, so it has to be observed from the creation of the editor.
 */
class BackendFoldingsTracker : EditorFactoryListener {
    override fun editorCreated(event: EditorFactoryEvent) {
        val editor = event.editor
        if (editor.project == null) return
        val foldingModel = editor.foldingModel as? FoldingModelEx ?: return
        val state = MutableStateFlow(BackendFoldings.PENDING)
        editor.putUserData(BACKEND_FOLDINGS, state)

        val disposable = Disposer.newDisposable("BackendFoldingsTracker")
        EditorUtil.disposeWithEditor(editor, disposable)
        foldingModel.addListener(object : FoldingListener {
            override fun onFoldInitializationStatusChanged(initInProgress: Boolean) {
                // Sent just before the batch operation that adds the foldings
                if (state.value == BackendFoldings.PENDING) state.value = BackendFoldings.ARRIVING
            }

            override fun onFoldProcessingEnd() {
                if (state.value == BackendFoldings.ARRIVING) state.value = BackendFoldings.READY
            }
        }, disposable)
    }
}

object FoldingReadiness {
    // Right after the IDE has started, the backend can take more than 10 seconds even for a small solution
    private val BACKEND_TIMEOUT = 30.seconds
    private val BATCH_TIMEOUT = 1.seconds
    private val STABLE_TIMEOUT = 5.seconds
    private val STABLE_FOR = 500.milliseconds
    private val POLL_INTERVAL = 50.milliseconds

    /** Waits until the foldings of [editor] are complete. Returns false if they did not arrive in time. */
    suspend fun await(editor: Editor, file: VirtualFile): Boolean {
        val state = editor.getUserData(BACKEND_FOLDINGS)
        if (state == null || !hasBackendFoldings(file)) {
            awaitStable(editor)
            return true
        }
        withTimeoutOrNull(BACKEND_TIMEOUT) { state.first { it != BackendFoldings.PENDING } } ?: return false
        // No batch operation follows if the file has nothing to fold
        withTimeoutOrNull(BATCH_TIMEOUT) { state.first { it == BackendFoldings.READY } }
        return true
    }

    /**
     * Rider registers placeholder folding builders for the languages whose foldings come from its backend, such as C#.
     * They are recognized by name because this plugin does not depend on Rider.
     */
    private fun hasBackendFoldings(file: VirtualFile): Boolean {
        val language = (file.fileType as? LanguageFileType)?.language ?: return false
        return LanguageFolding.INSTANCE.allForLanguage(language).any { it.javaClass.name.startsWith("com.jetbrains.rider.") }
    }

    private suspend fun awaitStable(editor: Editor) {
        withTimeoutOrNull(STABLE_TIMEOUT) {
            var count = -1
            var stableFor = 0.milliseconds
            while (stableFor < STABLE_FOR) {
                val current = withContext(Dispatchers.EDT) { editor.foldingModel.allFoldRegions.size }
                stableFor = if (current == count) stableFor + POLL_INTERVAL else 0.milliseconds
                count = current
                delay(POLL_INTERVAL)
            }
        }
    }
}
