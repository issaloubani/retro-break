package com.github.issaloubani.retrobreak

import com.intellij.openapi.components.BaseState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.SimplePersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.BoundConfigurable
import com.intellij.ui.components.JBTextField
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.bindText
import com.intellij.ui.dsl.builder.panel
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent

/** NES pad buttons; [jsnesIndex] is jsnes.Controller.BUTTON_*, [defaultKey] a browser keyCode. */
enum class NesButton(val label: String, val jsnesIndex: Int, val defaultKey: Int) {
    A("A", 0, KeyEvent.VK_X), B("B", 1, KeyEvent.VK_Z), SELECT("Select", 2, KeyEvent.VK_SPACE), START("Start", 3, 13),
    UP("Up", 4, KeyEvent.VK_UP), DOWN("Down", 5, KeyEvent.VK_DOWN), LEFT("Left", 6, KeyEvent.VK_LEFT), RIGHT("Right", 7, KeyEvent.VK_RIGHT),
}

/** Browser keyCodes match AWT key codes for letters, digits, arrows, Space and Esc; Enter differs (13 vs 10). */
internal fun awtToBrowserKey(awt: Int) = if (awt == KeyEvent.VK_ENTER) 13 else awt
internal fun browserKeyLabel(code: Int): String = KeyEvent.getKeyText(if (code == 13) KeyEvent.VK_ENTER else code)

@Service
@State(name = "RetroBreakSettings", storages = [Storage("retroBreak.xml")])
class RetroBreakSettings : SimplePersistentStateComponent<RetroBreakSettings.Settings>(Settings()) {
    class Settings : BaseState() {
        var gamesFolder by string()
        var recent by list<String>()
        var keys by map<String, Int>()
        var crtEffect by property(true)
        var gameKeysFirst by property(true)
    }

    fun key(button: NesButton): Int = state.keys[button.name] ?: button.defaultKey

    fun setKey(button: NesButton, code: Int) {
        if (code == button.defaultKey) state.keys.remove(button.name) else state.keys[button.name] = code
        state.intIncrementModificationCount()
    }

    fun addRecent(path: String) {
        state.recent.remove(path)
        state.recent.add(0, path)
        while (state.recent.size > MAX_RECENT) state.recent.removeAt(state.recent.lastIndex)
        state.intIncrementModificationCount()
    }

    /** What the game page loads: {"crt": true, "keys": {"A": {"code": 88, "label": "X"}, ...}}. */
    fun configJson(): String = "{\"crt\":${state.crtEffect},\"keys\":" + NesButton.entries.joinToString(",", "{", "}") {
        val code = key(it)
        "\"${it.name}\":{\"code\":$code,\"label\":\"${browserKeyLabel(code).replace("\\", "\\\\").replace("\"", "\\\"")}\"}"
    } + "}"

    companion object {
        private const val MAX_RECENT = 12
        fun get(): RetroBreakSettings = service()
    }
}

/** Settings | Tools | Retro Break: games folder and the keyboard map. */
class RetroBreakConfigurable : BoundConfigurable("Retro Break") {
    override fun createPanel() = panel {
        val settings = RetroBreakSettings.get()
        row("Games folder:") {
            textFieldWithBrowseButton("Pick Your Games Folder", null, FileChooserDescriptorFactory.createSingleFolderDescriptor())
                .bindText({ settings.state.gamesFolder.orEmpty() }, { settings.state.gamesFolder = it.ifBlank { null } })
                .align(AlignX.FILL)
                .comment("Every .nes file in this folder shows up in the Retro Break library.")
        }
        row {
            checkBox("CRT effect: scanlines and a soft vignette over the game")
                .bindSelected({ settings.state.crtEffect }, { settings.state.crtEffect = it })
        }
        row {
            checkBox("Game keys win over IDE shortcuts while the game is focused")
                .bindSelected({ settings.state.gameKeysFirst }, { settings.state.gameKeysFirst = it })
                .comment("Keeps F5, F9 and the NES buttons in the game even if your keymap uses them. Ctrl, Alt and Tab always reach the IDE.")
        }
        group("Controls") {
            row { comment("Click a field, then press the key you want. Ctrl, Alt and Esc stay with the IDE and the pause menu.") }
            for (button in NesButton.entries) {
                val field = KeyField()
                row("${button.label}:") {
                    cell(field)
                        .onReset { field.code = settings.key(button) }
                        .onIsModified { field.code != settings.key(button) }
                        .onApply { settings.setKey(button, field.code) }
                    link("Default") { field.code = button.defaultKey }
                }
            }
        }
    }
}

/** Read-only field that records the next key pressed in it. */
private class KeyField : JBTextField(10) {
    var code = 0
        set(value) {
            field = value
            text = browserKeyLabel(value)
        }

    init {
        isEditable = false
        addKeyListener(object : KeyAdapter() {
            override fun keyPressed(e: KeyEvent) {
                if (e.keyCode in setOf(KeyEvent.VK_TAB, KeyEvent.VK_ESCAPE, KeyEvent.VK_CONTROL, KeyEvent.VK_ALT, KeyEvent.VK_META)) return
                code = awtToBrowserKey(e.keyCode)
                e.consume()
            }
        })
    }
}
