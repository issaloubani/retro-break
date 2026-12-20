package com.github.issaloubani.retrobreak

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.DumbAwareAction

/** Tools | Take a Retro Break…: pick a .nes file anywhere on disk and open it in a game tab. */
class OpenRomAction : DumbAwareAction() {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabled = e.project != null
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val descriptor = FileChooserDescriptorFactory.createSingleFileDescriptor("nes").withTitle("Pick a NES Game")
        FileChooser.chooseFile(descriptor, project, null) { FileEditorManager.getInstance(project).openFile(it, true) }
    }
}
