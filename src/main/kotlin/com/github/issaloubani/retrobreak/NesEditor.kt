package com.github.issaloubani.retrobreak

import com.intellij.icons.AllIcons
import com.intellij.ide.IdeEventQueue
import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.FileEditorPolicy
import com.intellij.openapi.fileEditor.FileEditorProvider
import com.intellij.openapi.fileEditor.FileEditorState
import com.intellij.openapi.fileEditor.impl.EditorTabTitleProvider
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.components.JBLabel
import com.intellij.ui.jcef.JBCefApp
import com.intellij.ui.jcef.JBCefBrowser
import java.awt.KeyboardFocusManager
import java.awt.event.HierarchyEvent
import java.awt.event.KeyEvent
import java.beans.PropertyChangeListener
import javax.swing.JComponent
import javax.swing.SwingConstants
import javax.swing.SwingUtilities

object NesFileType : FileType {
    override fun getName() = "NES ROM"
    override fun getDescription() = "NES game"
    override fun getDefaultExtension() = "nes"
    override fun getIcon() = AllIcons.Actions.Execute
    override fun isBinary() = true
}

/** Game tabs show the clean name; the full file name stays in the tooltip. */
class NesTabTitleProvider : EditorTabTitleProvider, DumbAware {
    override fun getEditorTabTitle(project: Project, file: VirtualFile): String? =
        if (file.extension.equals("nes", ignoreCase = true)) cleanGameName(file.nameWithoutExtension) else null

    override fun getEditorTabTooltipText(project: Project, virtualFile: VirtualFile): String? =
        if (virtualFile.extension.equals("nes", ignoreCase = true)) virtualFile.presentableUrl else null
}

class NesEditorProvider : FileEditorProvider, DumbAware {
    override fun accept(project: Project, file: VirtualFile) = file.extension.equals("nes", ignoreCase = true)
    override fun createEditor(project: Project, file: VirtualFile): FileEditor = NesEditor(project, file)
    override fun getEditorTypeId() = "RETRO_BREAK_EDITOR"
    override fun getPolicy() = FileEditorPolicy.HIDE_DEFAULT_EDITOR
}

/** Plays [file] in a JCEF browser; the page and the emulator come from the plugin's `web/` resources. */
// The IDE repaints off-screen browsers at 30 fps by default; NES games run at 60, so half the frames were never shown.
class NesEditor(project: Project, private val file: VirtualFile) : UserDataHolderBase(), FileEditor {
    private val browser: JBCefBrowser? = if (JBCefApp.isSupported()) JBCefBrowser.createBuilder().setWindowlessFramerate(60).build() else null
    private val component: JComponent = browser?.component
        ?: JBLabel("Retro Break needs JCEF (the IDE's built-in browser), which this IDE does not have.", SwingConstants.CENTER)

    init {
        browser?.let { b ->
            Disposer.register(this, b)
            b.jbCefClient.addRequestHandler(RetroServer(project, file), b.cefBrowser)
            // Pauses when the tab is hidden, e.g. switching to a code tab without clicking the game first.
            b.component.addHierarchyListener { e ->
                if (e.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong() != 0L && !b.component.isShowing) {
                    b.cefBrowser.executeJavaScript("window.retroBreak && window.retroBreak.pause()", b.cefBrowser.url, 0)
                }
            }
            // The IDE's keymap runs before a focused component sees a key, so F9 (Resume Program) or any
            // user-bound key never reached the game. While the game is focused, plain keys and F-keys go
            // straight to it, as the Terminal's "Override IDE shortcuts" does. Ctrl/Alt/Meta and Tab stay with the IDE.
            IdeEventQueue.getInstance().addDispatcher({ e ->
                val owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner
                val take = e is KeyEvent && RetroBreakSettings.get().state.gameKeysFirst &&
                    !e.isControlDown && !e.isAltDown && !e.isMetaDown && e.keyCode != KeyEvent.VK_TAB &&
                    owner != null && SwingUtilities.isDescendingFrom(owner, b.component)
                if (take) owner!!.dispatchEvent(e)
                take
            }, this)
            if (file.isInLocalFileSystem) RetroBreakSettings.get().addRecent(file.path.replace('/', java.io.File.separatorChar))
            b.loadURL("$ORIGIN/web/index.html")
        }
    }

    override fun getComponent() = component
    override fun getPreferredFocusedComponent() = component
    override fun getName() = "Retro Break"
    override fun getFile() = file
    override fun isValid() = file.isValid
    override fun isModified() = false
    override fun setState(state: FileEditorState) {}
    override fun addPropertyChangeListener(listener: PropertyChangeListener) {}
    override fun removePropertyChangeListener(listener: PropertyChangeListener) {}
    override fun dispose() {}
}
