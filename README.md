# Retro Break

Take a break from the AI world and play old-school NES games inside your JetBrains IDE.

Open a `.nes` file, or use **Tools | Take a Retro Break…**. The game pauses by itself when you click back into
your code.

| Key | NES button |
|---|---|
| Arrows | D-pad |
| X | A |
| Z | B |
| Enter | Start |
| Space | Select |
| Esc | Pause |

Gamepads work too. No games are included: bring your own ROMs, or try free homebrew games.

## Build and run

```
./gradlew runIde        # sandbox IDE with the plugin
./gradlew buildPlugin   # zip in build/distributions
```

`tools/make_rom.py` writes a tiny test game (`python tools/make_rom.py colors.nes`): the screen is blue, green
while a button is held, and red while A is held.

## Credits

Emulation by [JSNES](https://github.com/bfirsh/jsnes), Apache-2.0 (`src/main/resources/web/jsnes-LICENSE.txt`).
