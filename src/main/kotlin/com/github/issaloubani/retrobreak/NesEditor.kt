package com.github.issaloubani.retrobreak

import com.intellij.icons.AllIcons
import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.FileEditorPolicy
import com.intellij.openapi.fileEditor.FileEditorProvider
import com.intellij.openapi.fileEditor.FileEditorState
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.components.JBLabel
import com.intellij.ui.jcef.JBCefApp
import com.intellij.ui.jcef.JBCefBrowser
import java.awt.event.HierarchyEvent
import java.beans.PropertyChangeListener
import javax.swing.JComponent
import javax.swing.SwingConstants

object NesFileType : FileType {
    override fun getName() = "NES ROM"
    override fun getDescription() = "NES game"
    override fun getDefaultExtension() = "nes"
    override fun getIcon() = AllIcons.Actions.Execute
    override fun isBinary() = true
}

class NesEditorProvider : FileEditorProvider, DumbAware {
    override fun accept(project: Project, file: VirtualFile) = file.extension.equals("nes", ignoreCase = true)
    override fun createEditor(project: Project, file: VirtualFile): FileEditor = NesEditor(file)
    override fun getEditorTypeId() = "RETRO_BREAK_EDITOR"
    override fun getPolicy() = FileEditorPolicy.HIDE_DEFAULT_EDITOR
}

/** Plays [file] in a JCEF browser; the page and the emulator come from the plugin's `web/` resources. */
class NesEditor(private val file: VirtualFile) : UserDataHolderBase(), FileEditor {
    private val browser: JBCefBrowser? = if (JBCefApp.isSupported()) JBCefBrowser.createBuilder().build() else null
    private val component: JComponent = browser?.component
        ?: JBLabel("Retro Break needs JCEF (the IDE's built-in browser), which this IDE does not have.", SwingConstants.CENTER)

    init {
        browser?.let { b ->
            Disposer.register(this, b)
            b.jbCefClient.addRequestHandler(GameRequestHandler(file), b.cefBrowser)
            // Pauses when the tab is hidden, e.g. switching to a code tab without clicking the game first.
            b.component.addHierarchyListener { e ->
                if (e.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong() != 0L && !b.component.isShowing) {
                    b.cefBrowser.executeJavaScript("window.retroBreak && window.retroBreak.pause()", b.cefBrowser.url, 0)
                }
            }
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
