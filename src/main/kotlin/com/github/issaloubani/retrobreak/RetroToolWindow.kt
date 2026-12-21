package com.github.issaloubani.retrobreak

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.IconLoader
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.SimpleListCellRenderer
import com.intellij.ui.components.JBList
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.content.ContentFactory
import com.intellij.ui.dsl.builder.Align
import com.intellij.ui.dsl.builder.panel
import java.awt.event.HierarchyEvent
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.io.File
import javax.swing.DefaultListModel

object RetroIcons {
    @JvmField val Cartridge = IconLoader.getIcon("/icons/cartridge.svg", RetroIcons::class.java)
}

/** Right-side launcher: opens the library, or a game straight from the list. */
class RetroToolWindowFactory : ToolWindowFactory, DumbAware {
    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val games = DefaultListModel<Game>()
        val list = JBList(games).apply {
            cellRenderer = SimpleListCellRenderer.create { label, game, _ ->
                label.text = cleanGameName(File(game.path).nameWithoutExtension) + if (game.hasSave) "  ●" else ""
                label.icon = RetroIcons.Cartridge
            }
            emptyText.text = "No games yet: open the library to add some"
            val play = { selectedValue?.let { openGame(project, File(it.path)) } }
            addMouseListener(object : MouseAdapter() {
                override fun mouseClicked(e: MouseEvent) { if (e.clickCount == 2) play() }
            })
            addKeyListener(object : KeyAdapter() {
                override fun keyPressed(e: KeyEvent) { if (e.keyCode == KeyEvent.VK_ENTER) play() }
            })
        }
        val content = panel {
            row { button("Take a Retro Break") { openLibrary(project) } }
            row { comment("Double-click a game to play. ● = saved game.") }
            row { cell(JBScrollPane(list)).align(Align.FILL) }.resizableRow()
        }
        // Hashing ROMs reads files: list them off the UI thread, each time the panel is shown.
        content.addHierarchyListener { e ->
            if (e.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong() != 0L && content.isShowing) {
                ApplicationManager.getApplication().executeOnPooledThread {
                    val found = RetroStore.library()
                    ApplicationManager.getApplication().invokeLater { games.clear(); found.forEach(games::addElement) }
                }
            }
        }
        toolWindow.contentManager.addContent(ContentFactory.getInstance().createContent(content, null, false))
    }
}
