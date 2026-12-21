# Third-party notices

Stellar Client includes the following third-party work. Each keeps its own licence.

| What | Where | Licence |
|---|---|---|
| Nunito Sans font | `launcher/src/renderer/fonts/`, `src/main/resources/assets/stellar/font/` | SIL Open Font License 1.1 ([launcher copy](launcher/src/renderer/fonts/OFL-NunitoSans.txt), [mod copy](src/main/resources/assets/stellar/font/ofl_nunito_sans.txt)) |
| Phosphor Icons | `launcher/src/renderer/icons/phosphor/`, `src/main/resources/assets/stellar/textures/gui/icons/`, `tools/ui/icons/` | MIT, © 2023 Phosphor Icons ([licence](launcher/src/renderer/icons/phosphor/LICENSE.txt)) |
| UI sounds | `launcher/src/renderer/sounds/`, `src/main/resources/assets/stellar/sounds/ui/` | CC0 1.0, sources listed in [LICENSES.md](launcher/src/renderer/sounds/LICENSES.md) and [licenses.md](src/main/resources/assets/stellar/sounds/ui/licenses.md) |
| skinview3d | `launcher/src/renderer/vendor/player3d.bundle.js` | MIT, © 2014-2018 Kent Rasmussen, © 2017-2022 Haowei Wen, Sean Boult and contributors |
| three.js | `launcher/src/renderer/vendor/player3d.bundle.js` | MIT, © 2010-2025 three.js authors |
| Electron and Chromium | the installed launcher | MIT and Chromium licences, shipped as `LICENSE.electron.txt` and `LICENSES.chromium.html` in the install folder |
| adm-zip | launcher dependency | MIT |
| electron-updater | launcher dependency | MIT |
| ws | Stellar Social server dependency | MIT |

Minecraft, the game files and libraries the launcher downloads, Fabric, Fabric API and the mods installed from Modrinth are not part of Stellar Client. They are downloaded from their official sources and stay under their own licences and terms.

## MP3 decoder

`src/main/java/com/stellarclient/music/mp3/` is a Java port of [minimp3](https://github.com/lieff/minimp3) by lieff, which is dedicated to the public domain under CC0 1.0.
