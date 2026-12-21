package com.github.issaloubani.retrobreak

import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.FileEditorPolicy
import com.intellij.openapi.fileEditor.FileEditorProvider
import com.intellij.openapi.fileEditor.FileEditorState
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.LightVirtualFile
import com.intellij.ui.components.JBLabel
import com.intellij.ui.jcef.JBCefApp
import com.intellij.ui.jcef.JBCefBrowser
import java.beans.PropertyChangeListener
import javax.swing.JComponent
import javax.swing.SwingConstants

/** The library tab's file: one per project, found again instead of opening duplicates. */
class LibraryFile : LightVirtualFile("Retro Break") {
    override fun getFileType() = NesFileType // for the tab icon; the editor is picked by class, not type
}

class LibraryEditorProvider : FileEditorProvider, DumbAware {
    override fun accept(project: Project, file: VirtualFile) = file is LibraryFile
    override fun createEditor(project: Project, file: VirtualFile): FileEditor = LibraryEditor(project, file)
    override fun getEditorTypeId() = "RETRO_BREAK_LIBRARY"
    override fun getPolicy() = FileEditorPolicy.HIDE_DEFAULT_EDITOR
}

/** Finding the file refreshes the disk view, which the IDE forbids on the UI thread: do that first, off it. */
fun openGame(project: Project, file: java.io.File) {
    val app = com.intellij.openapi.application.ApplicationManager.getApplication()
    app.executeOnPooledThread {
        val found = LocalFileSystem.getInstance().refreshAndFindFileByIoFile(file) ?: return@executeOnPooledThread
        app.invokeLater({ FileEditorManager.getInstance(project).openFile(found, true) }, project.disposed)
    }
}

fun openLibrary(project: Project) {
    val manager = FileEditorManager.getInstance(project)
    manager.openFile(manager.openFiles.firstOrNull { it is LibraryFile } ?: LibraryFile(), true)
}

/** The cartridge shelf (web/library.html): games, covers, saves, the CRT switch and the controls. */
private class LibraryEditor(project: Project, private val file: VirtualFile) : UserDataHolderBase(), FileEditor {
    private val browser: JBCefBrowser? = if (JBCefApp.isSupported()) JBCefBrowser.createBuilder().setWindowlessFramerate(60).build() else null
    private val component: JComponent = browser?.component
        ?: JBLabel("Retro Break needs JCEF (the IDE's built-in browser), which this IDE does not have.", SwingConstants.CENTER)

    init {
        browser?.let { b ->
            Disposer.register(this, b)
            b.jbCefClient.addRequestHandler(RetroServer(project, null), b.cefBrowser)
            b.loadURL("$ORIGIN/web/library.html")
        }
    }

    /** Coming back to the tab (after playing, or after Settings) shows new covers, saves and keys. */
    override fun selectNotify() {
        browser?.cefBrowser?.executeJavaScript("window.retroBreak && window.retroBreak.refresh()", "$ORIGIN/web/library.html", 0)
    }

    override fun getComponent() = component
    override fun getPreferredFocusedComponent() = component
    override fun getName() = "Retro Break"
    override fun getFile() = file
    override fun isValid() = true
    override fun isModified() = false
    override fun setState(state: FileEditorState) {}
    override fun addPropertyChangeListener(listener: PropertyChangeListener) {}
    override fun removePropertyChangeListener(listener: PropertyChangeListener) {}
    override fun dispose() {}
}
