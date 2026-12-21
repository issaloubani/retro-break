# Retro Break

Take a break from the AI world and play old-school NES games inside your JetBrains IDE.

![Cartridge library](docs/screenshots/01-library.png)

| | |
|---|---|
| ![Boot terminal](docs/screenshots/02-boot-terminal.png) | ![Pause menu](docs/screenshots/07-pause-menu.png) |
| ![Contra](docs/screenshots/03-contra.png) | ![Road Fighter](docs/screenshots/05-road-fighter.png) |

Games shown are the author's own ROMs. No games are included with the plugin.

## Library

**Tools | Take a Retro Break…** opens your game library: a shelf of cartridges, with the selected one spinning
above it. Add games with **Add Game…**, or set a games folder in **Settings | Tools | Retro Break** and every
`.nes` file in it shows up. Opening a `.nes` file directly works too.

Cartridge labels are captured from gameplay: the screen after your first half minute of play, or press **F8**
any time to use the current screen as the label.

Starting a game plays a short boot terminal animation; any key or click skips it.

## Controls

| Key | NES button |
|---|---|
| Arrows | D-pad |
| X | A |
| Z | B |
| Enter | Start |
| Space | Select |

Keys are remappable in **Settings | Tools | Retro Break**. Gamepads work too.

| Key | Action |
|---|---|
| Esc | Pause menu: Resume, Save, Load, Use as label, Restart, Library |
| F5 | Save state |
| F9 | Load state |
| F8 | Use the current screen as the cartridge label |

While the game is focused, game keys take priority over IDE shortcuts, so F5, F9 and the NES buttons stay in the
game even if your keymap uses them (a setting, on by default). Ctrl, Alt and Tab always reach the IDE.

The game pauses by itself when you click back into your code or switch away.

## Saves

- Pausing auto-saves; reopening the game offers to continue (Enter) or start a new game (N).
- F5 / F9 keep one manual save state per game.
- Games with a save battery keep their battery save.

Saves and labels are stored in the IDE config folder under `retro-break`, keyed by a hash of the ROM, so renamed
files keep them.

## Settings

**Settings | Tools | Retro Break**: games folder, CRT effect (scanlines and a soft vignette) on or off, game keys
over IDE shortcuts, and the key map. The CRT effect can also be toggled in the library.

## Games

No games are included, for copyright reasons. Bring your own ROMs, or try free homebrew made for sharing, such as
Alter Ego, Lizard or Nova the Squirrel.

## Build and run

```
./gradlew runIde        # sandbox IDE with the plugin
./gradlew buildPlugin   # zip in build/distributions
```

`tools/make_rom.py` writes a tiny test game (`python tools/make_rom.py colors.nes`): the screen is blue, green
while a button is held, and red while A is held.

## Credits

Emulation by [JSNES](https://github.com/bfirsh/jsnes), Apache-2.0 (`src/main/resources/web/jsnes-LICENSE.txt`).
Pixel font [Press Start 2P](https://fonts.google.com/specimen/Press+Start+2P) by CodeMan38, SIL Open Font License 1.1 (`src/main/resources/web/PressStart2P-OFL.txt`).

## License

MIT, see [LICENSE](LICENSE). Bundled third-party files keep their own licences (above).
